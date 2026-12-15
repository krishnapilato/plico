package com.khovakrishnapilato.pixelpaper.media

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import com.khovakrishnapilato.pixelpaper.data.Limits
import com.khovakrishnapilato.pixelpaper.data.files.ImageSize
import com.khovakrishnapilato.pixelpaper.data.files.TooLargeException
import java.io.File
import java.io.IOException
import java.io.OutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The one door every photograph is decoded through. Reads [file] at the [scale] worked out from its real size, never
 * larger than it is, and refuses before decoding what would not fit in any memory.
 *
 * In [software] memory the pixels can be read; without it they go where the GPU finds them at once.
 */
@Throws(IOException::class)
fun decode(file: File, software: Boolean, scale: (ImageSize) -> Double): Bitmap =
    ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
        val full = ImageSize(info.size.width, info.size.height)
        if (full.pixels > Limits.MAX_PIXELS) throw TooLargeException()
        if (software) decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val share = scale(full)
        if (share < 1.0) decoder.setTargetSize(part(full.width, share), part(full.height, share))
    }

/** So that the long side is at most [longSide]. */
fun within(longSide: Int): (ImageSize) -> Double = { longSide.toDouble() / max(it.width, it.height) }

/** Opens the whole file once, small. A photograph cut short fails here, not in the PDF it ends up in. */
@Throws(IOException::class)
fun checkDecodes(file: File) = decode(file, software = true, within(CHECKED_LONG_SIDE)).recycle()

/** A full disk is why a picture is not written: it must fail here, not leave as a page cut short. */
@Throws(IOException::class)
fun Bitmap.writeJpeg(output: OutputStream, quality: Int) {
    if (!compress(Bitmap.CompressFormat.JPEG, quality, output)) throw IOException("Cannot write the picture")
}

private fun part(side: Int, share: Double) = max(1, (side * share).roundToInt())

private const val CHECKED_LONG_SIDE = 256
