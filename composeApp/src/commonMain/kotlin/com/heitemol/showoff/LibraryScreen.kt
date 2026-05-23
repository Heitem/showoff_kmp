package com.heitemol.showoff

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.heitemol.showoff.shared.model.MediaItem
import com.heitemol.showoff.shared.model.MediaType
import com.heitemol.showoff.shared.model.SortOption
import com.heitemol.showoff.shared.model.WatchStatus

private val MAX_CONTENT_WIDTH = 1200.dp

@OptIn(ExperimentalMaterial3Api::class)
@Preview
@Composable
fun LibraryTopBar(
    totalCount: Int = 1000,
    onImport: () -> Unit = {},
) {
    TopAppBar(
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Library",
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    color = TextPrimary,
                )
                if (totalCount > 0) {
                    Spacer(Modifier.padding(start = 10.dp))
                    Box(
                        modifier = Modifier
                            .background(
                                PrimaryPurple.copy(alpha = 0.18f),
                                RoundedCornerShape(10.dp),
                            )
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = "$totalCount",
                            fontSize = 12.sp,
                            color = PrimaryPurpleLight,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        },
        actions = {
            TextButton(onClick = onImport) {
                Text(
                    text = "Import",
                    color = PrimaryPurpleLight,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                )
            }
            Spacer(Modifier.padding(end = 4.dp))
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBackground),
    )
}

@Preview
@Composable
fun LibraryBody(
    items: List<MediaItem> = emptyList(),
    selectedTab: Int = 0,
    onSelectTab: (Int) -> Unit = {},
    searchQuery: String = "One Piece",
    onSearchChange: (String) -> Unit = {},
    selectedSort: SortOption = SortOption.LAST_WATCHED,
    onSelectSort: (SortOption) -> Unit = {},
    sortReversed: Boolean = false,
    onToggleSortReversed: () -> Unit = {},
    windowSize: WindowSize = WindowSize(1920.dp, 1080.dp),
    editingItemId: Long? = null,
    searchFocusRequester: FocusRequester = FocusRequester(),
    onSearchFocusChange: (Boolean) -> Unit = {},
    onSelectItem: (MediaItem) -> Unit = {},
    onEditItem: (MediaItem) -> Unit = {},
    onDeleteItem: (Long) -> Unit = {},
    padding: PaddingValues = PaddingValues(),
) {
    val isWide = !windowSize.isCompact

    val tabs = listOf("All", "Movies", "TV Series", "Anime", "Games")
    val filteredItems = when (selectedTab) {
        1 -> items.filter { it.type == MediaType.MOVIE }
        2 -> items.filter { it.type == MediaType.TV_SERIES }
        3 -> items.filter { it.type == MediaType.ANIME }
        4 -> items.filter { it.type == MediaType.GAME }
        else -> items.filter { it.status != WatchStatus.PLAN_TO_WATCH }
    }
    val searchedItems = if (searchQuery.isBlank()) {
        filteredItems
    } else {
        val q = searchQuery.trim()
        filteredItems.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.originalTitle.contains(q, ignoreCase = true) ||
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
    }.let { if (sortReversed) it.reversed() else it }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding),
    ) {
        val listState = rememberLazyListState()
        var searchBarVisible by remember { mutableStateOf(true) }

        LaunchedEffect(listState, isWide) {
            if (isWide) {
                searchBarVisible = true
                return@LaunchedEffect
            }
            var prevIndex = listState.firstVisibleItemIndex
            var prevOffset = listState.firstVisibleItemScrollOffset
            snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
                .collect { (index, offset) ->
                    searchBarVisible = when {
                        index == 0 && offset == 0 -> true
                        index < prevIndex -> true
                        index > prevIndex -> false
                        else -> offset <= prevOffset
                    }
                    prevIndex = index
                    prevOffset = offset
                }
        }

        Column(
            modifier = Modifier
                .widthIn(max = MAX_CONTENT_WIDTH)
                .fillMaxHeight()
                .align(Alignment.TopCenter),
        ) {
            FilterChipsRow(
                tabs = tabs,
                selectedTab = selectedTab,
                items = items,
                onSelectTab = onSelectTab,
            )

            AnimatedVisibility(visible = searchBarVisible) {
                LibrarySearchField(
                    query = searchQuery,
                    onQueryChange = onSearchChange,
                    focusRequester = searchFocusRequester,
                    onFocusChanged = onSearchFocusChange,
                )
            }

            SortRow(
                selected = selectedSort,
                onSelect = onSelectSort,
                reversed = sortReversed,
                onToggleReversed = onToggleSortReversed,
            )

            if (sortedItems.isEmpty()) {
                if (searchQuery.isNotBlank()) {
                    NoSearchResults(searchQuery)
                } else {
                    EmptyState(selectedTab)
                }
            } else if (isWide) {
                val gridState = rememberLazyGridState()
                Box {
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(windowSize.gridColumns),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(sortedItems, key = { it.id }) { item ->
                            MediaCardCompact(
                                modifier = Modifier.animateItem(),
                                item = item,
                                selected = editingItemId == item.id,
                                onSelect = { onSelectItem(item) },
                                onEdit = { onEditItem(item) },
                                onDelete = { onDeleteItem(item.id) },
                            )
                        }
                    }
                    DesktopVerticalScrollbar(
                        state = gridState,
                        modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight()
                    )
                }
            } else {
                Box {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(sortedItems, key = { it.id }) { item ->
                            AnimatedMediaCardEntry(
                                item = item,
                                selected = editingItemId == item.id,
                                onEdit = { onEditItem(item) },
                                onDelete = { onDeleteItem(item.id) },
                            )
                        }
                        item { Spacer(Modifier.height(96.dp)) }
                    }
                    DesktopVerticalScrollbar(
                        state = listState,
                        modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight()
                    )
                }
            }
        }
    }
}

@Preview
@Composable
private fun FilterChipsRow(
    tabs: List<String> = emptyList(),
    selectedTab: Int = 0,
    items: List<MediaItem> = emptyList(),
    onSelectTab: (Int) -> Unit = {},
) {
    val scrollState = rememberScrollState()
    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            tabs.forEachIndexed { index, label ->
                val count = when (index) {
                    1 -> items.count { it.type == MediaType.MOVIE }
                    2 -> items.count { it.type == MediaType.TV_SERIES }
                    3 -> items.count { it.type == MediaType.ANIME }
                    4 -> items.count { it.type == MediaType.GAME }
                    else -> items.size
                }
                FilterChip(
                    label = label,
                    count = count,
                    selected = selectedTab == index,
                    onClick = { onSelectTab(index) },
                )
            }
        }
        DesktopHorizontalScrollbar(
            state = scrollState,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
        )
    }
}

@Preview
@Composable
private fun FilterChip(
    label: String = "Last watched",
    count: Int = 0,
    selected: Boolean = true,
    onClick: () -> Unit = {},
) {
    val bg = if (selected) PrimaryPurple.copy(alpha = 0.2f) else DarkSurface
    val textColor = if (selected) PrimaryPurpleLight else TextSecondary

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .background(bg)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = textColor,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            fontSize = 13.sp,
        )
        if (count > 0) {
            Spacer(Modifier.padding(start = 6.dp))
            Box(
                modifier = Modifier
                    .background(
                        if (selected) PrimaryPurple.copy(alpha = 0.3f) else DarkSurfaceHigh,
                        RoundedCornerShape(8.dp),
                    )
                    .padding(horizontal = 6.dp, vertical = 1.dp),
            ) {
                Text(
                    text = "$count",
                    color = if (selected) PrimaryPurpleLight else TextTertiary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview
@Composable
private fun LibrarySearchField(
    query: String = "",
    onQueryChange: (String) -> Unit = {},
    focusRequester: FocusRequester = FocusRequester(),
    onFocusChanged: (Boolean) -> Unit = {},
) {
    OutlinedTextField(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .focusRequester(focusRequester)
            .onFocusChanged { onFocusChanged(it.isFocused) },
        value = query,
        onValueChange = onQueryChange,
        placeholder = {
            Text(
                text = "Search titles, genres, notes  (press / to focus)",
                color = TextTertiary,
                fontSize = 14.sp,
            )
        },
        leadingIcon = {
            Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary)
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Default.Close, contentDescription = "Clear search", tint = TextSecondary)
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = PrimaryPurple,
            unfocusedBorderColor = Divider,
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
            cursorColor = PrimaryPurple,
            focusedContainerColor = DarkSurface,
            unfocusedContainerColor = DarkSurface,
        ),
    )
}

@Preview
@Composable
private fun SortRow(
    selected: SortOption = SortOption.LAST_WATCHED,
    onSelect: (SortOption) -> Unit = {},
    reversed: Boolean = false,
    onToggleReversed: () -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Sort by",
            color = TextTertiary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.padding(start = 10.dp))
        SortOption.entries.forEach { option ->
            val isSelected = selected == option
            Box(
                modifier = Modifier
                    .padding(end = 6.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onSelect(option) }
                    .background(if (isSelected) PrimaryPurple.copy(alpha = 0.18f) else Color.Transparent)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(
                    text = option.label,
                    color = if (isSelected) PrimaryPurpleLight else TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
        Spacer(Modifier.weight(1f))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onToggleReversed)
                .background(
                    if (reversed) PrimaryPurple.copy(alpha = 0.18f) else Color.Transparent
                )
                .padding(horizontal = 8.dp, vertical = 5.dp),
        ) {
            Icon(
                modifier = Modifier.size(16.dp),
                imageVector = if (reversed) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                contentDescription = if (reversed) "Reverse off" else "Reverse on",
                tint = if (reversed) PrimaryPurpleLight else TextSecondary,
            )
        }
    }
}

@Preview
@Composable
private fun NoSearchResults(query: String = "One Piece") {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "No results for \"$query\"",
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextSecondary,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Try a different title, genre, or note",
                fontSize = 13.sp,
                color = TextTertiary,
            )
        }
    }
}

@Preview
@Composable
private fun EmptyState(selectedTab: Int = 0) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = when (selectedTab) {
                    1 -> "No movies yet"
                    2 -> "No TV series yet"
                    3 -> "No anime yet"
                    else -> "Your library is empty"
                },
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextSecondary,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Tap + to add a title, or use Import to bulk-load from a .txt file",
                fontSize = 13.sp,
                color = TextTertiary,
            )
        }
    }
}

@Composable
private fun AnimatedMediaCardEntry(
    item: MediaItem,
    selected: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    AnimatedVisibility(
        visible = true,
        enter = fadeIn() + slideInVertically { it / 3 },
    ) {
        MediaCard(
            item = item,
            selected = selected,
            onEdit = onEdit,
            onDelete = onDelete,
        )
    }
}