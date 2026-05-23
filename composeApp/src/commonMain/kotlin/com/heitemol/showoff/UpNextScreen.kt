package com.heitemol.showoff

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.heitemol.showoff.shared.model.MediaItem
import com.heitemol.showoff.shared.model.MediaType
import com.heitemol.showoff.shared.model.WatchStatus

private val MAX_CONTENT_WIDTH = 1200.dp

@Preview
@Composable
fun UpNextTopBar() {
    MacToolbar(title = "Up Next")
}

@Preview
@Composable
fun UpNextBody(
    items: List<MediaItem> = emptyList(),
    windowSize: WindowSize = WindowSize(1080.dp, 1920.dp),
    editingItemId: Long? = null,
    onSelectItem: (MediaItem) -> Unit = {},
    onEditItem: (MediaItem) -> Unit = {},
    onDeleteItem: (Long) -> Unit = {},
    padding: PaddingValues = PaddingValues(),
) {
    val shows = items.filter { it.type != MediaType.GAME }
    val games = items.filter { it.type == MediaType.GAME }
    val showsHas = shows.any { it.isUpNext() }
    val gamesHas = games.any { it.isUpNext() }
    val bothPresent = showsHas && gamesHas

    val scrollState = rememberScrollState()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding),
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = MAX_CONTENT_WIDTH)
                .fillMaxHeight()
                .align(Alignment.TopCenter)
                .verticalScroll(scrollState)
                .padding(vertical = 8.dp),
        ) {
            if (!showsHas && !gamesHas) {
                UpNextEmpty()
            } else {
                if (showsHas) {
                    if (bothPresent) GroupHeader(title = "Shows")
                    StatusSections(
                        items = shows,
                        isGames = false,
                        windowSize = windowSize,
                        editingItemId = editingItemId,
                        onSelectItem = onSelectItem,
                        onEditItem = onEditItem,
                        onDeleteItem = onDeleteItem,
                    )
                }
                if (gamesHas) {
                    if (bothPresent) GroupHeader(title = "Games")
                    StatusSections(
                        items = games,
                        isGames = true,
                        windowSize = windowSize,
                        editingItemId = editingItemId,
                        onSelectItem = onSelectItem,
                        onEditItem = onEditItem,
                        onDeleteItem = onDeleteItem,
                    )
                }
                Spacer(Modifier.height(80.dp))
            }
        }
        DesktopVerticalScrollbar(
            state = scrollState,
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight()
        )
    }
}

private fun MediaItem.isUpNext(): Boolean =
    status == WatchStatus.WATCHING ||
        status == WatchStatus.ON_HOLD ||
        status == WatchStatus.PLAN_TO_WATCH ||
        (status == WatchStatus.COMPLETED && lastWatched != null)

@Composable
private fun StatusSections(
    items: List<MediaItem>,
    isGames: Boolean,
    windowSize: WindowSize,
    editingItemId: Long?,
    onSelectItem: (MediaItem) -> Unit,
    onEditItem: (MediaItem) -> Unit,
    onDeleteItem: (Long) -> Unit,
) {
    val watching = items.filter { it.status == WatchStatus.WATCHING }
    val onHold = items.filter { it.status == WatchStatus.ON_HOLD }
    val plan = items.filter { it.status == WatchStatus.PLAN_TO_WATCH }
        .sortedByDescending { it.id }
    val recent = items.filter { it.status == WatchStatus.COMPLETED && it.lastWatched != null }
        .sortedByDescending { it.lastWatched ?: 0L }
        .take(12)

    val heroCardWidth = if (windowSize.isCompact) 160.dp else 180.dp
    val standardCardWidth = if (windowSize.isCompact) 140.dp else 150.dp

    if (watching.isNotEmpty()) {
        SectionHeader(
            title = if (isGames) "Continue Playing" else "Continue Watching",
            subtitle = "${watching.size} active",
        )
        PosterRow(
            items = watching,
            cardWidth = heroCardWidth,
            editingItemId = editingItemId,
            onSelectItem = onSelectItem,
            onEditItem = onEditItem,
            onDeleteItem = onDeleteItem,
        )
        Spacer(Modifier.height(28.dp))
    }
    if (onHold.isNotEmpty()) {
        SectionHeader(
            title = "On Hold",
            subtitle = "${onHold.size} paused",
        )
        PosterRow(
            items = onHold,
            cardWidth = standardCardWidth,
            editingItemId = editingItemId,
            onSelectItem = onSelectItem,
            onEditItem = onEditItem,
            onDeleteItem = onDeleteItem,
        )
        Spacer(Modifier.height(28.dp))
    }
    if (plan.isNotEmpty()) {
        SectionHeader(
            title = if (isGames) "Plan to Play" else "Plan to Watch",
            subtitle = "${plan.size} queued",
        )
        PosterRow(
            items = plan,
            cardWidth = standardCardWidth,
            editingItemId = editingItemId,
            onSelectItem = onSelectItem,
            onEditItem = onEditItem,
            onDeleteItem = onDeleteItem,
        )
        Spacer(Modifier.height(28.dp))
    }
    if (recent.isNotEmpty()) {
        SectionHeader(
            title = if (isGames) "Recently Played" else "Recently Completed",
            subtitle = null,
        )
        PosterRow(
            items = recent,
            cardWidth = standardCardWidth,
            editingItemId = editingItemId,
            onSelectItem = onSelectItem,
            onEditItem = onEditItem,
            onDeleteItem = onDeleteItem,
        )
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun GroupHeader(title: String) {
    Text(
        text = title,
        color = PrimaryPurpleLight,
        fontSize = 22.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
    )
}

@Preview
@Composable
fun SectionHeader(
    title: String = "Continue Watching",
    subtitle: String? = "watching"
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            color = TextPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                color = TextTertiary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Preview
@Composable
fun PosterRow(
    items: List<MediaItem> = emptyList(),
    cardWidth: Dp = 160.dp,
    editingItemId: Long? = null,
    onSelectItem: (MediaItem) -> Unit = {},
    onEditItem: (MediaItem) -> Unit = {},
    onDeleteItem: (Long) -> Unit = {},
) {
    val listState = rememberLazyListState()
    Box(modifier = Modifier.fillMaxWidth()) {
        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(items, key = { it.id }) { item ->
                Box(modifier = Modifier.width(cardWidth)) {
                    MediaCardCompact(
                        item = item,
                        selected = editingItemId == item.id,
                        onSelect = { onSelectItem(item) },
                        onEdit = { onEditItem(item) },
                        onDelete = { onDeleteItem(item.id) },
                    )
                }
            }
        }
        DesktopHorizontalScrollbar(
            state = listState,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
        )
    }
}

@Preview
@Composable
private fun UpNextEmpty() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 80.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Nothing queued",
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextSecondary,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Mark something as Watching or Plan to Watch to see it here",
                fontSize = 13.sp,
                color = TextTertiary,
            )
        }
    }
}
