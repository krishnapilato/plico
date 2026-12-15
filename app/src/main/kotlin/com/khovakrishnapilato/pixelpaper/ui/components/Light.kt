package com.khovakrishnapilato.pixelpaper.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp

/**
 * Light from above on a print: a faint sheen at the top, a little shade at the foot and a hairline catching the edge.
 * The brushes are made once per size, so a scrolling grid only replays them.
 */
fun Modifier.paperLight(corner: Dp = 0.dp, strength: Float = 1f): Modifier = drawWithCache {
    val sheen = Brush.verticalGradient(
        0f to Color.White.copy(alpha = SHEEN * strength),
        SHEEN_END to Color.Transparent,
    )
    val shade = Brush.verticalGradient(
        SHADE_START to Color.Transparent,
        1f to Color.Black.copy(alpha = SHADE * strength),
    )
    val radius = CornerRadius(corner.toPx())
    val line = 1.dp.toPx()
    val rim = Color.White.copy(alpha = RIM * strength)
    onDrawWithContent {
        drawContent()
        drawRect(sheen)
        drawRect(shade)
        drawRoundRect(
            color = rim,
            topLeft = Offset(line / 2, line / 2),
            size = Size(size.width - line, size.height - line),
            cornerRadius = radius,
            style = Stroke(line),
        )
    }
}

/** The shadow a sheet casts on the table: soft, a little below, never coloured. */
fun Modifier.paperShadow(shape: Shape, lift: Dp = 3.dp, strength: Float = 1f): Modifier = dropShadow(
    shape,
    Shadow(
        radius = lift * BLUR_PER_LIFT,
        color = Color.Black.copy(alpha = (SHADOW * strength).coerceAtMost(1f)),
        offset = DpOffset(0.dp, lift),
    ),
)

private const val SHEEN = 0.10f
private const val SHEEN_END = 0.4f
private const val SHADE = 0.22f
private const val SHADE_START = 0.6f
private const val RIM = 0.09f
private const val SHADOW = 0.55f
private const val BLUR_PER_LIFT = 3f
