package com.khovakrishnapilato.pixelpaper.ui.settings

import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.khovakrishnapilato.pixelpaper.R
import com.khovakrishnapilato.pixelpaper.ui.components.ActionIcon
import com.khovakrishnapilato.pixelpaper.ui.components.rowColors
import kotlin.math.hypot
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** A setting with a few answers, one to a row. The page dissolves from the finger into the page with the new answer. */
@Composable
internal fun <T> ChoicePage(
    @StringRes title: Int,
    options: List<T>,
    current: T,
    onChoose: (T) -> Unit,
    onBack: () -> Unit,
    name: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    body: @Composable (T) -> String? = { null },
) {
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val dissolve = rememberDissolve()
    Scaffold(
        modifier = modifier.dissolved(dissolve).nestedScroll(scroll.nestedScrollConnection),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(stringResource(title)) },
                navigationIcon = { ActionIcon(R.drawable.ic_back, R.string.action_back, onBack) },
                scrollBehavior = scroll,
            )
        },
    ) { padding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(16.dp)
                .selectableGroup(),
        ) {
            Options(options, current, onChoose, dissolve, name, body)
        }
    }
}

@Composable
private fun <T> Options(
    options: List<T>,
    current: T,
    onChoose: (T) -> Unit,
    dissolve: Dissolve,
    name: @Composable (T) -> String,
    body: @Composable (T) -> String?,
) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val answer by rememberUpdatedState(current)
    val choose by rememberUpdatedState(onChoose)
    // The dot moves at once; the page follows when the answer has been taken.
    var asked by remember(current) { mutableStateOf(current) }
    options.forEachIndexed { index, option ->
        var middle by remember { mutableStateOf(Offset.Zero) }
        SegmentedListItem(
            selected = option == asked,
            onClick = {
                if (option == asked) return@SegmentedListItem
                asked = option
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                scope.launch {
                    delay(DOT_MILLIS)
                    dissolve.from(middle) {
                        choose(option)
                        withTimeoutOrNull(ANSWER_MILLIS) { snapshotFlow { answer }.first { it == option } }
                        // The first frames of the new page are the heavy ones: they pass under the old one.
                        repeat(HEAVY_FRAMES) { withFrameNanos { } }
                    }
                }
            },
            shapes = ListItemDefaults.segmentedShapes(index, options.size),
            colors = rowColors(),
            leadingContent = { RadioButton(option == asked, onClick = null) },
            supportingContent = body(option)?.let { { Text(it) } },
            modifier = Modifier.onGloballyPositioned { middle = it.boundsInRoot().center },
        ) { Text(name(option)) }
    }
}

/** The page as it was dissolves, from the finger outwards, into the page as it is. */
@Stable
internal class Dissolve(private val layer: GraphicsLayer) {
    private var before by mutableStateOf<ImageBitmap?>(null)
    private var center = Offset.Zero
    private val gone = Animatable(0f)
    private val paint = Paint()

    /** [change] returns when the new page is there: until then one sees the old one. */
    suspend fun from(point: Offset, change: suspend () -> Unit) {
        // A page not drawn yet has nothing to dissolve from.
        if (layer.size == IntSize.Zero) return change()
        center = point
        gone.snapTo(0f)
        before = layer.toImageBitmap()
        try {
            change()
            gone.animateTo(1f, tween(DISSOLVE_MILLIS, easing = FastOutSlowInEasing))
        } finally {
            before = null
        }
    }

    fun draw(scope: ContentDrawScope) = with(scope) {
        layer.record { scope.drawContent() }
        drawLayer(layer)
        before?.let { picture ->
            val far = hypot(maxOf(center.x, size.width - center.x), maxOf(center.y, size.height - center.y))
            val edge = 2 * far * gone.value + 1f
            drawContext.canvas.saveLayer(size.toRect(), paint)
            drawImage(picture)
            // As wide as the page: no line runs over it, the words only turn into others.
            val hole = Brush.radialGradient(
                (1f - far / edge).coerceAtLeast(0f) to Color.Black.copy(alpha = (edge / far).coerceAtMost(1f)),
                1f to Color.Transparent,
                center = center,
                radius = edge,
            )
            drawRect(hole, blendMode = BlendMode.DstOut)
            drawContext.canvas.restore()
        }
    }
}

private fun Modifier.dissolved(by: Dissolve): Modifier = drawWithContent { by.draw(this) }

@Composable
private fun rememberDissolve(): Dissolve {
    val layer = rememberGraphicsLayer()
    return remember(layer) { Dissolve(layer) }
}

private const val DOT_MILLIS = 250L
private const val ANSWER_MILLIS = 1_500L
private const val HEAVY_FRAMES = 3
private const val DISSOLVE_MILLIS = 1_100
