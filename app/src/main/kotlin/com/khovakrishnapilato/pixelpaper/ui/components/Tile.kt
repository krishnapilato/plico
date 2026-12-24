package com.khovakrishnapilato.pixelpaper.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.khovakrishnapilato.pixelpaper.R
import com.khovakrishnapilato.pixelpaper.data.db.ItemKind
import com.khovakrishnapilato.pixelpaper.data.db.TableItem
import com.khovakrishnapilato.pixelpaper.data.edit.Recipe
import com.khovakrishnapilato.pixelpaper.media.Thumbnail
import com.khovakrishnapilato.pixelpaper.state.Selection
import com.khovakrishnapilato.pixelpaper.ui.formatDate
import com.khovakrishnapilato.pixelpaper.ui.theme.Tones

/** One thing on the table. Reads only its own place in the selection, so picking another leaves it alone. */
@Composable
fun Tile(
    item: TableItem,
    selection: Selection,
    onOpen: (TableItem) -> Unit,
    modifier: Modifier = Modifier,
    note: String? = null,
) {
    val order by remember(item.id, selection) { derivedStateOf { selection.order(item.id) } }
    val selecting by remember(selection) { derivedStateOf { selection.isActive } }
    val opened = LocalOpenedItem.current
    val shared by remember(item.id, opened) { derivedStateOf { opened.id == item.id } }
    val touch = remember { MutableInteractionSource() }
    val pressed by touch.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (order > 0) {
            PICKED_SCALE
        } else if (pressed) {
            PRESSED_SCALE
        } else {
            1f
        },
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "tile",
    )
    val description = describe(item)
    val picked = if (order > 0) stringResource(R.string.picked_as, order) else null
    val selectLabel = stringResource(R.string.action_select)

    Box(
        modifier
            .aspectRatio(1f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            // A picked tile sinks into the table: its shadow shortens with it.
            .paperShadow(TileShape, lift = if (order > 0) 1.dp else 3.dp, strength = paperStrength())
            .clip(TileShape)
            .clickable(touch, ripple()) {
                if (selecting) {
                    selection.toggle(item.id)
                } else {
                    opened.id = item.id
                    onOpen(item)
                }
            }
            .semantics {
                contentDescription = description
                picked?.let { stateDescription = it }
                onLongClick(selectLabel) {
                    selection.toggle(item.id)
                    true
                }
            },
    ) {
        val content = if (shared) Modifier.sharedItem(item.id) else Modifier
        if (item.kind == ItemKind.PHOTO) {
            Cover(item.cover, item.recipe, content.fillMaxSize().paperLight(TILE_CORNER, paperStrength()))
        } else {
            Gathering(item, content)
        }
        if (note != null) Note(note, Modifier.align(Alignment.BottomStart))
        if (selecting) Badge(order, Modifier.align(Alignment.TopEnd))
    }
}

@Composable
@ReadOnlyComposable
private fun describe(item: TableItem): String = if (item.kind == ItemKind.PHOTO) {
    stringResource(R.string.photo_description, item.title.ifEmpty { formatDate(item.createdAt) })
} else {
    stringResource(
        R.string.document_description,
        item.title.ifEmpty { stringResource(R.string.untitled) },
        pluralStringResource(R.plurals.pages, item.pageCount, item.pageCount),
    )
}

@Composable
fun Cover(path: String?, recipe: Recipe, modifier: Modifier = Modifier) {
    val model = remember(path, recipe) { path?.let { Thumbnail(it, recipe) } }
    AsyncImage(
        model = model,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
    )
}

/** Sheets squared up and closed with a band, with the name written on it. */
@Composable
private fun Gathering(item: TableItem, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    // Each document keeps its colour for life: it comes from its number, not from where it lies.
    val tone = Tones.All[(item.id % Tones.All.size).toInt()]
    Box(
        modifier
            .fillMaxSize()
            .background(scheme.surfaceContainer),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(start = 10.dp, top = 10.dp, end = 10.dp)
                .drawBehind { drawSheets(scheme.surfaceBright, scheme.outlineVariant) },
        ) {
            Cover(
                path = item.cover,
                recipe = item.recipe,
                modifier = Modifier
                    .fillMaxSize()
                    .paperShadow(SheetShape, lift = 2.dp, strength = paperStrength())
                    .clip(SheetShape)
                    .paperLight(SHEET_CORNER, paperStrength()),
            )
        }
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                // The band throws a little shade on the sheets it holds, and catches the light along its top.
                .drawBehind { drawBand(tone.color) }
                .padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
            Text(
                text = item.title.ifEmpty { stringResource(R.string.untitled) },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = tone.onColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = pluralStringResource(R.plurals.pages, item.pageCount, item.pageCount),
                style = MaterialTheme.typography.labelSmall,
                color = tone.onColor,
                maxLines = 1,
            )
        }
    }
}

private fun DrawScope.drawSheets(near: Color, far: Color) {
    val corner = CornerRadius(SHEET_CORNER.toPx())
    val drop = Offset(0f, 2.dp.toPx())
    rotate(FAR_ANGLE) {
        drawRoundRect(Color.Black.copy(alpha = SHEET_SHADOW), topLeft = drop, cornerRadius = corner)
        drawRoundRect(far, cornerRadius = corner)
    }
    rotate(NEAR_ANGLE) {
        drawRoundRect(Color.Black.copy(alpha = SHEET_SHADOW), topLeft = drop, cornerRadius = corner)
        drawRoundRect(near, cornerRadius = corner)
        // The edge of a sheet catches the light.
        drawRect(Color.White.copy(alpha = EDGE_LIGHT), size = size.copy(height = 1.dp.toPx()))
    }
}

internal fun DrawScope.drawBand(color: Color) {
    val shade = 8.dp.toPx()
    drawRect(
        Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = BAND_SHADE)), -shade, 0f),
        topLeft = Offset(0f, -shade),
        size = size.copy(height = shade),
    )
    drawRect(Brush.verticalGradient(listOf(lerp(color, Color.White, BAND_LIGHT), color)))
    drawRect(Color.White.copy(alpha = EDGE_LIGHT * 2), size = size.copy(height = 1.dp.toPx()))
}

@Composable
private fun Note(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
            .padding(6.dp)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = NOTE_ALPHA), CircleShape)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

@Composable
private fun Badge(order: Int, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .padding(6.dp)
            .size(26.dp)
            .background(if (order > 0) scheme.primary else scheme.surface.copy(alpha = BADGE_ALPHA), CircleShape),
    ) {
        if (order > 0) {
            Text(
                text = order.toString(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = scheme.onPrimary,
            )
        }
    }
}

private val TILE_CORNER = 16.dp
private val TileShape = RoundedCornerShape(TILE_CORNER)
private val SHEET_CORNER = 8.dp
private val SheetShape = RoundedCornerShape(topStart = SHEET_CORNER, topEnd = SHEET_CORNER)
private const val SHEET_SHADOW = 0.28f
private const val EDGE_LIGHT = 0.08f
private const val BAND_SHADE = 0.35f
private const val BAND_LIGHT = 0.12f
private const val PICKED_SCALE = 0.88f
private const val PRESSED_SCALE = 0.96f
private const val FAR_ANGLE = -4f
private const val NEAR_ANGLE = 2.5f
private const val NOTE_ALPHA = 0.8f
private const val BADGE_ALPHA = 0.55f
