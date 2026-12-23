package com.khovakrishnapilato.pixelpaper.ui.document

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.khovakrishnapilato.pixelpaper.R
import com.khovakrishnapilato.pixelpaper.data.Limits
import com.khovakrishnapilato.pixelpaper.data.db.ItemEntity
import com.khovakrishnapilato.pixelpaper.data.db.ItemKind
import com.khovakrishnapilato.pixelpaper.data.db.PageEntity
import com.khovakrishnapilato.pixelpaper.media.PdfPage
import com.khovakrishnapilato.pixelpaper.media.PdfWeight
import com.khovakrishnapilato.pixelpaper.ui.Place
import com.khovakrishnapilato.pixelpaper.ui.components.ActionIcon
import com.khovakrishnapilato.pixelpaper.ui.components.ConfirmDialog
import com.khovakrishnapilato.pixelpaper.ui.components.Cover
import com.khovakrishnapilato.pixelpaper.ui.components.DetailsSheet
import com.khovakrishnapilato.pixelpaper.ui.components.InlineName
import com.khovakrishnapilato.pixelpaper.ui.components.LocalOpenedItem
import com.khovakrishnapilato.pixelpaper.ui.components.OpenedItem
import com.khovakrishnapilato.pixelpaper.ui.components.paperLight
import com.khovakrishnapilato.pixelpaper.ui.components.paperShadow
import com.khovakrishnapilato.pixelpaper.ui.components.paperStrength
import com.khovakrishnapilato.pixelpaper.ui.formatBytes

@Composable
fun DocumentScreen(
    model: DocumentViewModel,
    onGo: (Place) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by model.state.collectAsStateWithLifecycle()
    val opened = LocalOpenedItem.current
    LaunchedEffect(state) { if (state == DocumentState.Gone) onBack() }
    SideEffect { opened.id = OpenedItem.NONE }
    (state as? DocumentState.Open)?.let { OpenDocument(model, it, onGo, onBack, modifier) }
}

@Composable
private fun OpenDocument(
    model: DocumentViewModel,
    state: DocumentState.Open,
    onGo: (Place) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    var renaming by remember { mutableStateOf(false) }
    val item = state.item
    Scaffold(
        modifier = modifier.nestedScroll(scroll.nestedScrollConnection),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { DocumentTitle(item, renaming, { renaming = it }, model::rename) },
                navigationIcon = { ActionIcon(R.drawable.ic_back, R.string.action_back, onBack) },
                actions = {
                    if (!renaming) ActionIcon(R.drawable.ic_edit, R.string.action_rename, { renaming = true })
                },
                scrollBehavior = scroll,
            )
        },
    ) { padding ->
        val inner = PaddingValues(
            start = 12.dp,
            top = padding.calculateTopPadding() + 4.dp,
            end = 12.dp,
            bottom = padding.calculateBottomPadding() + 112.dp,
        )
        Box(Modifier.fillMaxSize()) {
            if (item.kind == ItemKind.PDF) {
                PdfReader(item, inner)
            } else {
                Pages(
                    pages = state.pages,
                    padding = inner,
                    onOpen = { onGo(Place.Page(item.id, it)) },
                    onMoved = model::reorder,
                )
            }
            DocumentActions(model, item, onGo, Modifier.align(Alignment.BottomCenter))
        }
    }
}

/** The name is written over where it is read: a tap, and it is a field. */
@Composable
private fun DocumentTitle(
    item: ItemEntity,
    renaming: Boolean,
    onRenaming: (Boolean) -> Unit,
    onRename: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        InlineName(
            value = item.title,
            placeholder = stringResource(R.string.untitled),
            editing = renaming,
            onEditingChange = onRenaming,
            onCommit = onRename,
        )
        Text(
            text = pluralStringResource(R.plurals.pages, item.pageCount, item.pageCount),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DocumentActions(
    model: DocumentViewModel,
    item: ItemEntity,
    onGo: (Place) -> Unit,
    modifier: Modifier = Modifier,
) {
    var details by remember { mutableStateOf(false) }
    var opening by remember { mutableStateOf(false) }
    var trashing by remember { mutableStateOf(false) }
    val weight by model.weight.collectAsStateWithLifecycle()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.navigationBarsPadding().padding(16.dp),
    ) {
        weight?.takeIf { it.lighter < it.original * WORTH_LIGHTER }?.let {
            WeightChoice(it, model.lighter, { lighter -> model.lighter = lighter })
            Spacer(Modifier.height(8.dp))
        }
        Toolbar(model, item, { details = true }, { opening = true }, { trashing = true })
    }
    if (details) DetailsSheet(item, onRename = model::rename, onDismiss = { details = false })
    if (trashing) {
        ConfirmDialog(
            title = stringResource(R.string.confirm_trash_title),
            text = stringResource(R.string.confirm_trash_body),
            confirm = stringResource(R.string.action_trash),
            onConfirm = model::trash,
            onDismiss = { trashing = false },
        )
    }
    if (opening) {
        ConfirmDialog(
            title = stringResource(R.string.document_edit_pages),
            text = stringResource(R.string.document_edit_pages_body),
            confirm = stringResource(R.string.document_edit_pages_go),
            onConfirm = { model.openPages(item) { onGo(Place.Document(it)) } },
            onDismiss = { opening = false },
        )
    }
}

@Composable
private fun Toolbar(
    model: DocumentViewModel,
    item: ItemEntity,
    onDetails: () -> Unit,
    onOpenPages: () -> Unit,
    onTrash: () -> Unit,
) {
    HorizontalFloatingToolbar(expanded = true) {
        if (item.kind == ItemKind.PDF) ActionIcon(R.drawable.ic_edit, R.string.document_edit_pages, onOpenPages)
        ActionIcon(R.drawable.ic_share, R.string.action_share, { model.share(item) })
        ActionIcon(R.drawable.ic_save, R.string.action_save, { model.save(item) })
        ActionIcon(R.drawable.ic_print, R.string.action_print, { model.print(item) })
        ActionIcon(R.drawable.ic_info, R.string.action_details, onDetails)
        ActionIcon(R.drawable.ic_delete, R.string.action_trash, onTrash)
    }
}

/** How heavy the PDF comes out, chosen before it is made: two round switches over the toolbar. */
@Composable
internal fun WeightChoice(weight: PdfWeight, lighter: Boolean, onChange: (Boolean) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(shape = CircleShape, color = scheme.surfaceContainerHigh, shadowElevation = 2.dp) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(4.dp)) {
            listOf(false to weight.original, true to weight.lighter).forEach { (light, bytes) ->
                val label = stringResource(if (light) R.string.document_lighter else R.string.document_original)
                ToggleButton(
                    checked = lighter == light,
                    onCheckedChange = { onChange(light) },
                    shapes = ToggleButtonShapes(CircleShape, CircleShape, CircleShape),
                    colors = ToggleButtonDefaults.colors(
                        containerColor = Color.Transparent,
                        contentColor = scheme.onSurfaceVariant,
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    modifier = Modifier.height(36.dp).semantics { role = Role.RadioButton },
                ) {
                    Text(
                        text = stringResource(R.string.document_weight, label, formatBytes(bytes)),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

/** Sealed PDFs: only the pages near the screen are drawn. */
@Composable
private fun PdfReader(item: ItemEntity, padding: PaddingValues) {
    val path = item.path ?: return
    LazyColumn(contentPadding = padding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(count = item.pageCount, key = { it }) { index ->
            val page = remember(path, index) { PdfPage(path, index, Limits.VIEWER_PIXELS) }
            var ratio by remember { mutableFloatStateOf(A4) }
            AsyncImage(
                model = page,
                contentDescription = stringResource(R.string.document_page, index + 1),
                contentScale = ContentScale.Fit,
                onSuccess = { ratio = it.result.image.width.toFloat() / it.result.image.height },
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(ratio)
                    .paperShadow(PdfShape, lift = 4.dp, strength = paperStrength())
                    .clip(PdfShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .paperLight(PDF_CORNER, strength = 0.6f * paperStrength()),
            )
        }
    }
}

@Composable
private fun Pages(
    pages: List<PageEntity>,
    padding: PaddingValues,
    onOpen: (Long) -> Unit,
    onMoved: (List<Long>) -> Unit,
) {
    val grid = rememberLazyGridState()
    val reorder = rememberReorderState(grid)
    LaunchedEffect(pages) { reorder.sync(pages.map { it.id }) }
    val byId = remember(pages) { pages.associateBy { it.id } }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(150.dp),
        state = grid,
        contentPadding = padding,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize().reorderable(reorder, onMoved),
    ) {
        item(key = "hint", span = { GridItemSpan(maxLineSpan) }) {
            Text(
                text = stringResource(R.string.document_reorder_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        itemsIndexed(reorder.order, key = { _, id -> id }) { index, id ->
            val page = byId[id] ?: return@itemsIndexed
            val moving = reorder.dragged == id
            PageCard(
                page = page,
                number = index + 1,
                modifier = (if (moving) Modifier.zIndex(1f) else Modifier.animateItem())
                    .graphicsLayer {
                        val offset = reorder.offsetOf(id)
                        translationX = offset.x
                        translationY = offset.y
                        val scale = if (moving) LIFTED else 1f
                        scaleX = scale
                        scaleY = scale
                    }
                    // Lifted while it is carried: the shadow grows under it.
                    .paperShadow(PageShape, lift = if (moving) 12.dp else 3.dp, strength = paperStrength())
                    .clip(PageShape)
                    .clickable { onOpen(id) },
            )
        }
    }
}

@Composable
private fun PageCard(page: PageEntity, number: Int, modifier: Modifier = Modifier) {
    val label = stringResource(R.string.document_page, number)
    Box(modifier.aspectRatio(A4)) {
        Cover(page.path, page.recipe, Modifier.fillMaxSize().paperLight(PAGE_CORNER, paperStrength()))
        Text(
            text = number.toString(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp)
                .background(MaterialTheme.colorScheme.primary, CircleShape)
                .padding(horizontal = 10.dp, vertical = 4.dp)
                // A bare figure says nothing to who can not see the page it lies on.
                .clearAndSetSemantics { contentDescription = label },
        )
    }
}

private const val A4 = 0.7071f

/** The lighter PDF is offered only when it saves at least a fifth. */
private const val WORTH_LIGHTER = 0.8f
private val PAGE_CORNER = 16.dp
private val PageShape = RoundedCornerShape(PAGE_CORNER)
private val PDF_CORNER = 12.dp
private val PdfShape = RoundedCornerShape(PDF_CORNER)
private const val LIFTED = 1.06f
