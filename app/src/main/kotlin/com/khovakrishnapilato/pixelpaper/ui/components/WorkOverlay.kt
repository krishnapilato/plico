package com.khovakrishnapilato.pixelpaper.ui.components

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.khovakrishnapilato.pixelpaper.R
import com.khovakrishnapilato.pixelpaper.media.Step
import com.khovakrishnapilato.pixelpaper.state.Progress
import com.khovakrishnapilato.pixelpaper.state.Work
import com.khovakrishnapilato.pixelpaper.ui.theme.LocalDark
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * A long job over everything: what lies below is blurred (see [workBlur]), and in the middle, over a soft line on
 * what is happening, sit the pages that are worked on or, with none to show, the loading indicator of Android.
 */
@Composable
fun WorkOverlay(work: Work, modifier: Modifier = Modifier) {
    val progress by work.progress.collectAsStateWithLifecycle()
    // Kept while it fades away.
    var last by remember { mutableStateOf<Progress?>(null) }
    progress?.let { last = it }
    val haptics = LocalHapticFeedback.current
    // A job that reached its last step ends with a firm tap; one that was cancelled ends quietly.
    LaunchedEffect(progress == null) {
        val step = last?.step
        if (progress == null && step != null && step.done >= step.total) {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        }
    }
    AnimatedVisibility(
        visible = progress != null,
        enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
        exit = fadeOut(MaterialTheme.motionScheme.defaultEffectsSpec()),
        modifier = modifier,
    ) {
        NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None)) { work.cancel() }
        val scheme = MaterialTheme.colorScheme
        val veil = if (LocalDark.current) scheme.scrim.copy(alpha = SCRIM) else scheme.surface.copy(alpha = DAY_VEIL)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(veil)
                // Nothing below is touched, as this lies over it. Consuming the touches would also take them from the
                // button to cancel, whenever the finger moves a hair while it taps.
                .pointerInput(Unit) {},
        ) {
            last?.let { WorkMessage(it, work::cancel) }
        }
    }
}

/**
 * Blurs what lies under a running job. The screens below are never composed again for it: only their layer is drawn
 * once more, and only when the radius takes one of its few steps.
 */
@Composable
fun Modifier.workBlur(work: Work): Modifier {
    val busy by remember(work) { work.progress.map { it != null }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initialValue = false)
    val share = animateFloatAsState(
        targetValue = if (busy) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.slowEffectsSpec(),
        label = "blur",
    )
    val step by remember { derivedStateOf { (share.value * BLUR_STEPS).roundToInt() } }
    return graphicsLayer {
        val radius = BLUR.toPx() * step / BLUR_STEPS
        renderEffect = if (radius > 0f) BlurEffect(radius, radius) else null
        clip = radius > 0f
    }
}

@Composable
internal fun WorkMessage(progress: Progress, onCancel: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val step = progress.step
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).widthIn(max = 320.dp).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // A document shows its pages from the start, onto an empty band: nothing spins above them.
        if (step?.sheet != null || progress.label in listOf(R.string.work_gathering, R.string.work_creating)) {
            Pile(step)
        } else {
            LoadingIndicator(Modifier.size(96.dp))
        }
        Text(
            text = stringResource(progress.label),
            style = MaterialTheme.typography.headlineSmall,
            color = scheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
        Crossfade(hintOf(progress), animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec()) { hint ->
            Text(
                text = hint,
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                // The one thing said aloud: it changes a few times in a job, the count at every page.
                modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        if (step != null) Count(step)
        TextButton(onClick = onCancel, shapes = ButtonDefaults.shapes()) {
            Text(stringResource(R.string.action_cancel))
        }
    }
}

@Composable
private fun Count(step: Step) {
    if (step.sheet == null) {
        if (step.total <= 1) return
        val share by shareOf(step)
        LinearWavyProgressIndicator(progress = { share }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
    }
    val label = if (step.sheet == null) R.string.work_count else R.string.work_page
    Text(
        text = stringResource(label, step.done, step.total),
        // Figures of one width, so that the line does not shake while it counts.
        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * The pages as they are worked on: each lands on the ones before it. Nothing is drawn over them: the count below
 * says how far it is. Pages faster than a sheet can fall are skipped: the one on top is always the latest.
 */
@Composable
private fun Pile(step: Step?) {
    val latest by rememberUpdatedState(step)
    // A page already made when this appears lies there at once.
    val pile = remember { mutableStateListOf<Step>().apply { step?.takeIf { it.sheet != null }?.let(::add) } }
    val landing = remember { Animatable(1f) }
    val fall = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(fall) {
        snapshotFlow { latest }.collect { next ->
            if (next?.sheet == null || next == pile.lastOrNull()) return@collect
            landing.snapTo(0f)
            pile += next
            if (pile.size > PILE_SHEETS) pile.removeAt(0)
            // Each page is felt as it lands, a tick as light as a sheet.
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            landing.animateTo(1f, fall)
        }
    }
    Box(Modifier.padding(top = 16.dp).size(PILE_WIDTH, PILE_HEIGHT)) {
        for (page in pile) {
            key(page.done) {
                page.sheet?.let { sheet ->
                    Cover(
                        path = sheet.path,
                        recipe = sheet.recipe,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val height = if (page == pile.lastOrNull()) 1f - landing.value else 0f
                                rotationZ = ANGLES[page.done % ANGLES.size] * (1f + height)
                                translationY = -FALL.toPx() * height
                                scaleX = 1f + height * LIFTED_SCALE
                                scaleY = scaleX
                                alpha = (1f - height).coerceIn(0f, 1f)
                            }
                            .paperShadow(PileShape, lift = 3.dp, strength = paperStrength())
                            .clip(PileShape)
                            .paperLight(PILE_CORNER, paperStrength()),
                    )
                }
            }
        }
    }
}

@Composable
private fun shareOf(step: Step?): State<Float> = animateFloatAsState(
    targetValue = if (step == null) 0f else step.done.toFloat() / step.total,
    animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
    label = "share",
)

/** The pages of a document have a line for each part of the way; the last is for the last page. */
@Composable
@ReadOnlyComposable
private fun hintOf(progress: Progress): String {
    val step = progress.step
    if (step?.sheet == null) return stringResource(hintOf(progress.label))
    val hints = stringArrayResource(
        if (progress.label == R.string.work_gathering) R.array.work_gathering_hints else R.array.work_creating_hints,
    )
    return hints[hintAt(step.done, step.total, hints.size)]
}

internal fun hintAt(done: Int, total: Int, hints: Int): Int =
    if (done >= total) hints - 1 else (done - 1) * (hints - 1) / (total - 1)

@StringRes
private fun hintOf(@StringRes label: Int): Int = when (label) {
    R.string.work_gathering -> R.string.work_gathering_hint
    R.string.work_creating -> R.string.work_creating_hint
    R.string.work_importing -> R.string.work_importing_hint
    R.string.work_preparing -> R.string.work_preparing_hint
    R.string.work_saving -> R.string.work_saving_hint
    else -> R.string.work_hint
}

private val BLUR = 24.dp
private const val BLUR_STEPS = 6
private const val SCRIM = 0.4f
private const val DAY_VEIL = 0.7f
private const val PILE_SHEETS = 4
private val PILE_WIDTH = 144.dp
private val PILE_HEIGHT = 192.dp
private val PILE_CORNER = 8.dp
private val PileShape = RoundedCornerShape(PILE_CORNER)
private val FALL = 56.dp
private const val LIFTED_SCALE = 0.12f

/** How askew each sheet lies: always the same for the same page. */
private val ANGLES = floatArrayOf(-3f, 2f, -1.5f, 4f, -4.5f, 1f, 3f)
