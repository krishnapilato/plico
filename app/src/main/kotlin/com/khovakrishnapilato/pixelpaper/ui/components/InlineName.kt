package com.khovakrishnapilato.pixelpaper.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.selectAll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.khovakrishnapilato.pixelpaper.R
import com.khovakrishnapilato.pixelpaper.data.Limits

/**
 * A name that is changed where it is written: a tap turns it into a field in the same place and the same type, Done
 * or a tap elsewhere keeps it. No dialog opens.
 */
@Composable
fun InlineName(
    value: String,
    placeholder: String,
    editing: Boolean,
    onEditingChange: (Boolean) -> Unit,
    onCommit: (String) -> Unit,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
) {
    val color = style.color.takeOrElse { LocalContentColor.current }
    if (!editing) {
        Text(
            text = value.ifEmpty { placeholder },
            style = style,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier.clickable(onClickLabel = stringResource(R.string.action_rename)) {
                onEditingChange(true)
            },
        )
        return
    }
    val field = rememberTextFieldState(value)
    val focus = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    // Done hides the field, and hiding it takes the focus away: the name is kept once.
    var kept by remember { mutableStateOf(false) }
    val line = MaterialTheme.colorScheme.primary
    val hint = MaterialTheme.colorScheme.onSurfaceVariant
    val commit = commit@{
        if (kept) return@commit
        kept = true
        val text = field.text.toString().trim().take(Limits.TITLE_LENGTH)
        onEditingChange(false)
        if (text != value) onCommit(text)
    }
    LeaveWithKeyboard(focused)
    LaunchedEffect(Unit) {
        field.edit { selectAll() }
        focus.requestFocus()
    }
    BasicTextField(
        state = field,
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = style.copy(color = color),
        cursorBrush = SolidColor(line),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = ImeAction.Done,
        ),
        onKeyboardAction = { commit() },
        decorator = { inner ->
            Box {
                if (field.text.isEmpty()) Text(placeholder, style = style, color = hint, maxLines = 1)
                inner()
            }
        },
        modifier = modifier
            .focusRequester(focus)
            .onFocusChanged {
                // Leaving the field keeps what was written, like Done.
                if (focused && !it.isFocused) commit()
                focused = it.isFocused
            }
            .drawBehind {
                val width = 2.dp.toPx()
                val y = size.height + 2.dp.toPx()
                drawLine(line, Offset(0f, y), Offset(size.width, y), width)
            },
    )
}
