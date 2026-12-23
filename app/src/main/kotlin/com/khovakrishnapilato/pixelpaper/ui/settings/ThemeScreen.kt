package com.khovakrishnapilato.pixelpaper.ui.settings

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.khovakrishnapilato.pixelpaper.R
import com.khovakrishnapilato.pixelpaper.data.ThemeChoice

@Composable
fun ThemeScreen(model: SettingsViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val preference by model.preference.collectAsStateWithLifecycle()
    ChoicePage(
        title = R.string.settings_theme,
        options = ThemeChoice.entries,
        current = preference.theme,
        onChoose = model::setTheme,
        onBack = onBack,
        name = { stringResource(it.label) },
        modifier = modifier,
    )
}

@get:StringRes
internal val ThemeChoice.label: Int
    get() = when (this) {
        ThemeChoice.DARK -> R.string.theme_dark
        ThemeChoice.LIGHT -> R.string.theme_light
        ThemeChoice.SYSTEM -> R.string.theme_system
    }
