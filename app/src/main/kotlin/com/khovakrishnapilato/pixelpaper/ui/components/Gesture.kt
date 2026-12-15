package com.khovakrishnapilato.pixelpaper.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.khovakrishnapilato.pixelpaper.R
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * What an icon does when it is touched: the thing it stands for, in small. Each starts and ends at rest. Nothing is
 * composed again for it: only the layer of the icon moves.
 */
internal enum class Gesture(val play: GraphicsLayerScope.(Float) -> Unit) {
    /** Once round: what turns, and what is the same after a turn. */
    SPIN({ rotationZ = ROUND * it }),
    UNWIND({ rotationZ = -ROUND * it }),
    MIRROR({ rotationY = ROUND * it }),

    /** As far as it looks the same again: a cross, or the two ends of a slider that change places. */
    QUARTER({ rotationZ = ROUND / 4 * it }),
    HALF({ rotationZ = ROUND / 2 * it }),
    BACKWARDS({ rotationZ = -SWING * away(it) }),
    FORWARDS({ rotationZ = SWING * away(it) }),
    SHAKE({ rotationZ = SHIVER * sin(it * SHAKES * 2 * PI.toFloat()) * (1f - it) }),
    LEFT({ translationX = -HOP.toPx() * away(it) }),
    DOWN({ translationY = HOP.toPx() * away(it) }),
    UP({ translationY = -HOP.toPx() * away(it) }),
    OFF({
        translationX = HOP.toPx() * away(it)
        translationY = -HOP.toPx() * away(it)
    }),
    SWELL({
        scaleX = 1f + GROWTH * away(it)
        scaleY = scaleX
    }),
}

/** From nothing to one and back, as [progress] goes from nothing to one. */
internal fun away(progress: Float): Float = sin(progress * PI.toFloat())

internal fun gestureOf(@DrawableRes icon: Int): Gesture = when (icon) {
    R.drawable.ic_rotate -> Gesture.SPIN
    R.drawable.ic_untrash -> Gesture.UP
    R.drawable.ic_flip -> Gesture.MIRROR
    R.drawable.ic_close -> Gesture.QUARTER
    R.drawable.ic_settings, R.drawable.ic_more -> Gesture.HALF
    R.drawable.ic_undo -> Gesture.BACKWARDS
    R.drawable.ic_redo -> Gesture.FORWARDS
    R.drawable.ic_restore -> Gesture.UNWIND
    R.drawable.ic_delete, R.drawable.ic_edit, R.drawable.ic_lock, R.drawable.ic_lock_open -> Gesture.SHAKE
    R.drawable.ic_back -> Gesture.LEFT
    R.drawable.ic_save, R.drawable.ic_print, R.drawable.ic_paste -> Gesture.DOWN
    R.drawable.ic_share -> Gesture.OFF
    else -> Gesture.SWELL
}

/** Plays the gesture of an icon once, from the start each time it is asked. */
@Stable
internal class GesturePlayer(private val scope: CoroutineScope) {
    private val progress = Animatable(1f)

    fun play() {
        scope.launch {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(MILLIS, easing = FastOutSlowInEasing))
        }
    }

    fun Modifier.plays(gesture: Gesture): Modifier = graphicsLayer {
        val at = progress.value
        if (at < 1f) gesture.play(this, at)
    }
}

@Composable
internal fun rememberGesturePlayer(): GesturePlayer {
    val scope = rememberCoroutineScope()
    return remember(scope) { GesturePlayer(scope) }
}

private val HOP = 5.dp
private const val MILLIS = 420
private const val ROUND = 360f
private const val SWING = 40f
private const val SHIVER = 16f
private const val SHAKES = 2.5f
private const val GROWTH = 0.2f
