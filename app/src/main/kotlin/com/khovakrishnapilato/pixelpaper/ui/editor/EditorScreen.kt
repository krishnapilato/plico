package com.khovakrishnapilato.pixelpaper.ui.editor

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.khovakrishnapilato.pixelpaper.R
import com.khovakrishnapilato.pixelpaper.data.edit.Mark
import com.khovakrishnapilato.pixelpaper.data.edit.MarkCodec
import com.khovakrishnapilato.pixelpaper.data.edit.MarkPoint
import com.khovakrishnapilato.pixelpaper.data.edit.MarkTool
import com.khovakrishnapilato.pixelpaper.ui.components.ActionIcon
import com.khovakrishnapilato.pixelpaper.ui.components.ConfirmDialog
import com.khovakrishnapilato.pixelpaper.ui.components.InlineName
import com.khovakrishnapilato.pixelpaper.ui.components.deskColor
import kotlin.math.roundToInt

@Composable
fun EditorScreen(model: EditorViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    var leaving by remember { mutableStateOf(false) }
    val close = { if (model.isChanged) leaving = true else onBack() }
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), isBackEnabled = model.isChanged) {
        leaving = true
    }
    LaunchedEffect(model.isUnreadable) { if (model.isUnreadable) onBack() }
    Column(
        modifier
            .fillMaxSize()
            .background(deskColor())
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        EditorTop(model, close, onBack)
        val negative = model.negative
        if (negative == null) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { LoadingIndicator() }
        } else {
            Picture(model, negative, Modifier.weight(1f))
            EditorPanel(model)
        }
    }
    if (leaving) {
        ConfirmDialog(
            title = stringResource(R.string.editor_discard_title),
            text = stringResource(R.string.editor_discard_body),
            confirm = stringResource(R.string.editor_discard),
            onConfirm = {
                model.forget()
                onBack()
            },
            onDismiss = { leaving = false },
        )
    }
}

@Composable
private fun Picture(model: EditorViewModel, negative: Negative, modifier: Modifier = Modifier) {
    var pending by remember { mutableStateOf<Pair<Offset, Placement>?>(null) }
    Box(modifier) {
        EditorCanvas(model, negative, onText = { at, place ->
            pending = at to place
        }, modifier = Modifier.fillMaxSize())
        // The words are written where the finger touched, not in a dialog.
        pending?.let { (at, place) ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = TEXT_VEIL),
                modifier = Modifier
                    .offset { IntOffset(at.x.roundToInt(), at.y.roundToInt()) }
                    .widthIn(min = 120.dp, max = 280.dp),
            ) {
                InlineName(
                    value = "",
                    placeholder = stringResource(R.string.editor_text_title),
                    editing = true,
                    onEditingChange = { if (!it) pending = null },
                    onCommit = { text -> if (text.isNotBlank()) model.addText(text, at, place, negative) },
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                )
            }
        }
    }
}

private fun EditorViewModel.addText(text: String, at: Offset, place: Placement, negative: Negative) {
    val width = negative.photo.width
    val height = negative.photo.height
    val letter = place.frame.width * thickness * TEXT_SCALE
    val start = place.onPhoto(at, width, height)
    val along = place.onPhoto(at + Offset(letter, 0f), width, height)
    val points = listOf(MarkPoint(start.x, start.y), MarkPoint(along.x, along.y))
    setMarks { it + Mark(MarkTool.TEXT, color, thickness, points, text.trim().take(MarkCodec.MAX_TEXT)) }
}

@Composable
private fun EditorTop(model: EditorViewModel, onClose: () -> Unit, onSaved: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
    ) {
        ActionIcon(R.drawable.ic_close, R.string.action_cancel, onClose)
        Spacer(Modifier.weight(1f))
        ActionIcon(R.drawable.ic_undo, R.string.action_undo, model::undo, enabled = model.canUndo)
        ActionIcon(R.drawable.ic_redo, R.string.editor_redo, model::redo, enabled = model.canRedo)
        Compare(model)
        More(model, onSaved)
        Spacer(Modifier.weight(1f))
        FilledTonalButton(
            onClick = { model.save(everyPage = false, onSaved) },
            enabled = model.isChanged,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.padding(end = 8.dp),
        ) { Text(stringResource(R.string.editor_save)) }
    }
}

/** Held, it shows the photograph as shot. */
@Composable
private fun Compare(model: EditorViewModel) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.pointerInput(model) {
            awaitEachGesture {
                awaitFirstDown()
                model.comparing = true
                waitForUpOrCancellation()
                model.comparing = false
            }
        }.padding(12.dp),
    ) {
        Icon(painterResource(R.drawable.ic_compare), stringResource(R.string.editor_compare))
    }
}

@Composable
private fun More(model: EditorViewModel, onSaved: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        ActionIcon(R.drawable.ic_more, R.string.editor_more, { open = true })
        DropdownMenuPopup(expanded = open, onDismissRequest = { open = false }) {
            val count = if (model.inDocument) 3 else 2
            DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, 1)) {
                MenuItem(R.string.editor_original, R.drawable.ic_restore, MenuDefaults.itemShape(0, count).shape) {
                    open = false
                    model.reset()
                }
                MenuItem(R.string.editor_copy, R.drawable.ic_copy, MenuDefaults.itemShape(1, count).shape) {
                    open = false
                    model.copyAdjustments()
                }
                if (model.inDocument) {
                    MenuItem(R.string.editor_every_page, R.drawable.ic_document, MenuDefaults.itemShape(2, 3).shape) {
                        open = false
                        model.save(everyPage = true, onSaved)
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuItem(@StringRes label: Int, @DrawableRes icon: Int, shape: Shape, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(stringResource(label)) },
        leadingIcon = {
            Icon(
                painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(MenuDefaults.LeadingIconSize),
            )
        },
        shape = shape,
        onClick = onClick,
    )
}

private const val TEXT_SCALE = 9f

private const val TEXT_VEIL = 0.92f
