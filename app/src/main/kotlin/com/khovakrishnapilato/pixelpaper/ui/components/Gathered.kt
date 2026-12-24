package com.khovakrishnapilato.pixelpaper.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.khovakrishnapilato.pixelpaper.media.Thumbnail
import kotlinx.coroutines.delay

/** Photographs become a document: they open like a hand of cards, close on one another, and a band holds them. */
@Composable
internal fun Gathered(pages: List<Thumbnail>, modifier: Modifier = Modifier) {
    val spread = remember { Animatable(0f) }
    val band = remember { Animatable(0f) }
    val slide = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    val wrap = MaterialTheme.motionScheme.slowEffectsSpec<Float>()
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(pages.isEmpty()) {
        if (pages.isEmpty()) return@LaunchedEffect
        spread.animateTo(1f, slide)
        // Long enough to know one's own pages.
        delay(HOLD_MILLIS)
        spread.animateTo(0f, slide)
        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        band.animateTo(1f, wrap)
    }
    Box(modifier.padding(top = 16.dp).size(PILE_WIDTH, PILE_HEIGHT)) {
        // The first page is on top.
        for ((index, page) in pages.withIndex().reversed()) {
            val place = index - (pages.size - 1) / 2f
            Cover(
                path = page.path,
                recipe = page.recipe,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val askew = if (index == 0) 0f else ANGLES[index % ANGLES.size]
                        rotationZ = place * FAN_ANGLE * spread.value + askew * (1f - spread.value)
                        translationX = place * FAN_STEP.toPx() * spread.value
                    }
                    .paperShadow(PileShape, lift = 3.dp, strength = paperStrength())
                    .clip(PileShape)
                    .paperLight(PILE_CORNER, paperStrength()),
            )
        }
        val color = MaterialTheme.colorScheme.primaryContainer
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .offset(y = -BAND_RISE)
                .fillMaxWidth()
                .height(BAND_HEIGHT)
                .graphicsLayer {
                    scaleX = band.value
                    transformOrigin = TransformOrigin(0f, 0f)
                }
                .drawBehind { drawBand(color) },
        )
    }
}

/** As many as can be told apart in a hand. */
const val HAND = 5
private const val HOLD_MILLIS = 350L
private const val FAN_ANGLE = 7f
private val FAN_STEP = 26.dp
private val BAND_RISE = 28.dp
private val BAND_HEIGHT = 40.dp
