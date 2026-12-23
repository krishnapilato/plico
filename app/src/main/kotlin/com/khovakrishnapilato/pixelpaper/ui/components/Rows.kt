package com.khovakrishnapilato.pixelpaper.ui.components

import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import com.khovakrishnapilato.pixelpaper.ui.theme.LocalDark

/** Rows that stand out from the page; a switch that is on does not tint its whole row. */
@Composable
fun rowColors(): ListItemColors {
    val scheme = MaterialTheme.colorScheme
    // Raised by night, white on grey by day.
    val container = if (LocalDark.current) scheme.surfaceContainer else scheme.surfaceContainerLowest
    return ListItemDefaults.segmentedColors(
        containerColor = container,
        selectedContainerColor = container,
        selectedContentColor = scheme.onSurface,
        selectedLeadingContentColor = scheme.onSurfaceVariant,
        selectedSupportingContentColor = scheme.onSurfaceVariant,
    )
}
