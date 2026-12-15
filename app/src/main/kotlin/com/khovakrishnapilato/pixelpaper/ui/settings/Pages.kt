package com.khovakrishnapilato.pixelpaper.ui.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.toArgb

/**
 * Opens a page over the app, in its colours. It is the browser that draws it and goes online, in its own process: a web
 * view would be ours, and would need the one permission Plico never asks for.
 */
internal fun Context.openPage(address: Uri, scheme: ColorScheme) {
    val colors = CustomTabColorSchemeParams.Builder()
        .setToolbarColor(scheme.surface.toArgb())
        .setNavigationBarColor(scheme.surface.toArgb())
        .build()
    val page = CustomTabsIntent.Builder()
        .setColorScheme(CustomTabsIntent.COLOR_SCHEME_DARK)
        .setColorSchemeParams(CustomTabsIntent.COLOR_SCHEME_DARK, colors)
        .setShowTitle(true)
        .build()
    try {
        if (address.scheme ==
            MAIL
        ) {
            startActivity(Intent(Intent.ACTION_VIEW, address))
        } else {
            page.launchUrl(this, address)
        }
    } catch (_: ActivityNotFoundException) {
        // Nothing on the phone opens it; there is nothing else to do.
    }
}

private const val MAIL = "mailto"
