package com.khovakrishnapilato.pixelpaper.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigation3.ui.NavDisplay
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventTransitionState.InProgress
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner

/** The screen below stays still: [outOfButton] is the whole of the movement, on the way in and on the way out. */
val OutOfButton: Map<String, Any> =
    NavDisplay.transitionSpec { still() } +
        NavDisplay.popTransitionSpec { still() } +
        NavDisplay.predictivePopTransitionSpec { still() }

// The member of the same name is internal to the library: only the extension can be meant.
@Suppress("MemberExtensionConflict")
private fun AnimatedContentTransitionScope<*>.still() =
    EnterTransition.None togetherWith ExitTransition.KeepUntilTransitionsFinished

/**
 * A screen that grows out of the button that was touched, and goes back into it. It is only uncovered, never scaled, as
 * the picture of the camera is not drawn by us. [covered] is when another screen lies over it, which is no way out.
 */
@Composable
fun Modifier.outOfButton(@DrawableRes icon: Int, iconSize: Dp, corner: Dp, covered: Boolean): Modifier {
    val opened = LocalOpenedItem.current
    val transition = LocalNavAnimatedContentScope.current.transition
    val isCovered by rememberUpdatedState(covered)
    // Coming back to it from another screen is no opening.
    var arrived by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(transition.currentState) { if (transition.currentState == EnterExitState.Visible) arrived = true }
    val spec = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    val dispatcher = LocalNavigationEventDispatcherOwner.current?.navigationEventDispatcher
    // Under a finger it goes exactly as far as the finger does.
    val share by transition.animateFloat({
        if (dispatcher.isHeld()) Even else spec
    }, label = "out of button") { state ->
        when (state) {
            EnterExitState.PreEnter -> if (arrived) 1f else 0f
            EnterExitState.Visible -> 1f
            EnterExitState.PostExit -> if (isCovered) 1f else 0f
        }
    }
    val scheme = MaterialTheme.colorScheme
    val painter = painterResource(icon)
    return drawWithContent {
        val open = share.coerceIn(0f, 1f)
        val button = opened.button
        if (open == 1f || button == null) return@drawWithContent drawContent()
        val hole = lerp(button, size.toRect(), open)
        val shape = Path().apply { addRoundRect(RoundRect(hole, CornerRadius(corner.toPx() * (1f - open)))) }
        clipPath(shape) {
            this@drawWithContent.drawContent()
            // It starts and ends as the button itself.
            val still = (1f - open / BUTTON_SHARE).coerceAtLeast(0f)
            drawRect(scheme.primary, alpha = still)
            val side = iconSize.toPx()
            translate(hole.center.x - side / 2, hole.center.y - side / 2) {
                with(painter) { draw(Size(side, side), still, ColorFilter.tint(scheme.onPrimary)) }
            }
        }
    }
}

private fun NavigationEventDispatcher?.isHeld() = this?.transitionState?.value is InProgress

/**
 * Pulled down, the screen goes back into its button under the finger, like the gesture of Android from the side: let go
 * early, it opens again.
 */
@Composable
fun Modifier.pulledDown(): Modifier {
    val dispatcher = LocalNavigationEventDispatcherOwner.current?.navigationEventDispatcher ?: return this
    val opened = LocalOpenedItem.current
    val transition = LocalNavAnimatedContentScope.current.transition
    val input = remember { DirectNavigationEventInput() }
    DisposableEffect(dispatcher, input) {
        dispatcher.addInput(input)
        onDispose { dispatcher.removeInput(input) }
    }
    val fling = with(LocalDensity.current) { FLING.toPx() }
    var pulling by remember { mutableStateOf(false) }
    var pulled by remember { mutableFloatStateOf(0f) }

    // The top edge has this far to go, so it stays under the finger.
    fun progress() = (pulled / (opened.button?.top ?: Float.MAX_VALUE)).coerceIn(0f, 1f)
    return draggable(
        orientation = Orientation.Vertical,
        state = rememberDraggableState { delta ->
            pulled += delta
            if (pulling) {
                input.backProgressed(NavigationEvent(progress = progress()))
            } else if (pulled > 0f && transition.targetState == EnterExitState.Visible) {
                pulling = true
                input.backStarted(NavigationEvent(progress = progress()))
            }
        },
        onDragStarted = { pulled = 0f },
        onDragStopped = { velocity ->
            if (pulling) {
                pulling = false
                val leaves = velocity > fling || (progress() > LEAVES && velocity > -fling)
                if (leaves) input.backCompleted() else input.backCancelled()
            }
        },
    )
}

private const val BUTTON_SHARE = 0.35f
private const val LEAVES = 0.25f
private val FLING = 600.dp
private val Even = tween<Float>(durationMillis = 350, easing = LinearEasing)
