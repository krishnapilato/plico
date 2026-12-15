package com.khovakrishnapilato.pixelpaper.ui

import android.text.format.Formatter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.khovakrishnapilato.pixelpaper.data.Limits
import com.khovakrishnapilato.pixelpaper.state.UiText
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

private val DATE = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
private val DATE_TIME = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)

/** In the language of the app, which can change while it runs. */
private fun DateTimeFormatter.write(millis: Long): String =
    withLocale(Locale.getDefault()).format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))

fun formatDate(millis: Long): String = DATE.write(millis)

fun formatDateTime(millis: Long): String = DATE_TIME.write(millis)

/** Whole days before the trash lets go, never below zero. */
fun daysLeft(deletedAt: Long, now: Long): Int {
    val gone = Duration.ofMillis(now - deletedAt).toDays()
    return (Limits.TRASH_DAYS - gone).coerceIn(0, Limits.TRASH_DAYS).toInt()
}

@Composable
@ReadOnlyComposable
fun formatBytes(bytes: Long): String = Formatter.formatShortFileSize(LocalContext.current, bytes)

@Composable
@ReadOnlyComposable
fun UiText.resolve(): String = when (this) {
    is UiText.Plain -> stringResource(id)
    is UiText.Counted -> pluralStringResource(id, count, count)
}
