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
            whole(files.newOutgoing(name, FileFormat.PDF.extension)) { target ->
                target.outputStream().buffered().use { output ->
                    PdfWriter(output, name).use { writer ->
                        for ((index, sheet) in sheets.withIndex()) {
                            ensureActive()
                            report(Step(index + 1, sheets.size, Thumbnail(sheet.file.path, sheet.recipe)))
                            addSheet(writer, sheet, lighter)
                        }
                    }
                }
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

    private suspend fun addSheet(writer: PdfWriter, sheet: Sheet, lighter: Boolean) {
        val info = if (sheet.recipe.onlyTurns) JpegInfo.read(sheet.file)?.takeIf { it.embeddable } else null
        if (info != null && (!lighter || maxOf(info.width, info.height) <= Limits.LIGHT_PIXELS)) {
            val exif = ExifInterface(sheet.file)
            if (!exif.isFlipped) {
                writer.addJpeg(sheet.file, info, exif.rotationDegrees + sheet.recipe.rotation)
                return
            }
        }
        // One page at a time, and the bitmap is released before the next is opened.
        val rendered = files.newIncoming(FileFormat.JPEG.extension)
        try {
            if (lighter) {
                renderJpeg(sheet.file, sheet.recipe, rendered, Limits.LIGHT_PIXELS, Limits.LIGHT_QUALITY)
            } else {
                renderJpeg(sheet.file, sheet.recipe, rendered)
            }
            writer.addJpeg(rendered, JpegInfo.read(rendered) ?: throw UnreadableException(), rotation = 0)
        } finally {
            rendered.delete()
        }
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
