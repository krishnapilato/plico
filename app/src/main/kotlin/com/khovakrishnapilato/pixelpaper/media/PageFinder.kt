package com.khovakrishnapilato.pixelpaper.media

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import com.khovakrishnapilato.pixelpaper.data.edit.Corners
import com.khovakrishnapilato.pixelpaper.data.edit.Point
import java.io.File
import kotlin.math.abs
import kotlin.math.max

/**
 * Where the sheet lies in a photograph: the four corners of the largest light shape, when it is clearly a page on a
 * darker ground. Read on a picture a few hundred pixels wide, in a few milliseconds; when in doubt it finds nothing.
 */
object PageFinder {
    private const val LONG_SIDE = 256
    private const val LEVELS = 256
    private const val CHANNEL = 0xFF
    private const val MIN_SHARE = 0.12f
    private const val MAX_SHARE = 0.92f
    private const val MIN_CONTRAST = 40
    private const val MIN_FILL = 0.88f
    private const val MAX_FILL = 1.06f
    private const val SIDES = 4

    fun of(file: File): Corners? {
        val small = ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val scale = LONG_SIDE.toFloat() / max(info.size.width, info.size.height)
            if (scale < 1f) {
                decoder.setTargetSize(
                    max(1, (info.size.width * scale).toInt()),
                    max(1, (info.size.height * scale).toInt()),
                )
            }
        }
        return try {
            of(small)
        } finally {
            small.recycle()
        }
    }

    /** [photo] is small and in software memory, as [of] a file decodes it. */
    private fun of(photo: Bitmap): Corners? {
        val pixels = IntArray(photo.width * photo.height)
        photo.getPixels(pixels, 0, photo.width, 0, 0, photo.width, photo.height)
        val light = IntArray(pixels.size) {
            val color = pixels[it]
            ((color shr 16 and CHANNEL) * 3 + (color shr 8 and CHANNEL) * 6 + (color and CHANNEL)) / 10
        }
        return find(light, photo.width, photo.height)
    }

    /** [light] holds one level from 0 to 255 per pixel, row by row. */
    internal fun find(light: IntArray, width: Int, height: Int): Corners? {
        val threshold = otsu(light)
        val paper = BooleanArray(light.size) { light[it] > threshold }
        val shape = largest(paper, width, height) ?: return null
        if (shape.size.toFloat() / light.size < MIN_SHARE) return null

        val inside = BooleanArray(light.size).also { marked -> shape.forEach { marked[it] = true } }
        var lightSum = 0L
        var darkSum = 0L
        for (index in light.indices) if (inside[index]) lightSum += light[index] else darkSum += light[index]
        val contrast = lightSum / shape.size - darkSum / (light.size - shape.size)
        if (contrast < MIN_CONTRAST) return null

        val corners = extremes(shape, width)
        val area = area(corners)
        // A page that fills the frame is already as it should be.
        if (area / light.size > MAX_SHARE) return null
        val fill = area / spans(shape, width, height)
        if (fill !in MIN_FILL..MAX_FILL) return null

        val found = Corners.of(corners.map { (x, y) -> Point((x + 0.5f) / width, (y + 0.5f) / height) })
        return found.takeIf { it.isConvex }
    }

    /** The level that best splits the picture in two: the paper above it, the ground below. */
    private fun otsu(light: IntArray): Int {
        val counts = IntArray(LEVELS).also { counts -> light.forEach { counts[it]++ } }
        val total = light.size.toDouble()
        val sum = counts.indices.sumOf { it.toDouble() * counts[it] }
        var below = 0.0
        var belowSum = 0.0
        var best = 0.0
        var threshold = LEVELS / 2
        for (level in 0 until LEVELS) {
            below += counts[level]
            if (below == 0.0 || below == total) continue
            belowSum += level.toDouble() * counts[level]
            val above = total - below
            val difference = belowSum / below - (sum - belowSum) / above
            val between = below * above * difference * difference
            if (between > best) {
                best = between
                threshold = level
            }
        }
        return threshold
    }

    /** The pixels of the largest light shape, joined side by side. */
    private fun largest(paper: BooleanArray, width: Int, height: Int): IntArray? {
        val seen = BooleanArray(paper.size)
        val queue = IntArray(paper.size)
        var best: IntArray? = null
        for (start in paper.indices) {
            if (!paper[start] || seen[start]) continue
            var head = 0
            var tail = 0
            queue[tail++] = start
            seen[start] = true
            while (head < tail) {
                val at = queue[head++]
                val x = at % width
                val y = at / width
                if (x > 0) tail = visit(at - 1, paper, seen, queue, tail)
                if (x < width - 1) tail = visit(at + 1, paper, seen, queue, tail)
                if (y > 0) tail = visit(at - width, paper, seen, queue, tail)
                if (y < height - 1) tail = visit(at + width, paper, seen, queue, tail)
            }
            if (tail > (best?.size ?: 0)) best = queue.copyOf(tail)
        }
        return best
    }

    private fun visit(at: Int, paper: BooleanArray, seen: BooleanArray, queue: IntArray, tail: Int): Int {
        if (!paper[at] || seen[at]) return tail
        seen[at] = true
        queue[tail] = at
        return tail + 1
    }

    /** The shape with its holes filled, row by row: the writing on a page is still the page. */
    private fun spans(shape: IntArray, width: Int, height: Int): Int {
        val first = IntArray(height) { width }
        val last = IntArray(height) { -1 }
        for (at in shape) {
            val x = at % width
            val y = at / width
            if (x < first[y]) first[y] = x
            if (x > last[y]) last[y] = x
        }
        return (0 until height).sumOf { if (last[it] < 0) 0 else last[it] - first[it] + 1 }
    }

    /** Top left, top right, bottom right, bottom left: the pixels furthest along the two diagonals. */
    private fun extremes(shape: IntArray, width: Int): List<Pair<Int, Int>> {
        var topLeft = shape[0]
        var topRight = shape[0]
        var bottomRight = shape[0]
        var bottomLeft = shape[0]
        fun sum(at: Int) = at % width + at / width
        fun difference(at: Int) = at % width - at / width
        for (at in shape) {
            if (sum(at) < sum(topLeft)) topLeft = at
            if (sum(at) > sum(bottomRight)) bottomRight = at
            if (difference(at) > difference(topRight)) topRight = at
            if (difference(at) < difference(bottomLeft)) bottomLeft = at
        }
        return listOf(topLeft, topRight, bottomRight, bottomLeft).map { it % width to it / width }
    }

    /** Shoelace: the area of the four sided shape, in pixels. */
    private fun area(corners: List<Pair<Int, Int>>): Float {
        var twice = 0L
        for (index in 0 until SIDES) {
            val (x1, y1) = corners[index]
            val (x2, y2) = corners[(index + 1) % SIDES]
            twice += x1.toLong() * y2 - x2.toLong() * y1
        }
        // The shape counts whole pixels, the corners their centres: half a pixel all round.
        return abs(twice) / 2f + perimeter(corners) / 2f
    }

    private fun perimeter(corners: List<Pair<Int, Int>>): Float = (0 until SIDES).sumOf { index ->
        val (x1, y1) = corners[index]
        val (x2, y2) = corners[(index + 1) % SIDES]
        kotlin.math.hypot((x2 - x1).toDouble(), (y2 - y1).toDouble())
    }.toFloat()
}
