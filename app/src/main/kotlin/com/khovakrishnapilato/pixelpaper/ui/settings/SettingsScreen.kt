package com.khovakrishnapilato.pixelpaper.ui.settings

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.khovakrishnapilato.pixelpaper.BuildConfig
import com.khovakrishnapilato.pixelpaper.R
import com.khovakrishnapilato.pixelpaper.ui.Place
import com.khovakrishnapilato.pixelpaper.ui.components.ActionIcon
import com.khovakrishnapilato.pixelpaper.ui.components.rowColors
import com.khovakrishnapilato.pixelpaper.ui.formatBytes
import com.khovakrishnapilato.pixelpaper.ui.theme.LocalDark
import com.khovakrishnapilato.pixelpaper.ui.theme.Tone
import com.khovakrishnapilato.pixelpaper.ui.theme.Tones

@Composable
fun SettingsScreen(
    model: SettingsViewModel,
    onGo: (Place) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = modifier.nestedScroll(scroll.nestedScrollConnection),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = { ActionIcon(R.drawable.ic_back, R.string.action_back, onBack) },
                scrollBehavior = scroll,
            )
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                top = padding.calculateTopPadding(),
                end = 16.dp,
                bottom = padding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "library") { LibraryGroup(model, onGo) }
            item(key = "look") { LookGroup(model, onGo) }
            item(key = "about") { AboutGroup(onGo) }
        }
    }
}

@Composable
private fun LibraryGroup(model: SettingsViewModel, onGo: (Place) -> Unit) {
    val report by model.report.collectAsStateWithLifecycle()
    Group(stringResource(R.string.settings_library)) {
        val trashed = pluralStringResource(R.plurals.items, report.trashItems, report.trashItems)
        Row(
            place = 0,
            count = 2,
            icon = R.drawable.ic_storage,
            tone = Tones.Sage,
            title = stringResource(R.string.storage_title),
            body = stringResource(R.string.settings_storage_body, formatBytes(report.used), formatBytes(report.cache)),
            onClick = { onGo(Place.Storage) },
        )
        Row(
            place = 1,
            count = 2,
            icon = R.drawable.ic_delete,
            tone = Tones.Rose,
            title = stringResource(R.string.trash_title),
            body = stringResource(R.string.settings_trash_body, trashed),
            onClick = { onGo(Place.Trash) },
        )
    }
}

@Composable
private fun LookGroup(model: SettingsViewModel, onGo: (Place) -> Unit) {
    val preference by model.preference.collectAsStateWithLifecycle()
    Group(stringResource(R.string.settings_look)) {
        Row(
            place = 0,
            count = LOOK_ROWS,
            icon = R.drawable.ic_palette,
            tone = Tones.Ochre,
            title = stringResource(R.string.settings_theme),
            body = stringResource(preference.theme.label),
            onClick = { onGo(Place.Theme) },
        )
        Row(
            place = 1,
            count = LOOK_ROWS,
            icon = R.drawable.ic_translate,
            tone = Tones.Violet,
            title = stringResource(R.string.settings_language),
            body = nameOf(LocalConfiguration.current.locales[0].language),
            onClick = { onGo(Place.Language) },
        )
        ToggleRow(
            place = 2,
            count = LOOK_ROWS,
            icon = R.drawable.ic_grid,
            tone = Tones.Blue,
            title = stringResource(R.string.settings_compact),
            body = stringResource(R.string.settings_compact_body),
            checked = preference.compactGrid,
            onChange = model::setCompactGrid,
        )
        ToggleRow(
            place = LOOK_ROWS - 1,
            count = LOOK_ROWS,
            icon = R.drawable.ic_camera,
            tone = Tones.Teal,
            title = stringResource(R.string.settings_camera_grid),
            body = stringResource(R.string.settings_camera_grid_body),
            checked = preference.cameraGrid,
            onChange = model::setCameraGrid,
        )
    }
}

@Composable
private fun AboutGroup(onGo: (Place) -> Unit) {
    var privacy by remember { mutableStateOf(false) }
    Group(stringResource(R.string.settings_about)) {
        Row(
            place = 0,
            count = ABOUT_ROWS,
            icon = R.drawable.ic_school,
            tone = Tones.Ochre,
            title = stringResource(R.string.settings_tutorial),
            body = stringResource(R.string.settings_tutorial_body),
            onClick = { onGo(Place.Tutorial) },
        )
        Row(
            place = 1,
            count = ABOUT_ROWS,
            icon = R.drawable.ic_lock,
            tone = Tones.Sage,
            title = stringResource(R.string.settings_privacy),
            body = stringResource(R.string.privacy_title),
            onClick = { privacy = true },
        )
        Row(
            place = ABOUT_ROWS - 1,
            count = ABOUT_ROWS,
            icon = R.drawable.ic_article,
            tone = Tones.Violet,
            title = stringResource(R.string.settings_licenses),
            onClick = { onGo(Place.Licenses) },
        )
        Text(
            text = "${stringResource(R.string.settings_author)}\n${stringResource(R.string.settings_contact)}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
        )
        Socials()
        Text(
            text = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    if (privacy) PrivacySheet(onDismiss = { privacy = false })
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 16.dp, bottom = 6.dp),
        )
        content()
    }
}

@Composable
private fun Row(
    place: Int,
    count: Int,
    @DrawableRes icon: Int,
    tone: Tone,
    title: String,
    body: String? = null,
    onClick: () -> Unit = {},
) {
    SegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(place, count),
        colors = rowColors(),
        leadingContent = { RowIcon(icon, tone) },
        supportingContent = body?.let { { Text(it) } },
    ) { Text(title) }
}

@Composable
private fun ToggleRow(
    place: Int,
    count: Int,
    @DrawableRes icon: Int,
    tone: Tone,
    title: String,
    body: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    SegmentedListItem(
        checked = checked,
        onCheckedChange = {
            haptics.performHapticFeedback(if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
            onChange(it)
        },
        // The switch says it is on: a row that also rounds its corners breaks the group.
        shapes = ListItemDefaults.segmentedShapes(place, count).let { it.copy(selectedShape = it.shape) },
        colors = rowColors(),
        leadingContent = { RowIcon(icon, tone) },
        trailingContent = { Switch(checked, onCheckedChange = null, thumbContent = { Tick(checked) }) },
        supportingContent = { Text(body) },
    ) { Text(title) }
}

/** On is a tick that grows in the thumb, not only a colour. */
@Composable
private fun Tick(checked: Boolean) {
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible = checked,
        enter = scaleIn(motion.fastSpatialSpec()) + fadeIn(motion.fastEffectsSpec()),
        exit = scaleOut(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
    ) {
        Icon(painterResource(R.drawable.ic_check), null, Modifier.size(SwitchDefaults.IconSize))
    }
}

/** The icon of a row as Android 17 settings draw it: in a round place of its own colour. */
@Composable
private fun RowIcon(@DrawableRes icon: Int, tone: Tone) {
    val dark = LocalDark.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(40.dp)
            .background(if (dark) tone.container else tone.dayContainer, CircleShape),
    ) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            tint = if (dark) tone.color else tone.dayColor,
            modifier = Modifier.size(22.dp),
        )
    }
}

/** Only marks: the pages open over the app, the address in the mail app the phone uses. */
@Composable
private fun Socials() {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    androidx.compose.foundation.layout.Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
    ) {
        SOCIALS.forEach { (icon, label, size, address) ->
            ActionIcon(icon, label, size = size, onClick = { context.openPage(address.toUri(), scheme) })
        }
    }
}

/** Each file leaves another margin around its mark: [size] is what makes them all look as large, 20 dp to the eye. */
private data class Social(
    @param:DrawableRes val icon: Int,
    @param:StringRes val label: Int,
    val size: Dp,
    val address: String,
)

private val SOCIALS = listOf(
    Social(R.drawable.ic_instagram, R.string.social_instagram, 20.dp, "https://www.instagram.com/khovakrishnapilato/"),
    Social(R.drawable.ic_linkedin, R.string.social_linkedin, 20.dp, "https://www.linkedin.com/in/khovakrishnapilato/"),
    Social(R.drawable.ic_github, R.string.social_github, 20.dp, "https://github.com/krishnapilato"),
    Social(R.drawable.ic_mail, R.string.social_email, 24.dp, "mailto:krishnak.pilato@gmail.com"),
    Social(R.drawable.logo, R.string.social_site, 22.dp, SITE),
)

private const val LOOK_ROWS = 4
private const val ABOUT_ROWS = 3
