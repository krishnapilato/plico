package com.khovakrishnapilato.pixelpaper.media

import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.withSave
import androidx.ink.brush.Brush
import androidx.ink.brush.InputToolType
import androidx.ink.brush.StockBrushes
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.ink.strokes.MutableStrokeInputBatch
import androidx.ink.strokes.Stroke
import com.khovakrishnapilato.pixelpaper.data.edit.Homography
import com.khovakrishnapilato.pixelpaper.data.edit.Mark
import com.khovakrishnapilato.pixelpaper.data.edit.MarkPoint
import com.khovakrishnapilato.pixelpaper.data.edit.MarkTool
import com.khovakrishnapilato.pixelpaper.data.edit.Spot
import java.util.IdentityHashMap
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

/**
 * Draws marks where the recipe puts them. Pen and highlighter are strokes of androidx.ink.
 *
 * Working out the shape of a stroke is the dear part, so each is worked out once and kept for as long as its mark is
 * drawn: moving and zooming the picture only moves the shapes, until they are enlarged enough to show it.
 */
class MarkPainter {
    /** Brings in a native library: most photographs have no stroke on them, and never wait for it. */
    private val renderer by lazy(LazyThreadSafetyMode.NONE) { CanvasStrokeRenderer.create() }

    /** By identity: a mark never changes, and comparing two would read all their points. */
    private var strokes = IdentityHashMap<Mark, Stroke>()

    /** Where [strokes] were laid, and from there to where they are drawn now. */
    private var laid: Homography? = null
    private val moved = Matrix()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()

    /** [toCanvas] places a photograph of [width] by [height]. */
    fun draw(canvas: Canvas, marks: List<Mark>, toCanvas: Homography, width: Int, height: Int) {
        val base = settle(toCanvas)
        val kept = IdentityHashMap<Mark, Stroke>()
        for (mark in marks) {
            if (mark.points.isEmpty()) continue
            if (mark.tool.isStroke) {
                val stroke = strokes[mark] ?: strokeOf(mark, base.lay(mark, width, height))
                kept[mark] = stroke
                renderer.draw(canvas, stroke, moved)
            } else {
                draw(canvas, mark, toCanvas.lay(mark, width, height))
            }
        }
        strokes = kept
    }

    /** Keeps the strokes where they were laid while only their place changes; otherwise they are laid again. */
    private fun settle(toCanvas: Homography): Homography {
        val before = laid
        val move = before?.let { toCanvas * it.inverse() }
        val values = move?.toAffineFloats()
        if (before != null && values != null && move.scaleAt(0.0, 0.0) in SAME_SHAPE) {
            moved.setValues(values)
            return before
        }
        strokes.clear()
        moved.reset()
        laid = toCanvas
        return toCanvas
    }

    private class Laid(val places: List<Spot>, val thickness: Float)

    private fun Homography.lay(mark: Mark, width: Int, height: Int): Laid {
        fun x(point: MarkPoint) = point.x.toDouble() * width
        fun y(point: MarkPoint) = point.y.toDouble() * height
        val first = mark.points.first()
        val thickness = mark.width * max(width, height) * scaleAt(x(first), y(first))
        return Laid(mark.points.map { map(x(it), y(it)) }, thickness.toFloat().coerceAtLeast(MIN_THICKNESS))
    }

    private fun draw(canvas: Canvas, mark: Mark, laid: Laid) {
        val places = laid.places
        val thickness = laid.thickness
        paint.color = mark.color
        paint.strokeWidth = thickness
        paint.style = Paint.Style.STROKE
        when (mark.tool) {
            MarkTool.PEN, MarkTool.HIGHLIGHTER -> Unit

            MarkTool.LINE -> drawLine(canvas, places)

            MarkTool.ARROW -> drawArrow(canvas, places, thickness)

            MarkTool.RECTANGLE -> canvas.drawPath(polygon(places), paint)

            MarkTool.ELLIPSE -> if (places.size == BOX) canvas.drawPath(polygon(round(places)), paint)

            MarkTool.REDACT -> {
                paint.style = Paint.Style.FILL
                canvas.drawPath(polygon(places), paint)
            }

            MarkTool.TEXT -> drawText(canvas, mark, places)
        }
    }

    private fun strokeOf(mark: Mark, laid: Laid): Stroke {
        val inputs = MutableStrokeInputBatch()
        laid.places.forEachIndexed { index, place ->
            inputs.add(
                InputToolType.TOUCH,
                place.x.toFloat(),
                place.y.toFloat(),
                index * STEP_MILLIS,
                pressure = mark.points[index].pressure.coerceIn(0f, 1f),
            )
        }
        return Stroke(brush(mark.tool, mark.color, laid.thickness), inputs)
    }

    private fun drawLine(canvas: Canvas, places: List<Spot>) {
        if (places.size < 2) return
        val (from, to) = places
        canvas.drawLine(from.x.toFloat(), from.y.toFloat(), to.x.toFloat(), to.y.toFloat(), paint)
    }

    private fun drawArrow(canvas: Canvas, places: List<Spot>, thickness: Float) {
        drawLine(canvas, places)
        if (places.size < 2) return
        val (from, to) = places
        val angle = atan2(to.y - from.y, to.x - from.x)
        val length = (thickness * HEAD_LENGTH).toDouble().coerceAtMost(hypot(to.x - from.x, to.y - from.y))
        listOf(-HEAD_ANGLE, HEAD_ANGLE).forEach { side ->
            canvas.drawLine(
                to.x.toFloat(),
                to.y.toFloat(),
                (to.x - length * cos(angle + side)).toFloat(),
                (to.y - length * sin(angle + side)).toFloat(),
                paint,
            )
        }
    }

    private fun drawText(canvas: Canvas, mark: Mark, places: List<Spot>) {
        if (places.size < 2) return
        val (start, along) = places
        paint.style = Paint.Style.FILL
        paint.textSize = hypot(along.x - start.x, along.y - start.y).toFloat()
        canvas.withSave {
            translate(start.x.toFloat(), start.y.toFloat())
            rotate(Math.toDegrees(atan2(along.y - start.y, along.x - start.x)).toFloat())
            mark.text.lines().forEachIndexed { index, line ->
                drawText(line, 0f, paint.textSize * (1f + index * LINE_HEIGHT), paint)
            }
        }
    }

    private fun polygon(places: List<Spot>): Path = path.apply {
        rewind()
        places.forEachIndexed { index, place ->
            val (x, y) = place
            if (index == 0) moveTo(x.toFloat(), y.toFloat()) else lineTo(x.toFloat(), y.toFloat())
        }
        close()
    }

    private fun round(corners: List<Spot>): List<Spot> {
        val square = Homography.squareTo(corners)
        return List(ROUND_POINTS) {
            val angle = 2 * Math.PI * it / ROUND_POINTS
            square.map(HALF + HALF * cos(angle), HALF + HALF * sin(angle))
        }
    }

    companion object {
        private const val MIN_THICKNESS = 1f
        private const val BOX = 4

        /** Enlarged less than this, the shape of a stroke still has no corners to see. */
        private val SAME_SHAPE = 0.5..2.0
        private const val STEP_MILLIS = 8L
        private const val HEAD_LENGTH = 5f
        private const val HEAD_ANGLE = 0.5
        private const val LINE_HEIGHT = 1.2f
        private const val ROUND_POINTS = 72
        private const val HALF = 0.5
        private const val EPSILON = 0.1f
        private const val HIGHLIGHT_ALPHA = 110

        /** The same for the stroke under the finger and for the finished one. */
        fun brush(tool: MarkTool, color: Int, thickness: Float): Brush = if (tool == MarkTool.HIGHLIGHTER) {
            Brush.createWithColorIntArgb(
                StockBrushes.highlighter(),
                ColorUtils.setAlphaComponent(color, HIGHLIGHT_ALPHA),
                thickness,
                EPSILON,
            )
        } else {
            Brush.createWithColorIntArgb(StockBrushes.pressurePen(), color, thickness, EPSILON)
        }
    }
}
