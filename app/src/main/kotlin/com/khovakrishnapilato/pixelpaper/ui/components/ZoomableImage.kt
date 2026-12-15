package com.khovakrishnapilato.pixelpaper.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.khovakrishnapilato.pixelpaper.data.Limits
import com.khovakrishnapilato.pixelpaper.data.edit.Recipe
import com.khovakrishnapilato.pixelpaper.media.Photo
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * A photograph to look closely at. It is decoded at the size of the screen, and again at a larger one only while
 * it is zoomed in, so a fifty megapixel shot never sits in memory whole.
 */
@Composable
fun ZoomableImage(
    path: String,
    recipe: Recipe,
    contentDescription: String,
    modifier: Modifier = Modifier,
    onTap: () -> Unit = {},
    onDismiss: () -> Unit = {},
    /** A swipe up, when there is something to show from below; without it, up closes too. */
    onLift: (() -> Unit)? = null,
) {
    // Plain state while the finger drags it: no coroutine per movement, only one for the way back.
    val away = remember(path) { mutableFloatStateOf(0f) }
    val zoom = remember(path) { ZoomState() }
    val scope = rememberCoroutineScope()
    var homeward by remember(path) { mutableStateOf<Job?>(null) }
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val currentOnLift by rememberUpdatedState(onLift)
    val close by remember(zoom) { derivedStateOf { zoom.scale > CLOSE } }
    // What was shown last stays until the next one is ready.
    var shown by remember(path) { mutableStateOf<Photo?>(null) }
    val sheet = remember(path) { TurningSheet() }
    Box(
        modifier
            .fillMaxSize()
            .clipToBounds()
            .onSizeChanged { zoom.size = it }
            .pointerInput(zoom) {
                detectTapGestures(
                    onTap = { currentOnTap() },
                    onDoubleTap = { point -> scope.launch { zoom.toggle(point) } },
                )
            }
            .pointerInput(zoom) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    homeward?.cancel()
                    if (!followFingers(zoom, away)) return@awaitEachGesture
                    val far = abs(away.floatValue) > size.height * LEAVE
                    val lift = currentOnLift.takeIf { away.floatValue < 0f }
                    if (far && lift == null) {
                        currentOnDismiss()
                    } else {
                        if (far) lift?.invoke()
                        homeward = scope.launch {
                            animate(away.floatValue, 0f, animationSpec = Settle) { value, _ -> away.floatValue = value }
                        }
                    }
                }
            }
            .graphicsLayer {
                translationY = away.floatValue
                val shrink = 1f - min(abs(away.floatValue) / size.height.coerceAtLeast(1f), 1f) * SHRINK
                scaleX = shrink
                scaleY = shrink
            },
    ) {
        val photo = Photo(path, recipe, if (close) Limits.ZOOM_PIXELS else Limits.VIEWER_PIXELS)
        AsyncImage(
            model = rememberPhotoRequest(photo, shown?.key),
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            onSuccess = { state ->
                val turned = shown?.let { recipe.turnedSince(it.recipe) } ?: 0
                shown = photo
                sheet.lands(state.result.image.width, state.result.image.height, turned)
                if (turned != 0) scope.launch { sheet.settle() }
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val fit = sheet.fit(size.width, size.height)
                    scaleX = zoom.scale * fit
                    scaleY = zoom.scale * fit
                    rotationZ = sheet.angle
                    translationX = zoom.offset.x
                    translationY = zoom.offset.y
                },
        )
    }
}

/**
 * Two fingers, or one on a photograph that is zoomed in, move it. One finger on a photograph at rest: sideways belongs
 * to the pager, up and down to [away]. True when it went there.
 */
private suspend fun AwaitPointerEventScope.followFingers(zoom: ZoomState, away: MutableFloatState): Boolean {
    val start = currentEvent.changes.first().position
    var leaving = false
    do {
        val event = awaitPointerEvent()
        val change = event.changes.first()
        val moved = change.position - start
        val resting = event.changes.size == 1 && zoom.scale == 1f
        leaving = leaving || (resting && moved.isUpright(viewConfiguration.touchSlop))
        if (leaving) {
            away.floatValue = moved.y
            change.consume()
        } else if (!resting) {
            zoom.follow(event)
        }
    } while (event.changes.any { it.pressed })
    return leaving
}

private fun Offset.isUpright(slop: Float) = abs(y) > slop && abs(y) > abs(x) * 2

private fun ZoomState.follow(event: PointerEvent) {
    val factor = event.calculateZoom()
    val pan = event.calculatePan()
    if (factor == 1f && pan == Offset.Zero) return
    transform(event.calculateCentroid(useCurrent = false), pan, factor)
    event.changes.forEach { if (it.pressed) it.consume() }
}

@Composable
private fun rememberPhotoRequest(photo: Photo, shown: String?): ImageRequest {
    val context = LocalContext.current
    return remember(photo, context) {
        ImageRequest.Builder(context)
            .data(photo)
            .size(photo.longSide)
            .memoryCacheKey(photo.key)
            .placeholderMemoryCacheKey(shown)
            // Only the first time: between two versions the old one, of another shape, would show behind the new.
            .crossfade(shown == null)
            .build()
    }
}

/**
 * A photograph that has been turned arrives already turned: it is shown as it lay before, and from there the sheet
 * goes round to its new place, its size going with it.
 */
@Stable
private class TurningSheet {
    var angle by mutableFloatStateOf(0f)
        private set
    private var width = 1f
    private var height = 1f

    fun lands(width: Int, height: Int, turned: Int) {
        this.width = width.toFloat()
        this.height = height.toFloat()
        // Three quarters one way are one the other way.
        angle -= if (turned > HALF_TURN) turned - 2 * HALF_TURN else turned
    }

    suspend fun settle() = animate(angle, 0f, animationSpec = Settle) { value, _ -> angle = value }

    /** How much smaller or larger it has to be, part of the way round, to fit as it does when it lies straight. */
    fun fit(roomWidth: Float, roomHeight: Float): Float {
        if (angle == 0f) return 1f
        val straight = min(roomWidth / width, roomHeight / height)
        val across = min(roomWidth / height, roomHeight / width)
        return 1f + (across / straight - 1f) * abs(sin(Math.toRadians(angle.toDouble()))).toFloat()
    }

    private companion object {
        const val HALF_TURN = 180
    }
}

@Stable
class ZoomState {
    var scale by mutableFloatStateOf(1f)
        private set
    var offset by mutableStateOf(Offset.Zero)
        private set
    internal var size = IntSize.Zero

    fun transform(centroid: Offset, pan: Offset, zoom: Float) {
        val next = (scale * zoom).coerceIn(1f, MAX)
        val middle = Offset(size.width / 2f, size.height / 2f)
        val factor = next / scale
        offset = bounded((offset - (centroid - middle)) * factor + (centroid - middle) + pan, next)
        scale = next
    }

    suspend fun toggle(point: Offset) {
        val target = if (scale > 1f) 1f else DOUBLE
        val middle = Offset(size.width / 2f, size.height / 2f)
        val end = if (target == 1f) Offset.Zero else bounded((middle - point) * (target - 1f), target)
        val startScale = scale
        val startOffset = offset
        val progress = Animatable(0f, Float.VectorConverter)
        progress.animateTo(1f, Settle) {
            scale = startScale + (target - startScale) * value
            offset = startOffset + (end - startOffset) * value
        }
    }

    private fun bounded(offset: Offset, scale: Float): Offset {
        val x = size.width * (scale - 1f) / 2f
        val y = size.height * (scale - 1f) / 2f
        return Offset(offset.x.coerceIn(-x, x), offset.y.coerceIn(-y, y))
    }

    private companion object {
        const val MAX = 8f
        const val DOUBLE = 2.5f
    }
}

private const val CLOSE = 1.6f

/** Soft and without a bounce: the photograph settles where it belongs. */
private val Settle = spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)

/** Past this share of the height the photograph is let go. */
private const val LEAVE = 0.14f
private const val SHRINK = 0.3f
