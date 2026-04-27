package com.heitemol.showoff

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.heitemol.showoff.network.TmdbService
import com.heitemol.showoff.shared.model.MediaItem
import com.heitemol.showoff.shared.model.MediaType
import com.heitemol.showoff.shared.model.SortOption
import com.heitemol.showoff.shared.model.WatchStatus

private val MAX_CONTENT_WIDTH = 1200.dp
private val DETAIL_PANEL_WIDTH = 480.dp

@OptIn(ExperimentalMaterial3Api::class)
@Preview
@Composable
fun ShowOffApp(
    items: List<MediaItem> = listOf(),
    onDelete: (Long) -> Unit = {},
    onAdd: (MediaItem) -> Unit = {},
    onEdit: (MediaItem) -> Unit = {},
    onImport: (List<String>, MediaType, WatchStatus) -> Unit = { _, _, _ -> },
    tmdbService: TmdbService? = null
) {
    ShowOffTheme {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val windowSize = WindowSize(width = maxWidth, height = maxHeight)
            val isWide = !windowSize.isCompact
            val useDetailPanel = windowSize.isExpanded

            var selectedTab by remember { mutableIntStateOf(0) }
            var selectedSort by remember { mutableStateOf(SortOption.RECENT) }
            var searchQuery by remember { mutableStateOf("") }
            var showAddDialog by remember { mutableStateOf(false) }
            var editingItem by remember { mutableStateOf<MediaItem?>(null) }
            var importTitles by remember { mutableStateOf<List<String>?>(null) }

            val searchFocusRequester = remember { FocusRequester() }
            var searchFocused by remember { mutableStateOf(false) }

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

            val tabs = listOf("All", "Movies", "TV Series", "Anime")
            val filteredItems = when (selectedTab) {
                1 -> items.filter { it.type == MediaType.MOVIE }
                2 -> items.filter { it.type == MediaType.TV_SERIES }
                3 -> items.filter { it.type == MediaType.ANIME }
                else -> items.filter { it.status != WatchStatus.PLAN_TO_WATCH }
            }
            val searchedItems = if (searchQuery.isBlank()) {
                filteredItems
            } else {
                val q = searchQuery.trim()
                filteredItems.filter {
                    it.title.contains(q, ignoreCase = true) ||
                        it.genre.contains(q, ignoreCase = true) ||
                        it.notes.contains(q, ignoreCase = true)
                }
            }
            val sortedItems = when (selectedSort) {
                SortOption.RECENT -> searchedItems
                SortOption.TITLE -> searchedItems.sortedBy { it.title.lowercase() }
                SortOption.RATING -> searchedItems.sortedByDescending { it.rating }
                SortOption.YEAR -> searchedItems.sortedByDescending { it.year ?: Int.MIN_VALUE }
                SortOption.LAST_WATCHED -> searchedItems.sortedByDescending { it.lastWatched ?: Long.MIN_VALUE }
            }

            val showEditAsPanel = useDetailPanel && editingItem != null
            val showAddAsPanel = useDetailPanel && showAddDialog

            Scaffold(
                modifier = Modifier
                    .fillMaxSize()
                    .onPreviewKeyEvent { event ->
                        if (
                            event.type == KeyEventType.KeyDown &&
                            !searchFocused &&
                            editingItem == null &&
                            !showAddDialog &&
                            importTitles == null &&
                            event.utf16CodePoint == '/'.code
                        ) {
                            searchFocusRequester.requestFocus()
                            true
                        } else {
                            false
                        }
                    },
                containerColor = DarkBackground,
                topBar = {
                    TopAppBar(
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "Show Off",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 24.sp,
                                    color = TextPrimary
                                )
                                Spacer(Modifier.width(10.dp))
                                if (items.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .background(PrimaryPurple.copy(alpha = 0.2f), RoundedCornerShape(10.dp))
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            "${items.size} titles",
                                            fontSize = 13.sp,
                                            color = PrimaryPurpleLight,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        },
                        actions = {
                            TextButton(onClick = pickFile) {
                                Text(
                                    "Import",
                                    color = PrimaryPurpleLight,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 14.sp
                                )
                            }
                            if (isWide) {
                                Spacer(Modifier.width(4.dp))
                                Button(
                                    onClick = {
                                        editingItem = null
                                        showAddDialog = true
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryPurple),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.Add, null, Modifier.width(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Add", fontWeight = FontWeight.Medium)
                                }
                                Spacer(Modifier.width(8.dp))
                            } else {
                                Spacer(Modifier.width(4.dp))
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBackground)
                    )
                },
                floatingActionButton = {
                    if (!isWide) {
                        FloatingActionButton(
                            onClick = { showAddDialog = true },
                            containerColor = PrimaryPurple,
                            contentColor = Color.White,
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(Icons.Default.Add, "Add media")
                        }
                    }
                }
            ) { padding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = MAX_CONTENT_WIDTH)
                                .fillMaxHeight()
                                .align(Alignment.TopCenter)
                        ) {
                            SecondaryScrollableTabRow(
                                selectedTabIndex = selectedTab,
                                containerColor = DarkBackground,
                                contentColor = PrimaryPurple,
                                edgePadding = 16.dp,
                                indicator = {
                                    TabRowDefaults.SecondaryIndicator(
                                        Modifier.tabIndicatorOffset(selectedTab, matchContentSize = false),
                                        color = PrimaryPurple,
                                        height = 3.dp
                                    )
                                },
                                divider = {}
                            ) {
                                tabs.forEachIndexed { index, title ->
                                    val count = when (index) {
                                        1 -> items.count { it.type == MediaType.MOVIE }
                                        2 -> items.count { it.type == MediaType.TV_SERIES }
                                        3 -> items.count { it.type == MediaType.ANIME }
                                        else -> items.size
                                    }
                                    Tab(
                                        selected = selectedTab == index,
                                        onClick = { selectedTab = index },
                                        selectedContentColor = PrimaryPurple,
                                        unselectedContentColor = TextSecondary
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(vertical = 14.dp, horizontal = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                title,
                                                fontWeight = if (selectedTab == index) FontWeight.SemiBold else FontWeight.Normal
                                            )
                                            if (count > 0) {
                                                Spacer(Modifier.width(6.dp))
                                                Box(
                                                    modifier = Modifier
                                                        .background(
                                                            if (selectedTab == index) PrimaryPurple.copy(alpha = 0.2f) else DarkSurfaceHigh,
                                                            RoundedCornerShape(10.dp)
                                                        )
                                                        .padding(horizontal = 7.dp, vertical = 1.dp)
                                                ) {
                                                    Text(
                                                        "$count",
                                                        fontSize = 11.sp,
                                                        color = if (selectedTab == index) PrimaryPurpleLight else TextSecondary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            SearchBar(
                                query = searchQuery,
                                onQueryChange = { searchQuery = it },
                                focusRequester = searchFocusRequester,
                                onFocusChanged = { searchFocused = it }
                            )

                            SortBar(
                                selected = selectedSort,
                                onSelect = { selectedSort = it }
                            )

                            if (sortedItems.isEmpty()) {
                                if (searchQuery.isNotBlank()) {
                                    NoSearchResults(searchQuery)
                                } else {
                                    EmptyState(selectedTab)
                                }
                            } else if (isWide) {
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(windowSize.gridColumns),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(sortedItems, key = { it.id }) { item ->
                                        MediaCardCompact(
                                            item = item,
                                            selected = editingItem?.id == item.id,
                                            onSelect = {
                                                editingItem = item
                                                showAddDialog = false
                                            },
                                            onEdit = {
                                                editingItem = item
                                                showAddDialog = false
                                            },
                                            onDelete = { onDelete(item.id) }
                                        )
                                    }
                                }
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(sortedItems, key = { it.id }) { item ->
                                        AnimatedVisibility(
                                            visible = true,
                                            enter = fadeIn() + slideInVertically { it / 3 }
                                        ) {
                                            MediaCard(
                                                item = item,
                                                selected = editingItem?.id == item.id,
                                                onEdit = { editingItem = item },
                                                onDelete = { onDelete(item.id) }
                                            )
                                        }
                                    }
                                    item { Spacer(Modifier.height(80.dp)) }
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = useDetailPanel && (showEditAsPanel || showAddAsPanel),
                        enter = fadeIn() + slideInHorizontally { it }
                    ) {
                        Box(
                            modifier = Modifier
                                .width(DETAIL_PANEL_WIDTH)
                                .fillMaxHeight()
                                .background(DarkSurface)
                        ) {
                            key(editingItem?.id ?: -1L, showAddDialog) {
                                AddMediaDialog(
                                    initial = editingItem,
                                    canSearch = tmdbService != null,
                                    embedded = true,
                                    search = { query, type -> tmdbService?.search(query, type) },
                                    getDetail = { tmdbService?.getDetail(it) },
                                    onDismiss = {
                                        editingItem = null
                                        showAddDialog = false
                                    },
                                    onSubmit = { item ->
                                        if (editingItem != null) onEdit(item) else onAdd(item)
                                        editingItem = null
                                        showAddDialog = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (!useDetailPanel) {
                if (showAddDialog) {
                    AddMediaDialog(
                        canSearch = tmdbService != null,
                        search = { query, type -> tmdbService?.search(query, type) },
                        getDetail = { tmdbService?.getDetail(it) },
                        onDismiss = { showAddDialog = false },
                        onSubmit = { item ->
                            onAdd(item)
                            showAddDialog = false
                        }
                    )
                }

                editingItem?.let { current ->
                    AddMediaDialog(
                        initial = current,
                        canSearch = tmdbService != null,
                        search = { query, type -> tmdbService?.search(query, type) },
                        getDetail = { tmdbService?.getDetail(it) },
                        onDismiss = { editingItem = null },
                        onSubmit = { updated ->
                            onEdit(updated)
                            editingItem = null
                        }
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
                    }
                )
            }
        }
    }
}

@Preview
@Composable
private fun SortBar(
    selected: SortOption = SortOption.RECENT,
    onSelect: (SortOption) -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "Sort by",
            color = TextTertiary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.width(10.dp))
        SortOption.entries.forEach { option ->
            val isSelected = selected == option
            Box(
                modifier = Modifier
                    .padding(end = 6.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onSelect(option) }
                    .background(
                        if (isSelected) PrimaryPurple.copy(alpha = 0.18f) else Color.Transparent
                    )
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    option.label,
                    color = if (isSelected) PrimaryPurpleLight else TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
    }
}

@Preview
@Composable
private fun SearchBar(
    query: String = "",
    onQueryChange: (String) -> Unit = {},
    focusRequester: FocusRequester = FocusRequester(),
    onFocusChanged: (Boolean) -> Unit = {}
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .focusRequester(focusRequester)
            .onFocusChanged { onFocusChanged(it.isFocused) },
        placeholder = {
            Text(
                "Search titles, genres, notes  (press / to focus)",
                color = TextTertiary,
                fontSize = 14.sp
            )
        },
        leadingIcon = {
            Icon(
                Icons.Default.Search,
                contentDescription = null,
                tint = TextSecondary
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Clear search",
                        tint = TextSecondary
                    )
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = PrimaryPurple,
            unfocusedBorderColor = DarkSurfaceHigh,
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
            cursorColor = PrimaryPurple,
            focusedContainerColor = DarkSurface,
            unfocusedContainerColor = DarkSurface
        )
    )
}

@Preview
@Composable
private fun NoSearchResults(query: String = "One Piece") {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "No results for \"$query\"",
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextSecondary
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Try a different title, genre, or note",
                fontSize = 13.sp,
                color = TextTertiary
            )
        }
    }
}

@Preview
@Composable
fun EmptyState(selectedTab: Int = 0) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = when (selectedTab) {
                    1 -> "No movies yet"
                    2 -> "No TV series yet"
                    3 -> "No anime yet"
                    else -> "Your watchlist is empty"
                },
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextSecondary
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Tap + to add, or Import a .txt file",
                fontSize = 14.sp,
                color = TextTertiary
            )
        }
    }
}
