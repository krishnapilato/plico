package com.khovakrishnapilato.pixelpaper.ui.table

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FabPosition
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import com.khovakrishnapilato.pixelpaper.R
import com.khovakrishnapilato.pixelpaper.data.Limits
import com.khovakrishnapilato.pixelpaper.data.TableFilter
import com.khovakrishnapilato.pixelpaper.data.TableSort
import com.khovakrishnapilato.pixelpaper.data.db.ItemKind
import com.khovakrishnapilato.pixelpaper.data.db.TableItem
import com.khovakrishnapilato.pixelpaper.data.files.FileFormat
import com.khovakrishnapilato.pixelpaper.ui.Place
import com.khovakrishnapilato.pixelpaper.ui.components.ActionIcon
import com.khovakrishnapilato.pixelpaper.ui.components.ConfirmDialog
import com.khovakrishnapilato.pixelpaper.ui.components.EmptyState
import com.khovakrishnapilato.pixelpaper.ui.components.ItemGrid
import kotlin.math.roundToInt

/** The main screen, and the only one: photographs and documents together. */
@Composable
fun TableScreen(model: TableViewModel, onGo: (Place) -> Unit, modifier: Modifier = Modifier) {
    val items = model.items.collectAsLazyPagingItems()
    // Scrolling down hides the search bar; scrolling up, even a little, brings it back.
    val scroll = TopAppBarDefaults.enterAlwaysScrollBehavior(rememberTopAppBarState())
    val reading = remember { ReadingDirection() }
    val typing = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val selecting by remember { derivedStateOf { model.selection.isActive } }

    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), isBackEnabled = selecting) {
        model.selection.clear()
    }
    Scaffold(
        modifier = modifier.nestedScroll(scroll.nestedScrollConnection).nestedScroll(reading),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = { SearchHeader(model.search, scroll, onSettings = { onGo(Place.Settings) }) },
        floatingActionButtonPosition = FabPosition.Center,
        floatingActionButton = {
            CameraButton(visible = !selecting && !typing && !reading.down, onClick = { onGo(Place.Camera) })
        },
    ) { padding ->
        Box(Modifier.fillMaxSize()) {
            TableContent(model, items, padding, onGo)
            SelectionBar(model, selecting, onGo, Modifier.align(Alignment.BottomCenter).padding(padding))
        }
    }
}

/** Which way the table was last scrolled, past a few pixels: down hides the camera. */
@Stable
private class ReadingDirection : NestedScrollConnection {
    var down by mutableStateOf(false)
        private set

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (available.y < -SETTLE) {
            down = true
        } else if (available.y > SETTLE) {
            down = false
        }
        return Offset.Zero
    }

    private companion object {
        const val SETTLE = 4f
    }
}

/**
 * The search bar of a Google app: a pill with the mark at the start and the account place at the end, that slides
 * away under the status bar while reading and comes back at the first scroll up. Typing filters the table in place.
 */
@Composable
private fun SearchHeader(state: TextFieldState, scroll: TopAppBarScrollBehavior, onSettings: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .background(scheme.surface)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .clipToBounds()
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                // Read while laying out, never while composing: hiding the bar redraws nothing else.
                scroll.state.heightOffsetLimit = -placeable.height.toFloat()
                val offset = scroll.state.heightOffset.roundToInt()
                layout(placeable.width, (placeable.height + offset).coerceAtLeast(0)) { placeable.place(0, offset) }
            },
    ) {
        SearchPill(state, onSettings, Modifier.padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 8.dp))
    }
}

@Composable
internal fun SearchPill(state: TextFieldState, onSettings: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current
    val style = MaterialTheme.typography.bodyLarge
    val typing = remember { MutableInteractionSource() }
    // While typing the settings step aside; the mark stays where it is.
    val searching by typing.collectIsFocusedAsState()
    Surface(
        shape = CircleShape,
        color = scheme.surfaceContainerHigh,
        modifier = modifier.fillMaxWidth().height(56.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 6.dp, end = 6.dp)) {
            // The mark alone, in the colour of the theme: no tile behind it.
            Icon(
                painterResource(R.drawable.logo),
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.padding(start = 8.dp, end = 6.dp).size(28.dp),
            )
            Spacer(Modifier.width(14.dp))
            BasicTextField(
                interactionSource = typing,
                state = state,
                lineLimits = TextFieldLineLimits.SingleLine,
                textStyle = style.copy(color = scheme.onSurface),
                cursorBrush = SolidColor(scheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                onKeyboardAction = { focus.clearFocus() },
                decorator = { field ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (state.text.isEmpty()) {
                            Text(stringResource(R.string.table_search), style = style, color = scheme.onSurfaceVariant)
                        }
                        field()
                    }
                },
                modifier = Modifier.weight(1f).testTag("search"),
            )
            AnimatedVisibility(
                visible = state.text.isNotEmpty(),
                enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) +
                    scaleIn(MaterialTheme.motionScheme.fastSpatialSpec()),
                exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
                    scaleOut(MaterialTheme.motionScheme.fastSpatialSpec()),
            ) {
                ActionIcon(R.drawable.ic_close, R.string.table_search_clear, { state.clearText() })
            }
            // Where a Google app keeps the account: here, the settings, a bare icon on the pill.
            AnimatedVisibility(visible = !searching, enter = besideIn(), exit = besideOut()) {
                IconButton(
                    onClick = onSettings,
                    shapes = IconButtonDefaults.shapes(),
                    colors = IconButtonDefaults.iconButtonColors(contentColor = scheme.onSurfaceVariant),
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_settings),
                        stringResource(R.string.settings_title),
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun besideIn() = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) +
    expandHorizontally(MaterialTheme.motionScheme.fastSpatialSpec())

@Composable
private fun besideOut() = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
    shrinkHorizontally(MaterialTheme.motionScheme.fastSpatialSpec())

/** The main action: still, in the middle, and saying what it does. */
@Composable
private fun CameraButton(visible: Boolean, onClick: () -> Unit) {
    val motion = MaterialTheme.motionScheme
    val scheme = MaterialTheme.colorScheme
    AnimatedVisibility(
        visible = visible,
        // Below the edge of the screen, and back.
        enter = slideInVertically(motion.defaultSpatialSpec()) { it * 2 } + fadeIn(motion.defaultEffectsSpec()),
        exit = slideOutVertically(motion.fastSpatialSpec()) { it * 2 } + fadeOut(motion.fastEffectsSpec()),
    ) {
        ExtendedFloatingActionButton(
            text = { Text(stringResource(R.string.table_camera)) },
            icon = { Icon(painterResource(R.drawable.ic_camera), contentDescription = null) },
            onClick = onClick,
            // Flat and bright: the one thing on the table in full colour, with no shadow or glow.
            containerColor = scheme.primary,
            contentColor = scheme.onPrimary,
            elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
            modifier = Modifier.testTag("camera"),
        )
    }
}

@Composable
private fun TableContent(
    model: TableViewModel,
    items: LazyPagingItems<TableItem>,
    padding: PaddingValues,
    onGo: (Place) -> Unit,
) {
    val count by model.count.collectAsStateWithLifecycle()
    val compact by model.compact.collectAsStateWithLifecycle()
    val query by model.query.collectAsStateWithLifecycle()
    val direction = LocalLayoutDirection.current
    val importPhotos = rememberPhotoPicker(model)
    // The splash waits for this: the count, and the first rows of the table.
    val loaded = count == 0 || (count != null && items.loadState.refresh is LoadState.NotLoading)
    LaunchedEffect(loaded) { if (loaded) model.ready() }

    if (count == 0) {
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
            EmptyState(
                icon = R.drawable.ic_image,
                title = stringResource(R.string.table_empty_title),
                body = stringResource(R.string.table_empty_body),
                content = { Button(onClick = importPhotos) { Text(stringResource(R.string.table_import)) } },
            )
        }
        return
    }
    ItemGrid(
        items = items,
        selection = model.selection,
        compact = compact,
        onOpen = { item ->
            onGo(
                when (item.kind) {
                    ItemKind.PHOTO -> Place.Photo(item.id, query.text, query.sort)
                    ItemKind.ALBUM, ItemKind.PDF -> Place.Document(item.id)
                },
            )
        },
        contentPadding = PaddingValues(
            start = padding.calculateStartPadding(direction) + 12.dp,
            top = padding.calculateTopPadding(),
            end = padding.calculateEndPadding(direction) + 12.dp,
            bottom = padding.calculateBottomPadding() + 112.dp,
        ),
        header = {
            Column {
                TableHeader(model, query.sort, importPhotos)
                if (count != null && items.itemCount == 0 && items.loadState.refresh is LoadState.NotLoading) {
                    EmptyState(
                        icon = R.drawable.ic_search,
                        title = stringResource(R.string.table_nothing_title),
                        body = stringResource(R.string.table_nothing_body),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
    )
}

@Composable
private fun rememberPhotoPicker(model: TableViewModel): () -> Unit {
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(Limits.MAX_IMPORT_ITEMS),
        model::import,
    )
    return { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
}

/** One row: what the table shows as round labelled switches, then the order and a way to bring more in. */
@Composable
private fun TableHeader(model: TableViewModel, sort: TableSort, onImportPhotos: () -> Unit) {
    val filter by model.filter.collectAsStateWithLifecycle()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(start = 4.dp, top = 4.dp, end = 4.dp, bottom = 10.dp),
    ) {
        FilterGroup(filter, model::setFilter, Modifier.weight(1f))
        SortMenu(sort, model::setSort)
        ImportMenu(onImportPhotos, model::import)
    }
}

@Composable
internal fun FilterGroup(filter: TableFilter, onFilter: (TableFilter) -> Unit, modifier: Modifier = Modifier) {
    val round = ToggleButtonShapes(CircleShape, CircleShape, CircleShape)
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        // On a narrow phone the last one slides under the order rather than squeezing the others.
        modifier = modifier.horizontalScroll(rememberScrollState()),
    ) {
        TableFilter.entries.forEach { option ->
            val checked = option == filter
            ToggleButton(
                checked = checked,
                onCheckedChange = { onFilter(option) },
                shapes = round,
                colors = ToggleButtonDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                contentPadding = PaddingValues(horizontal = 14.dp),
                modifier = Modifier.height(40.dp).semantics { role = Role.RadioButton },
            ) {
                // The icon marks only the one that is chosen, as a filter chip does.
                AnimatedVisibility(visible = checked, enter = besideIn(), exit = besideOut()) {
                    Icon(
                        painterResource(option.icon),
                        contentDescription = null,
                        modifier = Modifier.padding(end = 6.dp).size(18.dp),
                    )
                }
                Text(stringResource(option.label), maxLines = 1)
            }
        }
    }
}

private val TableFilter.label: Int
    get() = when (this) {
        TableFilter.ALL -> R.string.table_all
        TableFilter.PHOTOS -> R.string.table_photos
        TableFilter.DOCUMENTS -> R.string.table_documents
    }

private val TableFilter.icon: Int
    get() = when (this) {
        TableFilter.ALL -> R.drawable.ic_grid
        TableFilter.PHOTOS -> R.drawable.ic_image
        TableFilter.DOCUMENTS -> R.drawable.ic_document
    }

private val TableSort.label: Int
    get() = when (this) {
        TableSort.NEWEST -> R.string.sort_newest
        TableSort.OLDEST -> R.string.sort_oldest
        TableSort.NAME -> R.string.sort_name
        TableSort.LARGEST -> R.string.sort_largest
    }

/** The order behind its icon; the menu is the grouped one of Android 17 and says which is chosen. */
@Composable
private fun SortMenu(sort: TableSort, onSort: (TableSort) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        ActionIcon(R.drawable.ic_sort, R.string.table_sort, { open = true })
        DropdownMenuPopup(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, 1)) {
                MenuDefaults.DropdownMenuGroupLabel { Text(stringResource(R.string.table_sort_by)) }
                val options = TableSort.entries
                options.forEachIndexed { index, option ->
                    SelectableDropdownMenuItem(
                        selected = option == sort,
                        onClick = {
                            open = false
                            onSort(option)
                        },
                        text = { Text(stringResource(option.label)) },
                        shapes = MenuDefaults.itemShape(index, options.size),
                        selectedLeadingIcon = {
                            Icon(
                                painterResource(R.drawable.ic_check),
                                contentDescription = null,
                                modifier = Modifier.size(MenuDefaults.LeadingIconSize),
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ImportMenu(onImportPhotos: () -> Unit, onImport: (List<android.net.Uri>) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val pdfs = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments(), onImport)
    Box {
        FilledTonalIconButton(onClick = { open = true }, shapes = IconButtonDefaults.shapes()) {
            Icon(painterResource(R.drawable.ic_add), stringResource(R.string.table_import))
        }
        DropdownMenuPopup(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, 1)) {
                MenuDefaults.DropdownMenuGroupLabel { Text(stringResource(R.string.table_bring_in)) }
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.table_import_photos)) },
                    supportingText = { Text(stringResource(R.string.table_import_photos_body)) },
                    leadingIcon = {
                        Icon(
                            painterResource(R.drawable.ic_image),
                            contentDescription = null,
                            modifier = Modifier.size(MenuDefaults.LeadingIconSize),
                        )
                    },
                    shape = MenuDefaults.itemShape(0, 2).shape,
                    onClick = {
                        open = false
                        onImportPhotos()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.table_import_pdf)) },
                    supportingText = { Text(stringResource(R.string.table_import_pdf_body)) },
                    leadingIcon = {
                        Icon(
                            painterResource(R.drawable.ic_document),
                            contentDescription = null,
                            modifier = Modifier.size(MenuDefaults.LeadingIconSize),
                        )
                    },
                    shape = MenuDefaults.itemShape(1, 2).shape,
                    onClick = {
                        open = false
                        pdfs.launch(arrayOf(FileFormat.PDF.mimeType))
                    },
                )
            }
        }
    }
}

@Composable
private fun SelectionBar(
    model: TableViewModel,
    visible: Boolean,
    onGo: (Place) -> Unit,
    modifier: Modifier = Modifier,
) {
    val copied by model.copied.collectAsStateWithLifecycle()
    var confirming by remember { mutableStateOf(false) }
    if (confirming) {
        ConfirmDialog(
            title = stringResource(R.string.confirm_trash_title),
            text = stringResource(R.string.confirm_trash_body),
            confirm = stringResource(R.string.action_trash),
            onConfirm = model::trash,
            onDismiss = { confirming = false },
        )
    }
    // The number stays while the bar slides away.
    var shown by remember { mutableStateOf(0) }
    LaunchedEffect(model.selection.size) { if (model.selection.size > 0) shown = model.selection.size }
    AnimatedVisibility(
        visible = visible,
        enter =
            slideInVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) { it } +
                fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
        exit =
            slideOutVertically(MaterialTheme.motionScheme.fastSpatialSpec()) { it } +
                fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
        modifier = modifier.padding(bottom = 16.dp),
    ) {
        HorizontalFloatingToolbar(
            expanded = true,
            floatingActionButton = {
                FloatingToolbarDefaults.VibrantFloatingActionButton(
                    onClick = { model.createPdf { onGo(Place.Document(it)) } },
                    modifier = Modifier.testTag("create"),
                ) {
                    Icon(painterResource(R.drawable.ic_document), stringResource(R.string.table_create_pdf))
                }
            },
        ) {
            ActionIcon(R.drawable.ic_close, R.string.action_clear_selection, { model.selection.clear() })
            Text(
                text = shown.toString(),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 8.dp).align(Alignment.CenterVertically),
            )
            if (copied != null) ActionIcon(R.drawable.ic_paste, R.string.editor_paste, model::paste)
            ActionIcon(R.drawable.ic_share, R.string.action_share, model::share)
            ActionIcon(R.drawable.ic_delete, R.string.action_trash, { confirming = true })
        }
    }
}
