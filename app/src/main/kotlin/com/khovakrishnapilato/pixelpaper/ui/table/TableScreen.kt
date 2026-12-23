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
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.size.Size
import com.khovakrishnapilato.pixelpaper.R
import com.khovakrishnapilato.pixelpaper.data.Limits
import com.khovakrishnapilato.pixelpaper.data.TableFilter
import com.khovakrishnapilato.pixelpaper.data.TableSort
import com.khovakrishnapilato.pixelpaper.data.db.ItemKind
import com.khovakrishnapilato.pixelpaper.data.db.TableItem
import com.khovakrishnapilato.pixelpaper.media.Thumbnail
import com.khovakrishnapilato.pixelpaper.ui.Place
import com.khovakrishnapilato.pixelpaper.ui.components.ActionIcon
import com.khovakrishnapilato.pixelpaper.ui.components.COMPACT_TILE
import com.khovakrishnapilato.pixelpaper.ui.components.ConfirmDialog
import com.khovakrishnapilato.pixelpaper.ui.components.EmptyState
import com.khovakrishnapilato.pixelpaper.ui.components.ItemGrid
import com.khovakrishnapilato.pixelpaper.ui.components.LeaveWithKeyboard
import com.khovakrishnapilato.pixelpaper.ui.components.RollingNumber
import com.khovakrishnapilato.pixelpaper.ui.components.TILE
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop

/** The main screen, and the only one: photographs and documents together. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TableScreen(model: TableViewModel, onGo: (Place) -> Unit, modifier: Modifier = Modifier) {
    val items = model.items.collectAsLazyPagingItems()
    // Whether it is there, not how high it is: that would compose the whole table at every frame of its slide.
    val typing = WindowInsets.isImeVisible
    val selecting by remember { derivedStateOf { model.selection.isActive } }

    val atHand = !selecting && !typing
    var adding by remember { mutableStateOf(false) }
    val importPhotos = rememberPhotoPicker(model)
    // Put away with the camera, it does not come back open.
    LaunchedEffect(atHand) { if (!atHand) adding = false }

    NavigationBackHandler(
        rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = selecting || adding,
    ) {
        if (adding) adding = false else model.selection.clear()
    }
    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = { TableTop(model, onSettings = { onGo(Place.Settings) }) },
        floatingActionButton = {
            CameraMenu(
                visible = atHand,
                open = adding,
                onOpenChange = { adding = it },
                onCamera = { onGo(Place.Camera) },
                onPhotos = importPhotos,
                onPdfs = model::import,
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize()) {
            TableContent(model, items, padding, onGo, importPhotos)
            // A touch anywhere else only puts the camera menu away.
            if (adding) {
                Box(
                    Modifier.fillMaxSize().pointerInput(Unit) {
                        detectTapGestures(onPress = { adding = false })
                    },
                )
            }
            SelectionBar(model, selecting, onGo, Modifier.align(Alignment.BottomCenter).padding(padding))
        }
    }
}

/**
 * What stays still while the table scrolls under it: the search, then what is shown and in which order. Typing filters
 * the table in place.
 */
@Composable
private fun TableTop(model: TableViewModel, onSettings: () -> Unit) {
    val count by model.count.collectAsStateWithLifecycle()
    Column(
        Modifier
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(start = 16.dp, top = 8.dp, end = 16.dp),
    ) {
        SearchPill(model.search, onSettings)
        // An empty table has nothing to choose from.
        if (count != 0) TableHeader(model)
    }
}

/** The search bar of a Google app: a pill with what it does at the start and the account place at the end. */
@Composable
internal fun SearchPill(state: TextFieldState, onSettings: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current
    val style = MaterialTheme.typography.bodyLarge
    val typing = remember { MutableInteractionSource() }
    // While typing the settings step aside.
    val searching by typing.collectIsFocusedAsState()
    LeaveWithKeyboard(searching)
    Surface(
        shape = CircleShape,
        color = scheme.surfaceContainerHigh,
        modifier = modifier.fillMaxWidth().height(56.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 6.dp, end = 6.dp)) {
            Icon(
                painterResource(R.drawable.ic_search),
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 12.dp).size(24.dp),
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
                ActionIcon(R.drawable.ic_settings, R.string.settings_title, onSettings, Modifier.size(40.dp))
            }
        }
    }
}

@Composable
@ReadOnlyComposable
private fun besideIn() = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) +
    expandHorizontally(MaterialTheme.motionScheme.fastSpatialSpec())

@Composable
@ReadOnlyComposable
private fun besideOut() = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
    shrinkHorizontally(MaterialTheme.motionScheme.fastSpatialSpec())

@Composable
private fun TableContent(
    model: TableViewModel,
    items: LazyPagingItems<TableItem>,
    padding: PaddingValues,
    onGo: (Place) -> Unit,
    onImportPhotos: () -> Unit,
) {
    val count by model.count.collectAsStateWithLifecycle()
    val compact by model.compact.collectAsStateWithLifecycle()
    val query by model.query.collectAsStateWithLifecycle()
    val direction = LocalLayoutDirection.current
    // The first frame waits for this: the count, the first rows, and the pictures of a screen of them in memory.
    val loaded = count == 0 || (count != null && items.loadState.refresh is LoadState.NotLoading)
    val context = LocalPlatformContext.current
    val window = LocalWindowInfo.current.containerSize
    val side = with(LocalDensity.current) { (if (compact) COMPACT_TILE else TILE).toPx() }
    LaunchedEffect(loaded) {
        if (!loaded) return@LaunchedEffect
        val screen = (window.width / side + 1).toInt() * (window.height / side + 1).toInt()
        val loader = SingletonImageLoader.get(context)
        // A thumbnail is small: whole, it serves every tile size the memory cache is later asked for.
        coroutineScope {
            items.itemSnapshotList.take(screen).mapNotNull { item -> item?.cover?.let { Thumbnail(it, item.recipe) } }
                .map { async { loader.execute(ImageRequest.Builder(context).data(it).size(Size.ORIGINAL).build()) } }
                .awaitAll()
        }
        model.ready()
    }
    val grid = rememberLazyGridState()
    // Another order, another filter or another search is another table: it is read from its top.
    LaunchedEffect(model, grid) {
        combine(model.query, model.filter, ::Pair).drop(1).collect { grid.scrollToItem(0) }
    }

    if (count == 0) {
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
            EmptyState(
                icon = R.drawable.ic_image,
                title = stringResource(R.string.table_empty_title),
                body = stringResource(R.string.table_empty_body),
                content = { Button(onClick = onImportPhotos) { Text(stringResource(R.string.table_import)) } },
            )
        }
        return
    }
    ItemGrid(
        items = items,
        selection = model.selection,
        compact = compact,
        state = grid,
        onOpen = { item ->
            onGo(
                when (item.kind) {
                    ItemKind.PHOTO -> Place.Photo(item.id, query.text, query.sort)
                    ItemKind.ALBUM, ItemKind.PDF -> Place.Document(item.id)
                },
            )
        },
        // It starts under what stays still, so that dragging a selection to its edge still scrolls it.
        modifier = Modifier.padding(top = padding.calculateTopPadding()),
        contentPadding = PaddingValues(
            start = padding.calculateStartPadding(direction) + 12.dp,
            end = padding.calculateEndPadding(direction) + 12.dp,
            bottom = padding.calculateBottomPadding() + 112.dp,
        ),
        header = if (count != null && items.itemCount == 0 && items.loadState.refresh is LoadState.NotLoading) {
            {
                EmptyState(
                    icon = R.drawable.ic_search,
                    title = stringResource(R.string.table_nothing_title),
                    body = stringResource(R.string.table_nothing_body),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else {
            null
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

/** One row: what the table shows as round labelled switches, then the order. */
@Composable
private fun TableHeader(model: TableViewModel) {
    val query by model.query.collectAsStateWithLifecycle()
    val filter by model.filter.collectAsStateWithLifecycle()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 10.dp),
    ) {
        FilterGroup(filter, model::setFilter, Modifier.weight(1f))
        SortMenu(query.sort, model::setSort)
    }
}

@Composable
internal fun FilterGroup(filter: TableFilter, onFilter: (TableFilter) -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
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
                onCheckedChange = {
                    if (!checked) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onFilter(option)
                },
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
    var shown by remember { mutableIntStateOf(0) }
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
                    Icon(painterResource(R.drawable.ic_document), stringResource(R.string.table_create_document))
                }
            },
        ) {
            ActionIcon(R.drawable.ic_close, R.string.action_clear_selection, { model.selection.clear() })
            RollingNumber(
                value = shown,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 8.dp).align(Alignment.CenterVertically),
            )
            if (copied != null) ActionIcon(R.drawable.ic_paste, R.string.editor_paste, model::paste)
            ActionIcon(R.drawable.ic_share, R.string.action_share, model::share)
            ActionIcon(R.drawable.ic_delete, R.string.action_trash, { confirming = true })
        }
    }
}
