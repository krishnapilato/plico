package com.khovakrishnapilato.pixelpaper.ui.settings

import android.app.LocaleManager
import android.os.LocaleList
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.khovakrishnapilato.pixelpaper.R
import com.khovakrishnapilato.pixelpaper.ui.components.ActionIcon
import com.khovakrishnapilato.pixelpaper.ui.components.rowColors
import java.util.Locale
import kotlin.math.hypot
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Kept by Android, not by the app: it is the same choice one finds in the settings of the phone. */
@Composable
fun LanguageScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val dissolve = rememberDissolve()
    Scaffold(
        modifier = modifier.dissolved(dissolve).nestedScroll(scroll.nestedScrollConnection),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(stringResource(R.string.settings_language)) },
                navigationIcon = { ActionIcon(R.drawable.ic_back, R.string.action_back, onBack) },
                scrollBehavior = scroll,
            )
        },
    ) { padding ->
        Languages(dissolve, Modifier.verticalScroll(rememberScrollState()).padding(padding).padding(16.dp))
    }
}

@Composable
private fun Languages(dissolve: Dissolve, modifier: Modifier = Modifier) {
    val locales = LocalContext.current.getSystemService(LocaleManager::class.java)
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val locale = LocalConfiguration.current.locales[0]
    val spoken by rememberUpdatedState(locale.language)
    // The dot moves at once; the words follow when Android has them.
    var asked by remember(locale) { mutableStateOf(locale.language) }
    Column(
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        modifier = modifier.selectableGroup(),
    ) {
        LANGUAGES.forEachIndexed { index, tag ->
            var middle by remember { mutableStateOf(Offset.Zero) }
            SegmentedListItem(
                selected = tag == asked,
                onClick = {
                    if (tag == asked) return@SegmentedListItem
                    asked = tag
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    scope.launch {
                        delay(DOT_MILLIS)
                        dissolve.from(middle) {
                            locales.applicationLocales = LocaleList.forLanguageTags(tag)
                            withTimeoutOrNull(ANSWER_MILLIS) { snapshotFlow { spoken }.first { it == tag } }
                            // The first frames in another language are the heavy ones: they pass under the old page.
                            repeat(HEAVY_FRAMES) { withFrameNanos { } }
                        }
                    }
                },
                shapes = ListItemDefaults.segmentedShapes(index, LANGUAGES.size),
                colors = rowColors(),
                leadingContent = { RadioButton(tag == asked, onClick = null) },
                supportingContent = { Text(nameOf(tag, locale)) },
                modifier = Modifier.onGloballyPositioned { middle = it.boundsInRoot().center },
            ) { Text(nameOf(tag)) }
        }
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

/** A language in its own words, so that whoever took the wrong one finds the way back, or in those of [reader]. */
internal fun nameOf(tag: String, reader: Locale = Locale.forLanguageTag(tag)): String =
    Locale.forLanguageTag(tag).getDisplayLanguage(reader).replaceFirstChar { it.titlecase(reader) }

private val LANGUAGES = listOf("en", "it")

private const val DOT_MILLIS = 250L
private const val ANSWER_MILLIS = 1_500L
private const val HEAVY_FRAMES = 3
private const val DISSOLVE_MILLIS = 1_100
