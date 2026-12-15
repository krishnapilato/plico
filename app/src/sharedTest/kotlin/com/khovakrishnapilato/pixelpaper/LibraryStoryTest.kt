package com.khovakrishnapilato.pixelpaper

import androidx.paging.testing.asSnapshot
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.khovakrishnapilato.pixelpaper.data.Library
import com.khovakrishnapilato.pixelpaper.data.Limits
import com.khovakrishnapilato.pixelpaper.data.TableFilter
import com.khovakrishnapilato.pixelpaper.data.TableQuery
import com.khovakrishnapilato.pixelpaper.data.TableSort
import com.khovakrishnapilato.pixelpaper.data.UnreadableException
import com.khovakrishnapilato.pixelpaper.data.db.ItemKind
import com.khovakrishnapilato.pixelpaper.data.db.LibraryDatabase
import com.khovakrishnapilato.pixelpaper.data.edit.Adjustment
import com.khovakrishnapilato.pixelpaper.data.edit.Crop
import com.khovakrishnapilato.pixelpaper.data.edit.Mark
import com.khovakrishnapilato.pixelpaper.data.edit.MarkPoint
import com.khovakrishnapilato.pixelpaper.data.edit.MarkTool
import com.khovakrishnapilato.pixelpaper.data.edit.Recipe
import com.khovakrishnapilato.pixelpaper.data.files.ImageSize
import com.khovakrishnapilato.pixelpaper.data.files.TooLargeException
import java.io.File
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

/** The library on the database and the files of the app: rows and photographs must always agree. */
@RunWith(AndroidJUnit4::class)
class LibraryStoryTest {
    /** Every row has a moment of its own, and a month passes at once. */
    private class HandClock(var millis: Long = System.currentTimeMillis()) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId): Clock = this

        override fun instant(): Instant = Instant.ofEpochMilli(millis++)
    }

    private val app: PixelPaperApp = ApplicationProvider.getApplicationContext()
    private val files = app.container.files
    private val marks = app.container.marks
    private val clock = HandClock()
    private val database = LibraryDatabase.open(app)
    private var size = ImageSize(600, 800)
    private var pdfPages = 3
    private val library = Library(
        database,
        files,
        marks,
        app.container.drafts,
        { size },
        { pdfPages },
        Dispatchers.IO,
        clock,
    )

    @After
    fun close() = database.close()

    private suspend fun photo(title: String = "", bytes: Int = 100): Long = library.add(
        files.newIncoming("jpg").apply { writeBytes(JPEG + ByteArray(bytes)) },
        title,
    )

    private suspend fun pdf(title: String = ""): Long =
        library.add(files.newIncoming("pdf").apply { writeText("%PDF-1.7 and the rest") }, title)

    private suspend fun shown(query: TableQuery) = library.feed(query).asSnapshot().map { it.id }

    private suspend fun pathOf(id: Long) = File(checkNotNull(library.find(id)?.path))

    @Test
    fun theTableShowsWhatIsAskedInTheOrderAsked() = runTest {
        val deed = photo("Deed of sale", bytes = 300)
        val map = photo("50% map", bytes = 900)
        val letter = pdf("a letter")
        val book = checkNotNull(library.gather(listOf(map, deed), "Book"))

        assertEquals(listOf(book, letter, map, deed), shown(TableQuery()))
        assertEquals(listOf(deed, map, letter, book), shown(TableQuery(sort = TableSort.OLDEST)))
        assertEquals(listOf(map, letter, book, deed), shown(TableQuery(sort = TableSort.NAME)))
        assertEquals(listOf(book, map, deed, letter), shown(TableQuery(sort = TableSort.LARGEST)))
        assertEquals(listOf(map, deed), shown(TableQuery(filter = TableFilter.PHOTOS)))
        assertEquals(listOf(book, letter), shown(TableQuery(filter = TableFilter.DOCUMENTS)))
        assertEquals(listOf(deed), shown(TableQuery(text = " OF SALE ")))
        // What is typed is looked for as it is: a per cent sign is not "anything".
        assertEquals(listOf(map), shown(TableQuery(text = "%")))
        assertEquals(emptyList<Long>(), shown(TableQuery(text = "_")))
        assertEquals(emptyList<Long>(), shown(TableQuery(text = "'; DROP TABLE items; --")))
        assertEquals(4, library.count().first())
        assertEquals(listOf(map, deed), library.photoIds(TableQuery()).first())
    }

    @Test
    fun aDocumentSharesItsPhotographsAndOutlivesThem() = runTest {
        val (first, second) = listOf(photo("1"), photo("2"))
        val file = pathOf(first)
        val document = checkNotNull(library.gather(listOf(second, first), "Deed"))
        assertEquals(listOf(pathOf(second).path, file.path), library.pagesOf(document).map { it.path })

        library.purge(listOf(first))
        assertNull(library.find(first))
        assertTrue("still a page of the document", file.exists())

        library.purge(listOf(document))
        assertFalse(file.exists())
        assertTrue("still on the table", pathOf(second).exists())
    }

    @Test
    fun gatheringKeepsTheOrderAndOpensOtherDocuments() = runTest {
        val photos = List(4) { photo("$it") }
        val inner = checkNotNull(library.gather(listOf(photos[3], photos[0]), "Inner"))
        val sealed = pdf()
        val outer = checkNotNull(library.gather(listOf(photos[2], sealed, inner, photos[1]), "  Outer \n one "))
        val paths = photos.map { pathOf(it).path }
        assertEquals(listOf(paths[2], paths[3], paths[0], paths[1]), library.pagesOf(outer).map { it.path })
        assertEquals(listOf(0, 1, 2, 3), library.pagesOf(outer).map { it.position })
        assertEquals("Outer one", library.find(outer)?.title)
        assertEquals(4, library.find(outer)?.pageCount)
        assertNull(library.gather(listOf(sealed), "Only a PDF"))
        assertNull(library.gather(emptyList(), "Nothing"))
    }

    @Test
    fun aDocumentIsNeverLongerThanItsLimit() = runTest {
        var document = checkNotNull(library.gather(listOf(photo()), "Book"))
        // Put after a copy of itself it doubles: nine times is more than five hundred.
        repeat(9) {
            val twin = checkNotNull(library.gather(listOf(document), "Twin"))
            document = checkNotNull(library.gather(listOf(document, twin), "Book"))
        }
        assertEquals(Limits.MAX_PAGES, library.pagesOf(document).size)
        assertEquals(Limits.MAX_PAGES, library.find(document)?.pageCount)
    }

    @Test
    fun pagesAreMovedAndTakenOutButNeverTheLastOne() = runTest {
        val document = checkNotNull(library.gather(List(3) { photo("$it") }, "Deed"))
        val (a, b, c) = library.pagesOf(document).map { it.id }
        library.reorder(document, listOf(c, a, b))
        assertEquals(listOf(c, a, b), library.pagesOf(document).map { it.id })
        // Of another moment, with a page that is not there any more: nothing moves.
        library.reorder(document, listOf(a, b))
        assertEquals(listOf(c, a, b), library.pagesOf(document).map { it.id })

        assertTrue(library.removePage(document, a))
        assertFalse("already gone", library.removePage(document, a))
        assertEquals(listOf(c to 0, b to 1), library.pagesOf(document).map { it.id to it.position })
        assertEquals(2, library.find(document)?.pageCount)
        assertTrue(library.removePage(document, c))
        assertFalse(library.removePage(document, b))
    }

    @Test
    fun lightIsCopiedButTheFrameStays() = runTest {
        val (first, second, letter) = listOf(photo(), photo(), pdf())
        val framed = Recipe(crop = Crop(0.1f, 0.1f, 0.9f, 0.9f))
        library.setItemRecipe(first, framed)
        val light = Recipe(rotation = 90).with(Adjustment.LIGHT, 30)
        val before = library.adjustPhotos(listOf(first, second, letter), light)
        assertEquals(framed.with(Adjustment.LIGHT, 30), library.find(first)?.recipe)
        assertEquals(setOf(first, second), before.keys)
        before.forEach { (id, old) -> library.setItemRecipe(id, old) }
        assertEquals(framed, library.find(first)?.recipe)
    }

    @Test
    fun whatIsNotAPhotographLeavesNothingBehind() = runTest {
        suspend fun refused(type: Class<out Exception>, write: (File) -> Unit) {
            val file = files.newIncoming("jpg").apply(write)
            try {
                library.add(file)
                fail("Took ${file.readText()}")
            } catch (failure: java.io.IOException) {
                assertEquals(type, failure.javaClass)
            }
            assertFalse(file.exists())
        }
        refused(UnreadableException::class.java) { it.writeText("<html>not a photograph</html>") }
        refused(UnreadableException::class.java) { it.writeText("") }
        size = ImageSize(60_000, 60_000)
        refused(TooLargeException::class.java) { it.writeBytes(JPEG + ByteArray(50)) }
        pdfPages = 0
        refused(UnreadableException::class.java) { it.writeText("%PDF-1.7 and the rest") }
        pdfPages = Limits.MAX_PDF_PAGES + 1
        refused(TooLargeException::class.java) { it.writeText("%PDF-1.7 and the rest") }
        assertEquals(0, library.count().first())
        assertEquals(0, files.originals.listFiles().orEmpty().size)
    }

    @Test
    fun theTrashKeepsForAMonthAndGivesBack() = runTest {
        val (kept, thrown) = listOf(photo("kept"), photo("thrown"))
        val file = pathOf(thrown)
        library.trash(listOf(kept, thrown))
        assertEquals(listOf(thrown, kept).toSet(), shown(TableQuery(trashed = true)).toSet())
        library.restore(listOf(kept))
        assertEquals(listOf(kept), shown(TableQuery()))

        clock.millis += Duration.ofDays(Limits.TRASH_DAYS - 1).toMillis()
        library.tidy(started = 0)
        assertTrue(file.exists())
        clock.millis += Duration.ofDays(2).toMillis()
        library.tidy(started = 0)
        assertNull(library.find(thrown))
        assertFalse(file.exists())
        assertTrue(pathOf(kept).exists())
    }

    @Test
    fun tidyingSweepsOnlyWhatNobodyUses() = runTest {
        val id = photo()
        val mark = Mark(MarkTool.LINE, 1, 0.1f, listOf(MarkPoint(0f, 0f), MarkPoint(1f, 1f)))
        val used = marks.save(listOf(mark))
        val unused = checkNotNull(marks.save(listOf(mark.copy(color = 2))))
        library.setItemRecipe(id, Recipe(marks = used))
        val orphan = File(files.originals, "orphan.jpg").apply { writeText("orphan") }
        val incoming = files.newIncoming("jpg").apply { writeText("being received") }

        library.tidy(started = 0)
        assertTrue("younger than an hour", orphan.exists() && File(files.marks, unused).exists())

        clock.millis += Duration.ofHours(2).toMillis()
        library.tidy(started = 0)
        assertFalse(orphan.exists())
        assertFalse(File(files.marks, unused).exists())
        assertEquals(listOf(mark), marks.load(used))
        assertTrue(pathOf(id).exists())
        assertTrue("arrived after the start", incoming.exists())
    }

    @Test
    fun manyAtOnceAreNotTooMany() = runTest {
        val ids = List(1_200) { photo() }
        library.trash(ids)
        assertEquals(0, library.count().first())
        library.restore(ids)
        assertEquals(1_200, library.count().first())
        library.trash(ids)
        library.emptyTrash()
        assertEquals(0, files.originals.listFiles().orEmpty().size)
    }

    private companion object {
        val JPEG = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())
    }
}
