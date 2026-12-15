package com.khovakrishnapilato.pixelpaper.ui.settings

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.khovakrishnapilato.pixelpaper.R
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The page of Plico on the web: where the app sends whoever wants it, and what it can not reach by itself. */
internal const val SITE = "https://krishnapilato.github.io/plico/"

/** A promise that can be checked: at a touch the app really tries to go online, and shows what Android answers. */
@Composable
internal fun PrivacySheet(onDismiss: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var trying by remember { mutableStateOf(false) }
    var answer by remember { mutableStateOf<String?>(null) }
    // Whole from the start: the button is never below the edge.
    val sheet = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.privacy_title), style = MaterialTheme.typography.headlineSmall)
                Text(
                    stringResource(R.string.privacy_share),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Exchange(if (trying) WAITING else answer)
            Button(
                onClick = {
                    trying = true
                    scope.launch {
                        answer = tryToGoOnline()
                        trying = false
                        haptics.performHapticFeedback(HapticFeedbackType.Reject)
                    }
                },
                enabled = !trying,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.privacy_try)) }
        }
    }
}

/** What is asked and what comes back, as they are. The room for the answer is there from the start. */
@Composable
private fun Exchange(answer: String?) {
    val scheme = MaterialTheme.colorScheme
    val label = MaterialTheme.typography.labelMedium
    val code = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(scheme.surfaceContainerLowest, MaterialTheme.shapes.large)
            .padding(16.dp),
    ) {
        Text(stringResource(R.string.privacy_plico), style = label, color = scheme.primary)
        Text("GET $SITE", style = code, color = scheme.onSurface)
        Text(
            text = stringResource(R.string.privacy_android),
            style = label,
            color = scheme.primary,
            modifier = Modifier.padding(top = 8.dp),
        )
        Crossfade(answer, animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(), label = "answer") { text ->
            Text(
                text = text.orEmpty(),
                style = code,
                color = if (text == WAITING) scheme.onSurfaceVariant else scheme.error,
                minLines = ANSWER_LINES,
                modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

/** Never sooner than the eye can follow: the refusal comes back at once, as nothing ever leaves the phone. */
private suspend fun tryToGoOnline(): String = coroutineScope {
    val answer = async { callHome() }
    delay(FOLLOWED_MILLIS)
    answer.await()
}

/** A true call, like that of any app. Without the permission Android stops it before it has an address to reach. */
internal suspend fun callHome(): String = withContext(Dispatchers.IO) {
    val connection = URL(SITE).openConnection() as HttpURLConnection
    try {
        connection.connectTimeout = PATIENCE_MILLIS
        connection.readTimeout = PATIENCE_MILLIS
        "HTTP ${connection.responseCode}"
    } catch (refused: SecurityException) {
        refused.message.orEmpty()
    } catch (failed: IOException) {
        failed.message.orEmpty()
    } finally {
        connection.disconnect()
    }
}

private const val WAITING = "…"
private const val ANSWER_LINES = 2
private const val FOLLOWED_MILLIS = 300L
private const val PATIENCE_MILLIS = 5_000
