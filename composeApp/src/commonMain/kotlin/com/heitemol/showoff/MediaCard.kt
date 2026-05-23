package com.heitemol.showoff

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.heitemol.showoff.shared.model.MediaItem
import com.heitemol.showoff.shared.model.MediaType
import com.heitemol.showoff.shared.model.WatchStatus
import kotlin.math.roundToInt

@Preview
@Composable
fun MediaCard(
    item: MediaItem = MediaItem(0, "Title", MediaType.MOVIE, 2023, 7.5f, WatchStatus.COMPLETED, "", ""),
    selected: Boolean = false,
    onEdit: () -> Unit = {},
    onDelete: () -> Unit = {}
) {
    val accentColor = item.type.color
    val statusColor = item.status.color
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    var menuOpen by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .hoverable(interactionSource)
            .clickable(onClick = onEdit)
            .secondaryClick { menuOpen = true }
            .border(
                width = if (selected) 2.dp else if (isHovered) 1.dp else 0.dp,
                color = if (selected) PrimaryPurple else if (isHovered) PrimaryPurpleLight.copy(alpha = 0.6f) else Color.Transparent,
                shape = RoundedCornerShape(16.dp)
            ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isHovered) 4.dp else 0.dp)
    ) {
        DropdownMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false }
        ) {
            DropdownMenuItem(
                text = { Text(text = "Edit") },
                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                onClick = {
                    menuOpen = false
                    onEdit()
                }
            )
            DropdownMenuItem(
                text = { Text(text = "Delete") },
                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                onClick = {
                    menuOpen = false
                    onDelete()
                }
            )
        }
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp))
                    .background(accentColor)
            )

            AsyncPoster(
                modifier = Modifier
                    .padding(start = 10.dp, top = 10.dp, bottom = 10.dp)
                    .width(64.dp)
                    .height(96.dp)
                    .clip(RoundedCornerShape(8.dp)),
                url = item.posterUrl.takeIf { it.isNotBlank() },
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp, top = 14.dp, bottom = 14.dp, end = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        modifier = Modifier.weight(1f),
                        text = item.title,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    IconButton(
                        modifier = Modifier.size(32.dp),
                        onClick = onDelete,
                    ) {
                        Icon(
                            modifier = Modifier.size(16.dp),
                            imageVector = Icons.Default.Close,
                            contentDescription = "Remove",
                            tint = TextTertiary
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .background(accentColor.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = item.type.label,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = accentColor
                        )
                    }

                    if (item.year != null) {
                        Text(
                            text = "${item.year}",
                            fontSize = 13.sp,
                            color = TextSecondary
                        )
                    }

                    if (item.genre.isNotBlank()) {
                        Text(
                            text = item.genre,
                            fontSize = 13.sp,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (item.rating > 0f && item.status != WatchStatus.PLAN_TO_WATCH) {
                        RatingChip(
                            value = item.rating,
                            label = "You",
                            tint = Color(0xFFFBBF24)
                        )
                    }
                    if (item.tmdbRating > 0f) {
                        RatingChip(
                            value = item.tmdbRating,
                            label = "TMDB",
                            tint = PrimaryPurpleLight
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .background(statusColor.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = item.status.labelFor(item.type),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = statusColor
                        )
                    }
                }

                val isMovie = item.type == MediaType.MOVIE
                val isGame = item.type == MediaType.GAME
                val showWatchedDates = (isMovie || isGame) && item.status == WatchStatus.COMPLETED
                val showLastEpisode = !isMovie && !isGame &&
                    (item.status == WatchStatus.ON_HOLD || item.status == WatchStatus.DROPPED)

                if (showWatchedDates) {
                    item.lastWatched?.let { ts ->
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = (if (isGame) "Played on " else "Watched on ") + formatDate(ts) +
                                if (item.watchedDates.size > 1) " · ${item.watchedDates.size}×" else "",
                            fontSize = 11.sp,
                            color = TextTertiary
                        )
                    }
                } else if (showLastEpisode) {
                    formatLastEpisode(item)?.let { label ->
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            color = TextTertiary
                        )
                    }
                }

                if (item.notes.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = item.notes,
                        fontSize = 12.sp,
                        color = TextTertiary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Preview
@Composable
private fun RatingChip(
    value: Float = 5.5f,
    label: String = "TMDB",
    tint: Color = PrimaryPurpleLight
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            modifier = Modifier.size(14.dp),
            imageVector = Icons.Default.Star,
            contentDescription = null,
            tint = tint
        )
        Spacer(Modifier.width(3.dp))
        Text(
            text = formatRating(value),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = TextPrimary
        )
        Spacer(Modifier.width(3.dp))
        Text(
            text = label,
            fontSize = 10.sp,
            color = TextTertiary
        )
    }
}

fun formatRating(rating: Float): String {
    val rounded = (rating * 10).roundToInt() / 10.0
    return if (rounded == rounded.toInt().toDouble()) "${rounded.toInt()}.0" else "$rounded"
}

fun formatLastEpisode(item: MediaItem): String? {
    val latest = item.latestEpisodeWatch ?: return null
    val episodeLabel = when {
        latest.season != null && latest.episode != null -> "S${latest.season}E${latest.episode}"
        latest.season != null -> "S${latest.season}"
        latest.episode != null -> "E${latest.episode}"
        else -> null
    }
    val parts = listOfNotNull(episodeLabel, latest.watchedAt?.let { formatDate(it) })
    if (parts.isEmpty()) return null
    val suffix = if (item.episodeWatches.size > 1) " · ${item.episodeWatches.size}×" else ""
    return "Last episode " + parts.joinToString(" · ") + suffix
}
