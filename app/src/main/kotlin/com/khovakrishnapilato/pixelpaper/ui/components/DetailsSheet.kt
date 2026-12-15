package com.khovakrishnapilato.pixelpaper.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.khovakrishnapilato.pixelpaper.R
import com.khovakrishnapilato.pixelpaper.data.db.ItemEntity
import com.khovakrishnapilato.pixelpaper.data.db.ItemKind
import com.khovakrishnapilato.pixelpaper.ui.formatBytes
import com.khovakrishnapilato.pixelpaper.ui.formatDateTime

@Composable
fun DetailsSheet(item: ItemEntity, onRename: (String) -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    var renaming by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = modifier) {
        Column(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 24.dp)) {
            Text(
                stringResource(R.string.action_details),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            // The name is changed right here: a tap on it, and the keyboard.
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                Text(
                    stringResource(R.string.sort_name),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                InlineName(
                    value = item.title,
                    placeholder = stringResource(R.string.untitled),
                    editing = renaming,
                    onEditingChange = { renaming = it },
                    onCommit = onRename,
                    style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.weight(2f),
                )
            }
            if (item.folder.isNotEmpty()) Line(R.string.details_folder, item.folder)
            Line(R.string.details_date, formatDateTime(item.createdAt))
            Line(R.string.details_size, formatBytes(item.sizeBytes))
            if (item.kind != ItemKind.PHOTO) {
                Line(R.string.details_pages, item.pageCount.toString())
            } else if (item.width > 0) {
                Line(
                    R.string.details_resolution,
                    stringResource(R.string.details_resolution_value, item.width, item.height),
                )
            }
        }
    }
}

@Composable
private fun Line(label: Int, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Text(
            stringResource(label),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(value, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(2f))
    }
}
