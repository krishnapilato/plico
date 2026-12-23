package com.khovakrishnapilato.pixelpaper.ui.settings

import android.app.LocaleManager
import android.os.LocaleList
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.khovakrishnapilato.pixelpaper.R
import java.util.Locale

/** Kept by Android, not by the app: it is the same choice one finds in the settings of the phone. */
@Composable
fun LanguageScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val locales = LocalContext.current.getSystemService(LocaleManager::class.java)
    val locale = LocalConfiguration.current.locales[0]
    ChoicePage(
        title = R.string.settings_language,
        options = LANGUAGES,
        current = locale.language,
        onChoose = { locales.applicationLocales = LocaleList.forLanguageTags(it) },
        onBack = onBack,
        name = { nameOf(it) },
        modifier = modifier,
        body = { nameOf(it, locale) },
    )
}

/** A language in its own words, so that whoever took the wrong one finds the way back, or in those of [reader]. */
internal fun nameOf(tag: String, reader: Locale = Locale.forLanguageTag(tag)): String =
    Locale.forLanguageTag(tag).getDisplayLanguage(reader).replaceFirstChar { it.titlecase(reader) }

private val LANGUAGES = listOf("en", "it")
