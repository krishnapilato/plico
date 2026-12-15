package com.khovakrishnapilato.pixelpaper.media

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.core.net.toUri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.khovakrishnapilato.pixelpaper.PixelPaperApp
import com.khovakrishnapilato.pixelpaper.data.Library
import com.khovakrishnapilato.pixelpaper.data.Limits
import com.khovakrishnapilato.pixelpaper.data.db.LibraryDatabase
import com.khovakrishnapilato.pixelpaper.data.files.FileStore
import com.khovakrishnapilato.pixelpaper.data.files.ImageProbe
import com.khovakrishnapilato.pixelpaper.data.files.ImageSize
import com.khovakrishnapilato.pixelpaper.data.files.NotEnoughSpaceException
import com.khovakrishnapilato.pixelpaper.drawPhoto
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric

/** What other apps hand over is not trusted: nothing they say or do stops the app, or leaves a file behind. */
@RunWith(AndroidJUnit4::class)
class ImporterTest {
    /** Another app. The last part of the address is what it does. */
    class Stranger : ContentProvider() {
        override fun onCreate() = true

        override fun getType(uri: Uri): String? = when (uri.lastPathSegment) {
            "type-fails" -> throw IllegalStateException("The other app broke")
            "lies" -> "application/pdf"
            else -> null
        }

        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? = when (val name = uri.lastPathSegment) {
            "denied" -> throw SecurityException("Taken back")
            "broken" -> throw IllegalArgumentException("Who are you?")
            "nothing" -> null
            else -> ParcelFileDescriptor.open(File(folder, name!!), ParcelFileDescriptor.MODE_READ_ONLY)
        }

        override fun query(uri: Uri, a: Array<String>?, b: String?, c: Array<String>?, d: String?): Cursor? =
            when (uri.lastPathSegment) {
                "rude.pdf" -> throw UnsupportedOperationException("No names")
                "unnamed.pdf" -> MatrixCursor(arrayOf("_display_name"))
                else -> MatrixCursor(arrayOf("_display_name")).apply { addRow(arrayOf("../../Deed.pdf")) }
            }

        override fun insert(uri: Uri, values: ContentValues?): Uri? = null

        override fun delete(uri: Uri, a: String?, b: Array<String>?) = 0

        override fun update(uri: Uri, values: ContentValues?, a: String?, b: Array<String>?) = 0
    }

    @get:Rule
    val temporary = TemporaryFolder()

    private val app: PixelPaperApp = ApplicationProvider.getApplicationContext()
    private val database = LibraryDatabase.open(app)
    private var free = Long.MAX_VALUE
    private val files by lazy {
        FileStore(app.filesDir, app.cacheDir, app.filesDir, Dispatchers.IO) { free }
    }
    private val library by lazy {
        Library(database, files, app.container.marks, app.container.drafts, probe, { 2 }, Dispatchers.IO)
    }

    /** That of the app keeps the file open on Windows, where a file that is open can not be moved. */
    private val probe = ImageProbe { file -> JpegInfo.read(file)?.let { ImageSize(it.width, it.height) } }

    private fun importer(decodes: (File) -> Unit = ::decodes) =
        Importer(app.contentResolver, library, files, Dispatchers.IO, decodes)

    /** The decoder of Android has no version for Windows: the real one is tried on a phone, in RenderingTest. */
    private fun decodes(file: File) {
        BitmapFactory.decodeByteArray(file.readBytes(), 0, file.length().toInt()) ?: throw IOException("Not a picture")
    }

    @Before
    fun meetTheStranger() {
        folder = temporary.root
        Robolectric.buildContentProvider(Stranger::class.java).create("stranger")
    }

    @After
    fun close() = database.close()

    private fun offered(name: String) = "content://stranger/$name".toUri()

    private suspend fun leavesNothing() {
        assertEquals("left in the cache", 0, files.incoming.listFiles().orEmpty().size)
        assertEquals(library.count().first(), files.originals.listFiles().orEmpty().size)
    }

    @Test
    fun `photographs and PDFs come in, the first picked on top`() = runTest {
        File(folder, "one").drawPhoto(300, 400)
        File(folder, "two").drawPhoto(400, 300)
        File(folder, "deed").writeText("%PDF-1.7 and the rest")
        val steps = mutableListOf<Step>()
        val result = importer().import(listOf("one", "two", "deed").map(::offered)) { steps += it }
        assertEquals(ImportResult(imported = 3, failed = 0), result)
        assertEquals(listOf(Step(1, 3), Step(2, 3), Step(3, 3)), steps)
        val (two, one) = library.newestIds(10).map { checkNotNull(library.find(it)) }.sortedBy { it.id }
        assertEquals(listOf(400 to 300, 300 to 400), listOf(two, one).map { it.width to it.height })
        leavesNothing()
    }

    @Test
    fun `one that misbehaves does not stop the others`() = runTest {
        File(folder, "good").drawPhoto()
        val strangers = listOf("type-fails", "denied", "broken", "nothing", "missing", "good").map(::offered)
        assertEquals(ImportResult(imported = 1, failed = 5), importer().import(strangers) {})
        leavesNothing()
    }

    @Test
    fun `a path is refused, even one of our own`() = runTest {
        val own = File(app.filesDir, "secret.jpg").drawPhoto()
        val paths = listOf(Uri.fromFile(own), own.path.toUri(), "https://example.org/a.jpg".toUri(), Uri.EMPTY)
        assertEquals(ImportResult(imported = 0, failed = 4), importer().import(paths) {})
        assertTrue(own.exists())
        leavesNothing()
    }

    @Test
    fun `the bytes say what a file is, not its name nor its type`() = runTest {
        File(folder, "lies").drawPhoto()
        File(folder, "page.pdf").writeText("<html>Not a PDF, whatever it is called</html>")
        assertEquals(
            ImportResult(imported = 1, failed = 1),
            importer().import(listOf("lies", "page.pdf").map(::offered)) {
            },
        )
        assertEquals("jpg", File(checkNotNull(library.find(library.newestIds(1).single())?.path)).extension)
        leavesNothing()
    }

    @Test
    fun `a photograph cut short is told now, not when its PDF is made`() = runTest {
        val whole = File(folder, "whole").drawPhoto(1_200, 1_600)
        File(folder, "cut").writeBytes(whole.readBytes().copyOf(whole.length().toInt() / 8))
        val refusing = importer { file -> if (file.length() < whole.length()) throw IOException("Cut short") }
        assertEquals(ImportResult(imported = 1, failed = 1), refusing.import(listOf("cut", "whole").map(::offered)) {})
        leavesNothing()
    }

    @Test
    fun `a PDF without a name, or with a dangerous one, is still taken`() = runTest {
        listOf("rude.pdf", "unnamed.pdf", "deed.pdf").forEach { File(folder, it).writeText("%PDF-1.7 and the rest") }
        val result = importer().import(listOf("unnamed.pdf", "deed.pdf").map(::offered)) {}
        assertEquals(ImportResult(imported = 2, failed = 0), result)
        assertEquals(ImportResult(imported = 1, failed = 0), importer().import(listOf(offered("rude.pdf"))) {})
        leavesNothing()
    }

    @Test
    fun `a full phone stops everything at once`() = runTest {
        File(folder, "one").drawPhoto()
        free = Limits.RESERVED_FREE_BYTES
        val steps = mutableListOf<Step>()
        try {
            importer().import(List(3) { offered("one") }) { steps += it }
            fail("Filled the phone")
        } catch (_: NotEnoughSpaceException) {
            assertEquals(1, steps.size)
        }
        leavesNothing()
    }

    @Test
    fun `leaving half way is not a failure of the file`() = runTest {
        File(folder, "one").drawPhoto()
        try {
            importer().import(List(3) { offered("one") }) { if (it.done == 2) throw CancellationException() }
            fail("Went on")
        } catch (_: CancellationException) {
            assertEquals(1, library.count().first())
        }
        leavesNothing()
    }

    @Test
    fun `no more come in than can be handled`() = runTest {
        val result = importer().import(List(Limits.MAX_IMPORT_ITEMS + 5) { offered("missing") }) {}
        assertEquals(ImportResult(imported = 0, failed = Limits.MAX_IMPORT_ITEMS + 5), result)
    }

    private companion object {
        lateinit var folder: File
    }
}
