package com.heitemol.showoff

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.heitemol.showoff.network.TmdbService
import com.heitemol.showoff.shared.dto.YearReleaseMovie
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

private val MAX_CONTENT_WIDTH = 1200.dp
private val ImaxBlue = Color(0xFF0A84FF)

private val MONTHS = listOf(
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December",
)

/** Holds a fetch's result so switching years or sections doesn't refetch. */
sealed interface Load<out T> {
    data object Loading : Load<Nothing>
    data class Ready<T>(val value: T) : Load<T>
    data class Failed(val message: String) : Load<Nothing>
}

/** Cinema section state, hoisted in [ShowOffApp] so it survives section switches. */
class CinemaState {
    private val currentYear = formatDateIso(currentTimeMillis()).take(4).toInt()
    val years = listOf(currentYear, currentYear + 1)

    var yearIndex by mutableIntStateOf(0)
    var imaxOnly by mutableStateOf(false)
    var releases by mutableStateOf<Map<Int, Load<List<YearReleaseMovie>>>>(emptyMap())
    var reloadKey by mutableIntStateOf(0)
    var visited by mutableStateOf(false)

    /** Fetches every year in parallel. */
    suspend fun load(service: TmdbService) = coroutineScope {
        releases = years.associateWith { Load.Loading }
        years.forEach { year ->
            launch {
                val result = runCatching { Load.Ready(service.releasesOfYear(year).movies) }
                    .getOrElse { if (it is CancellationException) throw it else Load.Failed(it.message ?: "Server unreachable") }
                releases = releases + (year to result)
            }
        }
    }
}

@Composable
fun CinemaTopBar(state: CinemaState) {
    MacToolbar(
        title = "Cinema",
        actions = {
            SegmentedControl(
                options = state.years.map { it.toString() },
                selectedIndex = state.yearIndex,
                onSelect = { state.yearIndex = it },
            )
            ToolbarTextButton(label = "Refresh", onClick = { state.reloadKey++ })
        },
    )
}

@Composable
fun CinemaBody(
    state: CinemaState,
    tmdbService: TmdbService?,
    windowSize: WindowSize,
    onAddMovie: (imdbId: String) -> Unit,
    padding: PaddingValues,
) {
    val minCell = if (windowSize.isCompact) 140.dp else 160.dp
    val gridState = rememberLazyGridState()
    Box(modifier = Modifier.fillMaxSize().padding(padding)) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minCell),
            state = gridState,
            modifier = Modifier
                .widthIn(max = MAX_CONTENT_WIDTH)
                .fillMaxHeight()
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 80.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (tmdbService == null) {
                fullWidth { Message("Cinema listings need the server connection") }
            } else {
                releaseItems(state, onAddMovie)
            }
        }
        DesktopVerticalScrollbar(
            state = gridState,
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
        )
    }
}

private fun LazyGridScope.fullWidth(content: @Composable () -> Unit) {
    item(span = { GridItemSpan(maxLineSpan) }) { content() }
}

private fun LazyGridScope.releaseItems(state: CinemaState, onAddMovie: (String) -> Unit) {
    val year = state.years[state.yearIndex]
    when (val load = state.releases[year] ?: Load.Loading) {
        Load.Loading -> fullWidth { Loading() }
        is Load.Failed -> fullWidth { Message("Couldn't load $year releases: ${load.message}") }
        is Load.Ready -> {
            val all = load.value
            val imaxCount = all.count { it.isImax }
            val movies = if (state.imaxOnly) all.filter { it.isImax } else all
            fullWidth {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Caption(
                        text = "Movies released in $year, $imaxCount in IMAX. Tap one to add it to your library.",
                        modifier = Modifier.weight(1f),
                    )
                    SegmentedControl(
                        options = listOf("All", "IMAX"),
                        selectedIndex = if (state.imaxOnly) 1 else 0,
                        onSelect = { state.imaxOnly = it == 1 },
                    )
                }
            }
            if (movies.isEmpty()) {
                fullWidth { Message(if (state.imaxOnly) "No IMAX releases found for $year" else "No releases found for $year") }
                return
            }
            movies.groupBy { it.releaseDate?.monthOrNull() }.forEach { (month, group) ->
                val imax = group.count { it.isImax }
                fullWidth {
                    GridHeader(
                        title = month?.let { MONTHS.getOrNull(it - 1) } ?: "Date unknown",
                        subtitle = filmCount(group.size) + if (imax > 0 && !state.imaxOnly) " · $imax IMAX" else "",
                    )
                }
                items(group, key = { it.id }) { ReleaseCard(it, onAddMovie) }
            }
        }
    }
}

@Composable
private fun ReleaseCard(movie: YearReleaseMovie, onAddMovie: (String) -> Unit) {
    PosterCard(
        title = movie.title,
        posterUrl = movie.posterUrl,
        subtitle = movie.releaseDate?.let { prettyDate(it) } ?: "Date unknown",
        footer = movie.rating?.let { "TMDB ${(it * 10).toInt() / 10.0}" },
        badges = if (movie.isImax) listOf("IMAX" to ImaxBlue) else emptyList(),
        onClick = movie.imdbId?.let { id -> { onAddMovie(id) } },
    )
}

@Composable
private fun PosterCard(
    title: String,
    posterUrl: String?,
    subtitle: String,
    footer: String?,
    badges: List<Pair<String, Color>>,
    onClick: (() -> Unit)?,
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        Box {
            AsyncPoster(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(10.dp)),
                url = posterUrl,
            )
            Row(
                modifier = Modifier.padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                badges.forEach { (label, color) -> Badge(label, color) }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = title,
            color = TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (subtitle.isNotBlank()) {
            Text(text = subtitle, color = TextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (!footer.isNullOrBlank()) {
            Text(text = footer, color = TextTertiary, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun GridHeader(title: String, subtitle: String?) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = title, color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (subtitle != null) {
            Text(text = subtitle, color = TextTertiary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun Badge(label: String, color: Color) {
    Text(
        text = label,
        color = Color.White,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(color)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
private fun Caption(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = TextTertiary,
        fontSize = 12.sp,
        modifier = modifier.padding(vertical = 4.dp),
    )
}

@Composable
private fun Loading() {
    Box(Modifier.fillMaxWidth().padding(top = 80.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = PrimaryPurple)
    }
}

@Composable
private fun Message(text: String) {
    Box(Modifier.fillMaxWidth().padding(top = 80.dp), contentAlignment = Alignment.Center) {
        Text(text = text, color = TextSecondary, fontSize = 14.sp)
    }
}

private fun filmCount(n: Int) = if (n == 1) "1 film" else "$n films"

/** "2026-12-16" -> "Dec 16". */
private fun prettyDate(iso: String): String {
    val month = iso.monthOrNull()?.let { MONTHS.getOrNull(it - 1)?.take(3) } ?: return iso
    val day = iso.drop(8).take(2).toIntOrNull() ?: return iso
    return "$month $day"
}

private fun String.monthOrNull(): Int? = drop(5).take(2).toIntOrNull()