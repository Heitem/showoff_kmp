package com.heitemol.showoff

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.heitemol.showoff.shared.model.MediaItem
import com.heitemol.showoff.shared.model.MediaType
import com.heitemol.showoff.shared.model.WatchStatus
import kotlin.math.roundToInt

private val MAX_CONTENT_WIDTH = 980.dp

@OptIn(ExperimentalMaterial3Api::class)
@Preview
@Composable
fun StatsTopBar() {
    TopAppBar(
        title = {
            Text(
                text = "Stats",
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                color = TextPrimary,
            )
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBackground),
    )
}

@Preview
@Composable
fun StatsBody(
    items: List<MediaItem> = emptyList(),
    windowSize: WindowSize = WindowSize(1080.dp, 1920.dp),
    padding: PaddingValues = PaddingValues(),
) {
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
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (items.isEmpty()) {
                StatsEmpty()
            } else {
                MetricTiles(items, windowSize)
                StatCard(title = "By type") {
                    MediaType.entries.forEach { type ->
                        val count = items.count { it.type == type }
                        if (count > 0) {
                            BarRow(
                                label = type.label,
                                count = count,
                                total = items.size,
                                color = type.color,
                            )
                        }
                    }
                }
                StatCard(title = "By status") {
                    WatchStatus.entries.forEach { status ->
                        val count = items.count { it.status == status }
                        if (count > 0) {
                            BarRow(
                                label = status.label,
                                count = count,
                                total = items.size,
                                color = status.color,
                            )
                        }
                    }
                }
                val rated = items.filter { it.rating > 0f }
                if (rated.isNotEmpty()) {
                    StatCard(title = "Your ratings") {
                        RatingHistogram(rated)
                    }
                }
                val topGenres = items.computeTopGenres(limit = 6)
                if (topGenres.isNotEmpty()) {
                    StatCard(title = "Top genres") {
                        val maxCount = topGenres.maxOf { it.second }
                        topGenres.forEach { (genre, count) ->
                            BarRow(
                                label = genre,
                                count = count,
                                total = maxCount,
                                color = PrimaryPurple,
                            )
                        }
                    }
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

@Preview
@Composable
private fun MetricTiles(
    items: List<MediaItem> = emptyList(),
    windowSize: WindowSize = WindowSize(1080.dp, 1920.dp)
) {
    val total = items.size
    val watching = items.count { it.status == WatchStatus.WATCHING }
    val completed = items.count { it.status == WatchStatus.COMPLETED }
    val rated = items.filter { it.rating > 0f }
    val avgRating = if (rated.isEmpty()) 0f else rated.sumOf { it.rating.toDouble() }.toFloat() / rated.size

    val tiles = listOf(
        Triple("$total", "Titles", PrimaryPurple),
        Triple("$watching", "Watching", StatusWatching),
        Triple("$completed", "Completed", StatusCompleted),
        Triple(if (rated.isEmpty()) "—" else formatRating(avgRating), "Avg rating", RatingGold),
    )

    if (windowSize.isCompact) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            tiles.chunked(2).forEach { chunk ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    chunk.forEach { (value, label, color) ->
                        MetricTile(
                            modifier = Modifier.weight(1f),
                            value = value,
                            label = label,
                            accent = color,
                        )
                    }
                    if (chunk.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            tiles.forEach { (value, label, color) ->
                MetricTile(
                    modifier = Modifier.weight(1f),
                    value = value,
                    label = label,
                    accent = color,
                )
            }
        }
    }
}

@Preview
@Composable
private fun MetricTile(
    modifier: Modifier = Modifier,
    value: String = "999",
    label: String = "Completed",
    accent: Color = Color.Red,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(DarkSurface)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Box(
            modifier = Modifier
                .height(3.dp)
                .widthIn(min = 28.dp)
                .background(accent, RoundedCornerShape(2.dp)),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = value,
            color = TextPrimary,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            color = TextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Preview
@Composable
fun StatCard(
    title: String = "By status",
    content: @Composable () -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(DarkSurface)
            .padding(16.dp),
    ) {
        Text(
            text = title,
            color = TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            content()
        }
    }
}

@Preview
@Composable
private fun BarRow(
    label: String = "",
    count: Int = 99,
    total: Int = 999,
    color: Color = Color.Red,
) {
    val fraction = if (total <= 0) 0f else (count.toFloat() / total).coerceIn(0f, 1f)
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                color = TextSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = "$count",
                color = TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(DarkSurfaceVariant),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction)
                    .background(color, RoundedCornerShape(3.dp)),
            )
        }
    }
}

@Preview
@Composable
private fun RatingHistogram(rated: List<MediaItem> = emptyList()) {
    val buckets = IntArray(10)
    rated.forEach { item ->
        val idx = (item.rating.roundToInt() - 1).coerceIn(0, 9)
        buckets[idx]++
    }
    val maxCount = buckets.maxOrNull()?.coerceAtLeast(1) ?: 1

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 100.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        buckets.forEachIndexed { i, count ->
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = if (count > 0) "$count" else "",
                    color = TextTertiary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.height(2.dp))
                val heightFraction = count.toFloat() / maxCount
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 4.dp)
                        .height(barHeight(heightFraction))
                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                        .background(if (count > 0) RatingGold else DarkSurfaceVariant),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${i + 1}",
                    color = TextTertiary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

private fun barHeight(fraction: Float): Dp = (4 + fraction * 72).dp

private fun List<MediaItem>.computeTopGenres(limit: Int): List<Pair<String, Int>> {
    val counts = mutableMapOf<String, Int>()
    forEach { item ->
        item.genre
            .split(',', '·', '/', '|')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .forEach { g ->
                counts[g] = (counts[g] ?: 0) + 1
            }
    }
    return counts.entries
        .sortedByDescending { it.value }
        .take(limit)
        .map { it.key to it.value }
}

@Preview
@Composable
private fun StatsEmpty() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 80.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "No stats yet",
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextSecondary,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Add some titles to see breakdowns by type, status, ratings, and genres",
                fontSize = 13.sp,
                color = TextTertiary,
            )
        }
    }
}
