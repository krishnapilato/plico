package com.khovakrishnapilato.pixelpaper

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.core.graphics.createBitmap
import androidx.core.graphics.get
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.khovakrishnapilato.pixelpaper.data.Limits
import com.khovakrishnapilato.pixelpaper.data.edit.Corners
import com.khovakrishnapilato.pixelpaper.data.edit.Look
import com.khovakrishnapilato.pixelpaper.data.edit.Mark
import com.khovakrishnapilato.pixelpaper.data.edit.MarkPoint
import com.khovakrishnapilato.pixelpaper.data.edit.MarkTool
import com.khovakrishnapilato.pixelpaper.data.edit.Recipe
import com.khovakrishnapilato.pixelpaper.media.Step
import com.khovakrishnapilato.pixelpaper.media.Thumbnail
import com.khovakrishnapilato.pixelpaper.media.checkDecodes
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

/** What only a phone can say: its own decoder, its GPU, and its own reader opening the PDF that comes out. */
@RunWith(AndroidJUnit4::class)
class RenderingTest {
    private val container = ApplicationProvider.getApplicationContext<PixelPaperApp>().container
    private val files = container.files

    private fun photo(width: Int = 600, height: Int = 800, paper: Int = Color.WHITE) =
        files.newIncoming("jpg").drawPhoto(width, height, paper)

    private suspend fun document(pages: List<File>, vararg recipes: Pair<Int, Recipe>): Long {
        val id = container.library.albumOf(pages, "Deed")
        val kept = container.library.pagesOf(id)
        recipes.forEach { (index, recipe) -> container.library.setPageRecipe(kept[index].id, recipe) }
        return id
    }

    private suspend fun export(id: Long, lighter: Boolean = false, report: (Step) -> Unit = {}): File =
        container.exporter.export(checkNotNull(container.library.find(id)), "Deed", lighter, report)

    /** As another app would show it. */
    private fun read(pdf: File): List<Bitmap> =
        PdfRenderer(ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY)).use { reader ->
            List(reader.pageCount) { index ->
                reader.openPage(index).use { page ->
                    createBitmap(page.width, page.height).also {
                        it.eraseColor(Color.WHITE)
                        page.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    }
                }
            }
        }

    private fun assertColor(expected: Int, actual: Int) = listOf<(Int) -> Int>(Color::red, Color::green, Color::blue)
        .forEach { assertEquals(it(expected).toFloat(), it(actual).toFloat(), TOLERANCE) }

    @Test
    fun thePagesComeOutInOrderAndUpright() = runBlocking {
        val papers = listOf(Color.RED, Color.GREEN, Color.BLUE)
        val id = document(
            papers.map { photo(paper = it) },
            1 to Recipe(rotation = 90),
            2 to Recipe(mirrored = true),
        )
        val steps = mutableListOf<Step>()
        val pages = read(export(id, report = steps::add))
        assertEquals(listOf(1, 2, 3), steps.map { it.done })
        assertEquals(3, pages.size)
        papers.zip(pages).forEach { (paper, page) -> assertColor(paper, page[3, 3]) }
        assertTrue("stands", pages[0].height > pages[0].width)
        assertTrue("turned", pages[1].width > pages[1].height)
        assertTrue("stands", pages[2].height > pages[2].width)
        assertEquals("nothing left half way", 0, files.incoming.listFiles().orEmpty().size)
    }

    /** Two are drawn at once: a small one, ready first, must still wait for the large one before it. */
    @Test
    fun pagesDrawnTogetherKeepTheirOrder() = runBlocking {
        val papers = listOf(Color.RED, Color.GREEN, Color.BLUE, Color.YELLOW, Color.CYAN)
        val shots = papers.mapIndexed { index, paper ->
            if (index % 2 == 0) photo(3_000, 4_000, paper) else photo(paper = paper)
        }
        val id = document(shots, *Array(papers.size) { it to Recipe(mirrored = true) })
        val pages = read(export(id))
        assertEquals(papers.size, pages.size)
        papers.zip(pages).forEach { (paper, page) -> assertColor(paper, page[3, 3]) }
        assertEquals("nothing left half way", 0, files.incoming.listFiles().orEmpty().size)
    }

    @Test
    fun aPhotographThatWasNotTouchedGoesInAsItIs() = runBlocking {
        val shot = photo().readBytes()
        val id = document(listOf(files.newIncoming("jpg").apply { writeBytes(shot) }))
        val pdf = export(id).readBytes()
        assertTrue(pdf.size < shot.size + 4_096)
        val start = pdf.indices.first { pdf[it] == shot[0] && pdf[it + 1] == shot[1] && pdf[it + 2] == shot[2] }
        assertArrayEquals(shot, pdf.copyOfRange(start, start + shot.size))
    }

    @Test
    fun whatIsBlackedOutIsNotInTheCopy() = runBlocking {
        val box = listOf(MarkPoint(.2f, .2f), MarkPoint(.8f, .2f), MarkPoint(.8f, .6f), MarkPoint(.2f, .6f))
        val marks = container.marks.save(listOf(Mark(MarkTool.REDACT, Color.BLACK, 0f, box)))
        val id = document(listOf(photo()), 0 to Recipe(marks = marks))
        val page = read(export(id)).single()
        for (x in 25..75 step 5) {
            for (y in 25..55 step 5) assertColor(Color.BLACK, page[page.width * x / 100, page.height * y / 100])
        }
        assertColor(Color.WHITE, page[3, 3])
    }

    @Test
    fun everyLookAndShapeCanBeDrawn() = runBlocking {
        val recipes = Look.entries.map { Recipe(look = it) } +
            Recipe(corners = Corners.INSET) + Recipe(straighten = 7f) + Recipe(rotation = 270, mirrored = true)
        val id =
            document(List(recipes.size) { photo() }, *recipes.withIndex().map { it.index to it.value }.toTypedArray())
        assertEquals(recipes.size, read(export(id)).size)
    }

    @Test
    fun aLighterPdfWeighsAboutWhatWasPromised() = runBlocking {
        val id = document(List(2) { photo(3_000, 4_000) })
        val pages = container.library.pagesOf(id).map { File(it.path) to it.recipe }
        val promised = checkNotNull(container.exporter.estimate(pages))
        val original = export(id).length()
        val lighter = export(id, lighter = true).length()
        assertTrue("$lighter of $original", lighter < original)
        assertEquals(promised.original.toDouble(), original.toDouble(), original * 0.05)
        assertEquals(promised.lighter.toDouble(), lighter.toDouble(), lighter * 0.35)
    }

    @Test
    fun aLongDocumentIsMadeWithoutRunningOutOfMemory() = runBlocking {
        val pages = List(LONG) { photo(3_000, 4_000) }
        val id = document(pages, *Array(LONG) { it to Recipe(straighten = 1f) })
        val steps = mutableListOf<Step>()
        val pdf = export(id, report = steps::add)
        assertEquals((1..LONG).toList(), steps.map { it.done })
        PdfRenderer(ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY)).use {
            assertEquals(LONG, it.pageCount)
        }
    }

    @Test
    fun whatIsCancelledLeavesNoFile() = runBlocking {
        // The page after the one in hand is being drawn when it stops.
        val id = document(List(3) { photo() }, 1 to Recipe(straighten = 2f), 2 to Recipe(straighten = 2f))
        try {
            export(id) { if (it.done == 2) throw CancellationException() }
            fail("Went on")
        } catch (_: CancellationException) {
            assertEquals(
                emptyList<File>(),
                listOf(files.incoming, files.outgoing).flatMap {
                    it.walk().filter(File::isFile)
                },
            )
        }
    }

    @Test
    fun aFileCutShortOrFalseIsRefused() {
        val whole = photo().readBytes()
        val bad = listOf(whole.copyOf(whole.size / 2), whole.copyOf(40), ByteArray(0), "%PDF-1.7".toByteArray())
        bad.forEach { bytes ->
            val file = files.newIncoming("jpg").apply { writeBytes(bytes) }
            assertThrows(IOException::class.java) { checkDecodes(file) }
        }
        checkDecodes(photo())
    }

    @Test
    fun aPreviewIsMadeOnceForEachVersion() = runBlocking {
        val shot = photo(1_200, 1_600)
        val plain = container.preview(Thumbnail(shot.path))
        val made = plain.lastModified()
        assertEquals(made, container.preview(Thumbnail(shot.path)).lastModified())
        val edited = container.preview(Thumbnail(shot.path, Recipe(look = Look.NEGATIVE)))
        assertNotEquals(plain, edited)
        val picture = checkNotNull(BitmapFactory.decodeFile(edited.path))
        assertTrue(Color.luminance(picture[2, 2]) < 0.1f)
        assertTrue(minOf(picture.width, picture.height) <= Limits.THUMBNAIL_PIXELS * 2)
    }

    private companion object {
        const val TOLERANCE = 12f
        const val LONG = 30
    }
}
