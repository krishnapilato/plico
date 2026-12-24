package com.khovakrishnapilato.pixelpaper.media

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorSpace
import android.graphics.HardwareBufferRenderer
import android.graphics.RectF
import android.graphics.RenderNode
import android.hardware.HardwareBuffer
import android.hardware.SyncFence
import androidx.core.graphics.createBitmap
import com.khovakrishnapilato.pixelpaper.data.Limits
import com.khovakrishnapilato.pixelpaper.data.UnreadableException
import com.khovakrishnapilato.pixelpaper.data.edit.Homography
import com.khovakrishnapilato.pixelpaper.data.edit.Mark
import com.khovakrishnapilato.pixelpaper.data.edit.MarkStore
import com.khovakrishnapilato.pixelpaper.data.edit.Recipe
import com.khovakrishnapilato.pixelpaper.data.edit.Stage
import com.khovakrishnapilato.pixelpaper.data.files.ImageProbe
import com.khovakrishnapilato.pixelpaper.data.files.ImageSize
import java.io.File
import java.io.IOException
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/** The photograph does not fit in the memory there is, not even made smaller. */
class NotEnoughMemoryException : IOException("Not enough memory")

/**
 * Photographs with their recipe, as bitmaps. The GPU does the work a strip at a time, and the size is bounded by the
 * memory that is really there: a page comes out smaller before the phone runs out.
 */
class Renderer(
    private val probe: ImageProbe,
    private val marks: MarkStore,
    private val io: CoroutineDispatcher,
    private val freeMemory: () -> Long,
) {
    private val workers = Semaphore(WORKERS)

    suspend fun render(source: File, recipe: Recipe, longSide: Int): Bitmap = workers.withPermit {
        withContext(io) {
            val full = probe.sizeOf(source) ?: throw UnreadableException()
            val drawn = marks.load(recipe.marks)
            val scale = scaleFor(full, recipe, longSide, freeMemory())
            try {
                draw(source, recipe, drawn, scale)
            } catch (_: OutOfMemoryError) {
                // Another app took the memory in the meantime: once more, with a quarter of the pixels.
                try {
                    draw(source, recipe, drawn, scale / 2)
                } catch (failure: OutOfMemoryError) {
                    throw NotEnoughMemoryException().apply { initCause(failure) }
                }
            }
        }
    }

    /** Whether these can be drawn at once, each as large as it would be alone. */
    suspend fun hasRoomFor(pages: List<Pair<File, Recipe>>, longSide: Int): Boolean = withContext(io) {
        val sizes = pages.map { (file, recipe) -> (probe.sizeOf(file) ?: return@withContext false) to recipe }
        hasRoomFor(sizes, longSide, freeMemory())
    }

    private suspend fun draw(source: File, recipe: Recipe, drawn: List<Mark>, scale: Double): Bitmap {
        val photo = decode(source, software = false) { scale }
        try {
            val paper = if (recipe.look.needsPaper) PaperMap.of(source) else PaperMap.blank()
            try {
                return draw(photo, paper, recipe, drawn)
            } finally {
                paper.recycle()
            }
        } finally {
            photo.recycle()
        }
    }

    private suspend fun draw(photo: Bitmap, paper: Bitmap, recipe: Recipe, drawn: List<Mark>): Bitmap {
        val stage = Stage.finished(recipe, photo.width, photo.height)
        val width = max(1, stage.width.roundToInt())
        val height = max(1, stage.height.roundToInt())
        val fit = Homography.scale(width / stage.width, height / stage.height) * stage.matrix
        val shader = RecipeShader(photo, paper)
        val painter = MarkPainter()
        val page: (Canvas) -> Unit = { canvas ->
            shader.draw(
                canvas,
                recipe,
                fit,
                RectF(0f, 0f, width.toFloat(), height.toFloat()),
                max(width, height).toFloat(),
            )
            painter.draw(canvas, drawn, fit, photo.width, photo.height)
        }
        // The whole page at once: one pass of the GPU and one read back. Strips only where the GPU refuses that size.
        if (HardwareBuffer.isSupported(width, height, HardwareBuffer.RGBA_8888, 1, USAGE)) {
            try {
                return render(width, height, top = 0, page)
            } catch (_: IOException) {
                kotlin.coroutines.coroutineContext.ensureActive()
            }
        }
        return inStrips(width, height, page)
    }

    private suspend fun inStrips(width: Int, height: Int, page: (Canvas) -> Unit): Bitmap {
        val result = createBitmap(width, height)
        val target = Canvas(result)
        for (top in 0 until height step STRIP) {
            kotlin.coroutines.coroutineContext.ensureActive()
            val strip = render(width, min(STRIP, height - top), top, page)
            target.drawBitmap(strip, 0f, top.toFloat(), null)
            strip.recycle()
        }
        return result
    }

    /** [height] rows of the page, from row [top]. */
    private suspend fun render(width: Int, height: Int, top: Int, page: (Canvas) -> Unit): Bitmap {
        val node = RenderNode("page").apply { setPosition(0, 0, width, height) }
        node.beginRecording().also { canvas ->
            canvas.translate(0f, -top.toFloat())
            page(canvas)
        }
        node.endRecording()
        val srgb = ColorSpace.get(ColorSpace.Named.SRGB)
        HardwareBuffer.create(width, height, HardwareBuffer.RGBA_8888, 1, USAGE).use { buffer ->
            HardwareBufferRenderer(buffer).use { renderer ->
                renderer.setContentRoot(node)
                val fence = suspendCancellableCoroutine<SyncFence> { waiting ->
                    renderer.obtainRenderRequest().setColorSpace(srgb).draw(io.asExecutor()) { result ->
                        if (result.status == HardwareBufferRenderer.RenderResult.SUCCESS) {
                            waiting.resume(result.fence) { _, fence, _ -> fence.close() }
                        } else {
                            waiting.resumeWithException(IOException("Cannot draw"))
                        }
                    }
                }
                fence.use { it.awaitForever() }
            }
            node.discardDisplayList()
            val wrapped = Bitmap.wrapHardwareBuffer(buffer, srgb) ?: throw IOException("Cannot read back")
            return wrapped.copy(Bitmap.Config.ARGB_8888, false).also { wrapped.recycle() }
        }
    }

    internal companion object {
        private const val WORKERS = 2
        private const val STRIP = 1_024
        private const val BYTES = 4.0

        /** The page on the GPU and its copy read back. */
        private const val COPIES = 2.0
        private const val MEMORY_SHARE = 0.4
        private const val USAGE = HardwareBuffer.USAGE_GPU_COLOR_OUTPUT or HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE

        /**
         * How much of the photograph to decode: what is asked for, less when [free] bytes do not hold it, and never so
         * little that the page can not be read. The system reports less than nothing when it is already short.
         */
        fun scaleFor(full: ImageSize, recipe: Recipe, longSide: Int, free: Long): Double {
            val finished = Stage.finished(recipe, full.width, full.height)
            val wanted = min(1.0, longSide / finished.longSide)
            val affordable = wanted * min(1.0, sqrt(max(0L, free) * MEMORY_SHARE / bytesFor(full, finished, wanted)))
            return max(affordable, min(wanted, Limits.LIGHT_PIXELS / finished.longSide))
        }

        fun hasRoomFor(pages: List<Pair<ImageSize, Recipe>>, longSide: Int, free: Long): Boolean =
            pages.sumOf { (full, recipe) ->
                val finished = Stage.finished(recipe, full.width, full.height)
                bytesFor(full, finished, min(1.0, longSide / finished.longSide))
            } <= free * MEMORY_SHARE

        private fun bytesFor(full: ImageSize, finished: Stage, scale: Double): Double = BYTES * scale * scale *
            (full.width.toDouble() * full.height + COPIES * finished.width * finished.height)
    }
}
