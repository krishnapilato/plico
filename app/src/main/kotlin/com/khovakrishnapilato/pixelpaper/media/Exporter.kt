package com.khovakrishnapilato.pixelpaper.media

import androidx.exifinterface.media.ExifInterface
import com.khovakrishnapilato.pixelpaper.data.Library
import com.khovakrishnapilato.pixelpaper.data.Limits
import com.khovakrishnapilato.pixelpaper.data.UnreadableException
import com.khovakrishnapilato.pixelpaper.data.db.ItemEntity
import com.khovakrishnapilato.pixelpaper.data.db.ItemKind
import com.khovakrishnapilato.pixelpaper.data.edit.Recipe
import com.khovakrishnapilato.pixelpaper.data.files.FileFormat
import com.khovakrishnapilato.pixelpaper.data.files.FileStore
import java.io.File
import java.io.OutputStream
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Writes what leaves the app: a copy, made when it is handed over. */
class Exporter(
    private val library: Library,
    private val files: FileStore,
    private val renderer: Renderer,
    private val io: CoroutineDispatcher,
) {
    /** A document is always written as a PDF; a loose photograph leaves as it was shot unless it has a recipe. */
    suspend fun export(item: ItemEntity, name: String, lighter: Boolean = false, report: Report = {}): File =
        withContext(io) {
            when (item.kind) {
                ItemKind.ALBUM -> {
                    val sheets = library.pagesOf(item.id).map { Sheet(File(it.path), it.recipe) }
                    writePdf(name, sheets, lighter, report)
                }

                ItemKind.PDF, ItemKind.PHOTO -> writeCopy(item, name)
            }
        }

    /**
     * What the PDF of a document will weigh, as it is and lighter. The pages copied as they are count their bytes; the
     * lighter one is measured on the first page, made for real in memory, and the others follow it by their size.
     */
    suspend fun estimate(pages: List<Pair<File, Recipe>>): PdfWeight? = withContext(io) {
        if (pages.isEmpty()) return@withContext null
        val (first, recipe) = pages.first()
        val sample = renderer.render(first, recipe, Limits.LIGHT_PIXELS)
        val sampleBytes = try {
            val counted = CountingStream()
            sample.writeJpeg(counted, Limits.LIGHT_QUALITY)
            counted.count.toDouble() / (sample.width.toLong() * sample.height)
        } finally {
            sample.recycle()
        }
        var original = 0L
        var lighter = 0L
        for ((file, _) in pages) {
            ensureActive()
            val bytes = file.length()
            val info = JpegInfo.read(file)
            val pixels = if (info == null) {
                Limits.LIGHT_PIXELS.toDouble() * Limits.LIGHT_PIXELS * A4_SHORT_SHARE
            } else {
                val scale = minOf(1.0, Limits.LIGHT_PIXELS.toDouble() / maxOf(info.width, info.height))
                info.width * scale * info.height * scale
            }
            original += bytes
            lighter += minOf(bytes, (pixels * sampleBytes).toLong())
        }
        PdfWeight(original, lighter)
    }

    private suspend fun writePdf(name: String, sheets: List<Sheet>, lighter: Boolean, report: Report): File =
        withContext(io) {
            files.requireSpace(sheets.sumOf { it.file.length() })
            // Pages in hand are drawn into these two in turn: a file is free again once its page is in the PDF.
            val drawn = List(2) { files.newIncoming(FileFormat.JPEG.extension) }
            try {
                whole(files.newOutgoing(name, FileFormat.PDF.extension)) { target ->
                    target.outputStream().buffered().use { output ->
                        PdfWriter(output, name).use { addSheets(it, sheets, drawn, lighter, report) }
                    }
                }
            } finally {
                drawn.forEach(File::delete)
            }
        }

    /** In their order; where the memory holds two, the next page is drawn while this one is drawn and written. */
    private suspend fun addSheets(
        writer: PdfWriter,
        sheets: List<Sheet>,
        drawn: List<File>,
        lighter: Boolean,
        report: Report,
    ) = coroutineScope {
        val pages = sheets.mapIndexed { index, sheet ->
            async(start = CoroutineStart.LAZY) { prepare(sheet, drawn[index % drawn.size], lighter) }
        }
        val longSide = if (lighter) Limits.LIGHT_PIXELS else Limits.EXPORT_PIXELS
        for ((index, sheet) in sheets.withIndex()) {
            ensureActive()
            pages[index].start()
            val next = sheets.getOrNull(index + 1)
            if (next != null && renderer.hasRoomFor(listOf(sheet, next).map { it.file to it.recipe }, longSide)) {
                pages[index + 1].start()
            }
            report(Step(index + 1, sheets.size, Thumbnail(sheet.file.path, sheet.recipe)))
            val page = pages[index].await()
            writer.addJpeg(page.file, page.info, page.rotation)
        }
    }

    /** Leaves a finished file or none: what was cancelled or went wrong half way gives its space back at once. */
    private suspend fun whole(target: File, write: suspend (File) -> Unit): File {
        var finished = false
        try {
            write(target)
            finished = true
            return target
        } finally {
            if (!finished) target.delete()
        }
    }

    /** The photograph itself where its bytes can go in as they are, or its page drawn into [drawn]. */
    private suspend fun prepare(sheet: Sheet, drawn: File, lighter: Boolean): Page {
        val info = if (sheet.recipe.onlyTurns) JpegInfo.read(sheet.file)?.takeIf { it.embeddable } else null
        if (info != null && (!lighter || maxOf(info.width, info.height) <= Limits.LIGHT_PIXELS)) {
            val exif = ExifInterface(sheet.file)
            if (!exif.isFlipped) {
                return Page(sheet.file, info, exif.rotationDegrees + sheet.recipe.rotation)
            }
        }
        if (lighter) {
            renderJpeg(sheet.file, sheet.recipe, drawn, Limits.LIGHT_PIXELS, Limits.LIGHT_QUALITY)
        } else {
            renderJpeg(sheet.file, sheet.recipe, drawn)
        }
        return Page(drawn, JpegInfo.read(drawn) ?: throw UnreadableException(), rotation = 0)
    }

    private suspend fun writeCopy(item: ItemEntity, name: String): File {
        val source = File(item.path ?: throw UnreadableException())
        val format = FileFormat.of(source) ?: throw UnreadableException()
        files.requireSpace(source.length())
        if (item.kind == ItemKind.PDF || item.recipe.isIdentity) {
            return whole(files.newOutgoing(name, format.extension)) { source.copyTo(it, overwrite = true) }
        }
        return whole(files.newOutgoing(name, FileFormat.JPEG.extension)) { renderJpeg(source, item.recipe, it) }
    }

    /** A new file made of pixels only: what was cut off or blacked out is not in it, nor is any metadata. */
    private suspend fun renderJpeg(
        source: File,
        recipe: Recipe,
        target: File,
        longSide: Int = Limits.EXPORT_PIXELS,
        quality: Int = Limits.EXPORT_QUALITY,
    ) {
        val drawn = renderer.render(source, recipe, longSide)
        try {
            target.outputStream().use { drawn.writeJpeg(it, quality) }
        } finally {
            drawn.recycle()
        }
    }

    private data class Sheet(val file: File, val recipe: Recipe)

    /** Ready to go into the PDF. */
    private class Page(val file: File, val info: JpegInfo, val rotation: Int)

    /** Bytes written, and nothing kept. */
    private class CountingStream : OutputStream() {
        var count = 0L
            private set

        override fun write(byte: Int) {
            count++
        }

        override fun write(bytes: ByteArray, offset: Int, length: Int) {
            count += length
        }
    }

    private companion object {
        /** A page of unknown size is taken as an A4 sheet. */
        const val A4_SHORT_SHARE = 0.707
    }
}

/** Bytes of a document's PDF, as it is and lighter. */
data class PdfWeight(val original: Long, val lighter: Long)
