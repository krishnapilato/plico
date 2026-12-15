package com.khovakrishnapilato.pixelpaper.media

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import com.khovakrishnapilato.pixelpaper.data.Library
import com.khovakrishnapilato.pixelpaper.data.Limits
import com.khovakrishnapilato.pixelpaper.data.UnreadableException
import com.khovakrishnapilato.pixelpaper.data.files.FileFormat
import com.khovakrishnapilato.pixelpaper.data.files.FileStore
import com.khovakrishnapilato.pixelpaper.data.files.NotEnoughSpaceException
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

data class ImportResult(val imported: Int, val failed: Int)

/**
 * Copies in what the user chose in the system picker, one file at a time, and trusts none of it:
 *
 * - it comes through the provider of another app, never from a path, which could be one of our own;
 * - what it is, its bytes say: neither the name nor the type the provider gives is believed;
 * - its size, its pixels and its pages are bounded, while it is being copied and before it is opened;
 * - a photograph is decoded once, small: one cut short would only show when its PDF does not open.
 */
class Importer(
    private val resolver: ContentResolver,
    private val library: Library,
    private val files: FileStore,
    private val io: CoroutineDispatcher,
    private val decodes: (File) -> Unit = ::checkDecodes,
) {
    suspend fun import(uris: List<Uri>, report: Report): ImportResult {
        val chosen = uris.take(Limits.MAX_IMPORT_ITEMS)
        // Reversed, so that the first one picked ends up first on a table that shows the newest first.
        val imported = chosen.asReversed().withIndex().count { (index, uri) ->
            report(Step(index + 1, chosen.size))
            bring(uri)
        }
        return ImportResult(imported, uris.size - imported)
    }

    /** False when the file is refused; a phone that is full stops the rest too. */
    private suspend fun bring(uri: Uri): Boolean = try {
        val (file, title) = receive(uri)
        library.add(file, title)
        true
    } catch (failure: NotEnoughSpaceException) {
        throw failure
    } catch (_: IOException) {
        false
    }

    private suspend fun receive(uri: Uri): Pair<File, String> = withContext(io) {
        if (uri.scheme != ContentResolver.SCHEME_CONTENT) throw IOException("Not from a provider")
        val file = foreign {
            val pdf = resolver.getType(uri) == FileFormat.PDF.mimeType
            val limit = if (pdf) Limits.MAX_PDF_BYTES else Limits.MAX_IMAGE_BYTES
            val input = resolver.openInputStream(uri) ?: throw IOException("No content")
            input.use { files.receive(it, RECEIVED, limit) }
        }
        try {
            when (val format = FileFormat.of(file)) {
                null -> throw UnreadableException()
                FileFormat.PDF -> rename(file, format) to displayName(uri)
                else -> rename(file.also(decodes), format) to ""
            }
        } catch (failure: IOException) {
            file.delete()
            throw failure
        }
    }

    /** The provider is the code of another app, and whatever it throws comes through to here. */
    private inline fun <T> foreign(block: () -> T): T = try {
        block()
    } catch (failure: CancellationException) {
        throw failure
    } catch (@Suppress("TooGenericExceptionCaught") failure: RuntimeException) {
        throw IOException("The provider failed", failure)
    }

    private fun rename(file: File, format: FileFormat): File {
        val target = File(file.parentFile, "${file.nameWithoutExtension}.${format.extension}")
        return if (file.renameTo(target)) target else file
    }

    /** A provider that has no names to give is no reason to refuse its file. */
    private fun displayName(uri: Uri): String = try {
        foreign {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }
    } catch (_: IOException) {
        null
    }.orEmpty().removeSuffix(".pdf").removeSuffix(".PDF")

    private companion object {
        const val RECEIVED = "bin"
    }
}
