package com.heitemol.showoff

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.heitemol.showoff.network.TmdbService
import com.heitemol.showoff.shared.model.MediaItem
import com.heitemol.showoff.shared.model.MediaType
import com.heitemol.showoff.shared.model.SortOption
import com.heitemol.showoff.shared.model.WatchStatus
import kotlinx.coroutines.launch

private val DETAIL_PANEL_WIDTH = 480.dp

@Preview
@Composable
fun ShowOffApp(
    items: List<MediaItem> = listOf(),
    currentUserEmail: String? = null,
    onDelete: (Long) -> Unit = {},
    onAdd: (MediaItem) -> Unit = {},
    onEdit: (MediaItem) -> Unit = {},
    onImport: (List<String>, MediaType, WatchStatus) -> Unit = { _, _, _ -> },
    onLogout: () -> Unit = {},
    tmdbService: TmdbService? = null,
    // When set (e.g. by a showoff://add?imdb=tt... deep link from the Firefox
    // extension), the app fetches TMDB details for this id and opens the Add
    // dialog prefilled. `onPrefillConsumed` is invoked once we've taken the id
    // so the caller can drop it from its state.
    prefillImdbId: String? = null,
    onPrefillConsumed: () -> Unit = {},
) {
    ShowOffTheme {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val windowSize = WindowSize(width = maxWidth, height = maxHeight)
            val useDetailPanel = windowSize.isExpanded

            var currentSection by remember { mutableStateOf(AppSection.Shows) }
            val cinemaState = remember { CinemaState() }
            val scope = rememberCoroutineScope()
            // Loaded here, not in CinemaBody, so leaving the section mid-load doesn't cancel it.
            LaunchedEffect(tmdbService, cinemaState.visited, cinemaState.reloadKey) {
                if (cinemaState.visited) tmdbService?.let { cinemaState.load(it) }
            }

            // Library state — hoisted so it survives section switches
            var selectedTab by remember { mutableIntStateOf(0) }
            var selectedSort by remember { mutableStateOf(SortOption.RECENT) }
            var sortReversed by remember { mutableStateOf(false) }
            var searchQuery by remember { mutableStateOf("") }

            // Dialog state. `prefillItem` is a transient MediaItem (id == 0) used
            // when opening the Add dialog with fields pre-populated from TMDB —
            // produced by [prefillImdbId] from a deep link.
            var showAddDialog by remember { mutableStateOf(false) }
            var editingItem by remember { mutableStateOf<MediaItem?>(null) }
            var prefillItem by remember { mutableStateOf<MediaItem?>(null) }
            var importTitles by remember { mutableStateOf<List<String>?>(null) }

            // Search focus
            val searchFocusRequester = remember { FocusRequester() }
            var searchFocused by remember { mutableStateOf(false) }

            val showsCount = items.count { it.type in LibraryScope.Shows.types }
            val gamesCount = items.count { it.type == MediaType.GAME }

            val isLibrarySection = currentSection == AppSection.Shows ||
                currentSection == AppSection.Games

            // Which dialog flavour to present for the item being added/edited.
            fun kindFor(item: MediaItem?): MediaKind = when {
                item?.type == MediaType.GAME -> MediaKind.Game
                item == null && currentSection == AppSection.Games -> MediaKind.Game
                else -> MediaKind.Show
            }

            val pickFile = rememberFilePicker { content ->
                if (content != null) {
                    val titles = content.lines()
                        .map { it.trim() }
                        .filter { it.isNotEmpty() && !it.startsWith("#") }
                        .distinct()
                    if (titles.isNotEmpty()) {
                        importTitles = titles
                    }
                }
            }

            val openAdd: () -> Unit = {
                editingItem = null
                prefillItem = null
                showAddDialog = true
            }
            val openEdit: (MediaItem) -> Unit = { item ->
                editingItem = item
                prefillItem = null
                showAddDialog = false
            }
            val closeDialog: () -> Unit = {
                editingItem = null
                prefillItem = null
                showAddDialog = false
            }

            // Open the Add dialog prefilled from TMDB for an IMDb id. If TMDB is
            // offline we still open it with just the id so the user can finish manually.
            suspend fun openPrefilled(id: String, planned: Boolean = false) {
                val detail = runCatching { tmdbService?.getDetail(id) }.getOrNull()
                val type = when (detail?.type?.lowercase()) {
                    "movie" -> MediaType.MOVIE
                    "tvseries", "tv", "series" -> MediaType.TV_SERIES
                    else -> MediaType.MOVIE
                }
                prefillItem = MediaItem(
                    id = 0L,
                    title = detail?.title ?: "",
                    type = type,
                    year = detail?.year,
                    rating = 7f,
                    status = WatchStatus.allowedFor(type).let { allowed ->
                        if (planned && WatchStatus.PLAN_TO_WATCH in allowed) WatchStatus.PLAN_TO_WATCH else allowed.first()
                    },
                    genre = detail?.genres?.take(3)?.joinToString(", ").orEmpty(),
                    posterUrl = detail?.posterUrl.orEmpty(),
                    tmdbRating = detail?.rating?.toFloat()?.coerceIn(0f, 10f) ?: 0f,
                    plot = detail?.plot.orEmpty(),
                    tmdbId = id,
                    originalTitle = detail?.originalTitle
                        ?.takeIf { it.isNotBlank() && it != detail.title }
                        .orEmpty(),
                )
                editingItem = null
                showAddDialog = true
            }

            // A "showoff://add?imdb=tt..." deep link lands in the Shows library.
            LaunchedEffect(prefillImdbId) {
                val id = prefillImdbId ?: return@LaunchedEffect
                openPrefilled(id)
                currentSection = AppSection.Shows
                onPrefillConsumed()
            }

            val showEditAsPanel = useDetailPanel && editingItem != null
            val showAddAsPanel = useDetailPanel && showAddDialog
            val showSidePanel = useDetailPanel && (showEditAsPanel || showAddAsPanel) &&
                isLibrarySection

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onPreviewKeyEvent { event ->
                        val shouldFocusSearch = event.type == KeyEventType.KeyDown &&
                            isLibrarySection &&
                            !searchFocused &&
                            editingItem == null &&
                            !showAddDialog &&
                            importTitles == null &&
                            event.utf16CodePoint == '/'.code
                        if (shouldFocusSearch) {
                            searchFocusRequester.requestFocus()
                            true
                        } else {
                            false
                        }
                    },
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.weight(1f)) {
                        AdaptiveScaffold(
                            section = currentSection,
                            onSelectSection = {
                                currentSection = it
                                if (it == AppSection.Cinema) cinemaState.visited = true
                            },
                            windowSize = windowSize,
                            showAddAction = currentSection == AppSection.Shows ||
                                currentSection == AppSection.Games ||
                                currentSection == AppSection.UpNext,
                            addLabel = if (currentSection == AppSection.Games) "New Game" else "New Show",
                            onAddClick = openAdd,
                            topBar = {
                                when (currentSection) {
                                    AppSection.Shows -> LibraryTopBar(
                                        title = "Shows",
                                        count = showsCount,
                                        onImport = pickFile,
                                    )
                                    AppSection.Games -> LibraryTopBar(
                                        title = "Games",
                                        count = gamesCount,
                                        onImport = pickFile,
                                    )
                                    AppSection.UpNext -> UpNextTopBar()
                                    AppSection.Cinema -> CinemaTopBar(cinemaState, compact = windowSize.isCompact)
                                    AppSection.Stats -> StatsTopBar()
                                    AppSection.Profile -> ProfileTopBar()
                                }
                            },
                            content = { padding ->
                                SectionContent(
                                    section = currentSection,
                                    items = items,
                                    windowSize = windowSize,
                                    selectedTab = selectedTab,
                                    onSelectTab = { selectedTab = it },
                                    searchQuery = searchQuery,
                                    onSearchChange = { searchQuery = it },
                                    selectedSort = selectedSort,
                                    onSelectSort = { selectedSort = it },
                                    sortReversed = sortReversed,
                                    onToggleSortReversed = { sortReversed = !sortReversed },
                                    searchFocusRequester = searchFocusRequester,
                                    onSearchFocusChange = { searchFocused = it },
                                    editingItemId = editingItem?.id,
                                    onSelectItem = openEdit,
                                    onEditItem = openEdit,
                                    onDeleteItem = onDelete,
                                    currentUserEmail = currentUserEmail,
                                    onImport = pickFile,
                                    onLogout = onLogout,
                                    cinemaState = cinemaState,
                                    tmdbService = tmdbService,
                                    onAddMovie = { id -> scope.launch { openPrefilled(id, planned = true) } },
                                    padding = padding,
                                )
                            },
                        )
                    }

                    AnimatedVisibility(
                        visible = showSidePanel,
                        enter = fadeIn() + slideInHorizontally { it },
                    ) {
                        Box(
                            modifier = Modifier
                                .width(DETAIL_PANEL_WIDTH)
                                .fillMaxHeight()
                                .background(DarkSurface),
                        ) {
                            val sidePanelInitial = editingItem ?: prefillItem
                            key(editingItem?.id ?: -1L, prefillItem?.tmdbId ?: "", showAddDialog) {
                                AddMediaDialog(
                                    initial = sidePanelInitial,
                                    kind = kindFor(sidePanelInitial),
                                    canSearch = tmdbService != null,
                                    embedded = true,
                                    search = { query, type -> tmdbService?.search(query, type) },
                                    getDetail = { tmdbService?.getDetail(it) },
                                    onDismiss = closeDialog,
                                    onSubmit = { item ->
                                        if (editingItem != null) onEdit(item) else onAdd(item)
                                        closeDialog()
                                    },
                                )
                            }
                        }
                    }
                }
            }

            if (!useDetailPanel || !isLibrarySection) {
                if (showAddDialog) {
                    AddMediaDialog(
                        initial = prefillItem,
                        kind = kindFor(prefillItem),
                        canSearch = tmdbService != null,
                        search = { query, type -> tmdbService?.search(query, type) },
                        getDetail = { tmdbService?.getDetail(it) },
                        onDismiss = closeDialog,
                        onSubmit = { item ->
                            onAdd(item)
                            closeDialog()
                        },
                    )
                }

                editingItem?.let { current ->
                    AddMediaDialog(
                        initial = current,
                        kind = kindFor(current),
                        canSearch = tmdbService != null,
                        search = { query, type -> tmdbService?.search(query, type) },
                        getDetail = { tmdbService?.getDetail(it) },
                        onDismiss = { editingItem = null },
                        onSubmit = { updated ->
                            onEdit(updated)
                            editingItem = null
                        },
                    )
                }
            }

            importTitles?.let { titles ->
                ImportDialog(
                    titles = titles,
                    onDismiss = { importTitles = null },
                    onImport = { type, status ->
                        onImport(titles, type, status)
                        importTitles = null
                    },
                )
            }
        }
    }
}

@Composable
private fun SectionContent(
    section: AppSection,
    items: List<MediaItem>,
    windowSize: WindowSize,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    selectedSort: SortOption,
    onSelectSort: (SortOption) -> Unit,
    sortReversed: Boolean,
    onToggleSortReversed: () -> Unit,
    searchFocusRequester: FocusRequester,
    onSearchFocusChange: (Boolean) -> Unit,
    editingItemId: Long?,
    onSelectItem: (MediaItem) -> Unit,
    onEditItem: (MediaItem) -> Unit,
    onDeleteItem: (Long) -> Unit,
    currentUserEmail: String?,
    onImport: () -> Unit,
    onLogout: () -> Unit,
    cinemaState: CinemaState,
    tmdbService: TmdbService?,
    onAddMovie: (String) -> Unit,
    padding: PaddingValues,
) {
    when (section) {
        AppSection.Shows, AppSection.Games -> LibraryBody(
            items = items,
            scope = if (section == AppSection.Games) LibraryScope.Games else LibraryScope.Shows,
            selectedTab = selectedTab,
            onSelectTab = onSelectTab,
            searchQuery = searchQuery,
            onSearchChange = onSearchChange,
            selectedSort = selectedSort,
            onSelectSort = onSelectSort,
            sortReversed = sortReversed,
            onToggleSortReversed = onToggleSortReversed,
            windowSize = windowSize,
            editingItemId = editingItemId,
            searchFocusRequester = searchFocusRequester,
            onSearchFocusChange = onSearchFocusChange,
            onSelectItem = onSelectItem,
            onEditItem = onEditItem,
            onDeleteItem = onDeleteItem,
            padding = padding,
        )
        AppSection.UpNext -> UpNextBody(
            items = items,
            windowSize = windowSize,
            editingItemId = editingItemId,
            onSelectItem = onSelectItem,
            onEditItem = onEditItem,
            onDeleteItem = onDeleteItem,
            padding = padding,
        )
        AppSection.Cinema -> CinemaBody(
            state = cinemaState,
            tmdbService = tmdbService,
            windowSize = windowSize,
            libraryItems = items,
            onAddMovie = onAddMovie,
            onOpenItem = onEditItem,
            padding = padding,
        )
        AppSection.Stats -> StatsBody(
            items = items,
            windowSize = windowSize,
            padding = padding,
        )
        AppSection.Profile -> ProfileBody(
            userEmail = currentUserEmail,
            itemCount = items.size,
            onImport = onImport,
            onLogout = onLogout,
            padding = padding,
        )
    }
}
