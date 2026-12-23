package com.khovakrishnapilato.pixelpaper

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import com.khovakrishnapilato.pixelpaper.data.TableFilter
import com.khovakrishnapilato.pixelpaper.data.db.ItemKind
import com.khovakrishnapilato.pixelpaper.data.db.TableItem
import com.khovakrishnapilato.pixelpaper.data.edit.Recipe
import com.khovakrishnapilato.pixelpaper.media.PdfWeight
import com.khovakrishnapilato.pixelpaper.media.Step
import com.khovakrishnapilato.pixelpaper.media.Thumbnail
import com.khovakrishnapilato.pixelpaper.state.Progress
import com.khovakrishnapilato.pixelpaper.state.Selection
import com.khovakrishnapilato.pixelpaper.ui.components.EmptyState
import com.khovakrishnapilato.pixelpaper.ui.components.Tile
import com.khovakrishnapilato.pixelpaper.ui.components.WorkMessage
import com.khovakrishnapilato.pixelpaper.ui.document.WeightChoice
import com.khovakrishnapilato.pixelpaper.ui.table.FilterGroup
import com.khovakrishnapilato.pixelpaper.ui.table.SearchPill
import com.khovakrishnapilato.pixelpaper.ui.theme.PixelPaperTheme

/*
 * The parts of the screens that carry the look of the app, drawn without data or pictures. `updateDebugScreenshotTest`
 * keeps new references; `validateDebugScreenshotTest` fails when a pixel moves more than the threshold allows.
 */

@Composable
private fun Stage(dark: Boolean = true, content: @Composable () -> Unit) = PixelPaperTheme(dark) {
    Box(Modifier.background(MaterialTheme.colorScheme.surface).padding(16.dp)) { content() }
}

private fun item(id: Long, kind: ItemKind, pages: Int = 1) = TableItem(
    id = id,
    kind = kind,
    title = "Deed of sale",
    cover = null,
    createdAt = 1_764_979_200_000L,
    deletedAt = null,
    pageCount = pages,
    sizeBytes = 2_400_000L,
    recipe = Recipe(),
)

@PreviewTest
@Preview(widthDp = 412)
@Composable
private fun SearchBar() = Stage { SearchPill(TextFieldState(), onSettings = {}) }

@PreviewTest
@Preview(widthDp = 412)
@Composable
private fun Filters() = Stage { FilterGroup(TableFilter.PHOTOS, onFilter = {}) }

@PreviewTest
@Preview
@Composable
private fun Tiles() = Stage {
    val selection = Selection()
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Tile(item(1, ItemKind.PHOTO), selection, onOpen = {}, modifier = Modifier.size(160.dp))
        Tile(item(2, ItemKind.ALBUM, pages = 4), selection, onOpen = {}, modifier = Modifier.size(160.dp))
    }
}

@PreviewTest
@Preview
@Composable
private fun TilesByDay() = Stage(dark = false) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Tile(item(1, ItemKind.PHOTO), Selection(), onOpen = {}, modifier = Modifier.size(160.dp))
        Tile(item(2, ItemKind.ALBUM, pages = 4), Selection(listOf(2L)), onOpen = {}, modifier = Modifier.size(160.dp))
    }
}

@PreviewTest
@Preview
@Composable
private fun PickedTiles() = Stage {
    val selection = Selection(listOf(2L))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Tile(item(1, ItemKind.PHOTO), selection, onOpen = {}, modifier = Modifier.size(160.dp))
        Tile(item(2, ItemKind.ALBUM, pages = 4), selection, onOpen = {}, modifier = Modifier.size(160.dp))
    }
}

@PreviewTest
@Preview
@Composable
private fun PdfWeights() = Stage { WeightChoice(PdfWeight(18_400_000L, 3_100_000L), lighter = true, onChange = {}) }

@PreviewTest
@Preview(widthDp = 412, heightDp = 480)
@Composable
private fun MakingPdf() = Stage {
    WorkMessage(Progress(R.string.work_creating, Step(3, 12, Thumbnail(""))), onCancel = {})
}

@PreviewTest
@Preview(widthDp = 412)
@Composable
private fun EmptyTable() = Stage {
    EmptyState(R.drawable.ic_camera, "Nothing on the table yet", body = "Take a photo of a page to begin.")
}
