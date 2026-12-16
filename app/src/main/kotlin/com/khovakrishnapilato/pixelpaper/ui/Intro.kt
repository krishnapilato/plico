package com.khovakrishnapilato.pixelpaper.ui

import android.graphics.drawable.AnimatedVectorDrawable
import android.widget.ImageView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.khovakrishnapilato.pixelpaper.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The opening, taken over from the system splash at the same place: the sheets of the icon land on the white circle and
 * the name is written under them, while the table is read behind. It stays [MIN_MILLIS] at least, and past that only as
 * long as the table still needs, never more than [LIMIT_MILLIS] more.
 */
@Composable
fun Intro(ready: StateFlow<Boolean>, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val name = stringResource(R.string.app_name)
    var written by remember { mutableIntStateOf(0) }
    val fade = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        delay(LETTERS_AFTER_MILLIS)
        repeat(name.length) {
            written = it + 1
            delay(LETTER_MILLIS)
        }
    }
    LaunchedEffect(Unit) {
        delay(MIN_MILLIS)
        withTimeoutOrNull(LIMIT_MILLIS) { ready.first { it } }
        fade.animateTo(0f, tween(FADE_MILLIS))
        onDone()
    }
    Box(
        modifier
            .fillMaxSize()
            .testTag(INTRO)
            .graphicsLayer { alpha = fade.value }
            .background(colorResource(R.color.surface))
            // Nothing behind it is touched while it lies on top.
            .clickable(interactionSource = null, indication = null, onClickLabel = null) {}
            .semantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        // The system draws its icon 240 dp wide inside a circle of 160: the same here, so the hand-over does not show.
        Box(Modifier.size(160.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
            AndroidView(
                factory = { context ->
                    ImageView(context).apply {
                        setImageResource(R.drawable.splash)
                        (drawable as AnimatedVectorDrawable).start()
                    }
                },
                modifier = Modifier.requiredSize(240.dp),
            )
        }
        Column(Modifier.graphicsLayer { translationY = 140.dp.toPx() }) {
            Row(horizontalArrangement = Arrangement.Center) {
                name.forEachIndexed { index, letter ->
                    val shown by animateFloatAsState(if (index < written) 1f else 0f, tween(LETTER_FADE_MILLIS))
                    Text(
                        letter.toString(),
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.graphicsLayer {
                            alpha = shown
                            translationY = (1 - shown) * 12.dp.toPx()
                        },
                    )
                }
            }
        }
    }
}

/** What tests wait to see gone before they touch the app. */
const val INTRO = "intro"

private const val MIN_MILLIS = 4_000L
private const val LIMIT_MILLIS = 2_500L
private const val LETTERS_AFTER_MILLIS = 2_200L
private const val LETTER_MILLIS = 300L
private const val LETTER_FADE_MILLIS = 400
private const val FADE_MILLIS = 320
