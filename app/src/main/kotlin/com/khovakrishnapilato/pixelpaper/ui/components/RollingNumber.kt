package com.khovakrishnapilato.pixelpaper.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle

/** A count that rolls as a counter does: up when there is one more, down when there is one less. */
@Composable
internal fun RollingNumber(
    value: Int,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
) {
    val motion = MaterialTheme.motionScheme
    AnimatedContent(
        targetState = value,
        transitionSpec = {
            val way = if (targetState > initialState) 1 else -1
            val enter = slideInVertically(motion.fastSpatialSpec()) { it * way } + fadeIn(motion.fastEffectsSpec())
            val exit = slideOutVertically(motion.fastSpatialSpec()) { -it * way } + fadeOut(motion.fastEffectsSpec())
            enter togetherWith exit using SizeTransform(clip = false)
        },
        label = "number",
        modifier = modifier,
    ) { Text(it.toString(), style = style, color = color) }
}
