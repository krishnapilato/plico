package com.khovakrishnapilato.pixelpaper.ui.components

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.first

/**
 * Who sends the keyboard away has finished typing. Android closes it and leaves the cursor in the field: here the
 * [focused] field is left too. With a keyboard on the desk none is ever shown, and nothing happens.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LeaveWithKeyboard(focused: Boolean) {
    val focus = LocalFocusManager.current
    val visible by rememberUpdatedState(WindowInsets.isImeVisible)
    val keyboard = WindowInsets.imeAnimationTarget
    val density = LocalDensity.current
    LaunchedEffect(focused, focus, keyboard, density) {
        if (!focused) return@LaunchedEffect
        // Where it is going counts too: it is known as soon as it starts to rise.
        snapshotFlow { visible || keyboard.getBottom(density) > 0 }.dropWhile { !it }.first { !it }
        focus.clearFocus()
    }
}
