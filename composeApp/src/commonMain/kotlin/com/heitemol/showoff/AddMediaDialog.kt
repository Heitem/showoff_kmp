package com.heitemol.showoff

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.heitemol.showoff.resources.Res
import com.heitemol.showoff.resources.imdb_logo
import com.heitemol.showoff.shared.dto.TmdbSearchResult
import com.heitemol.showoff.shared.dto.TmdbTitleDetail
import com.heitemol.showoff.shared.model.EpisodeWatch
import com.heitemol.showoff.shared.model.MediaItem
import com.heitemol.showoff.shared.model.MediaType
import com.heitemol.showoff.shared.model.WatchStatus
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource

/** Which flavour of the add/edit form to present. */
enum class MediaKind { Show, Game }

/** Movie/TV/Anime are "shows"; games get their own dialog. */
private val SHOW_TYPES = listOf(MediaType.MOVIE, MediaType.TV_SERIES, MediaType.ANIME)

@Preview
@Composable
fun AddMediaDialog(
    initial: MediaItem? = null,
    kind: MediaKind = MediaKind.Show,
    canSearch: Boolean = true,
    embedded: Boolean = false,
    search: suspend (title: String, searchType: String) -> List<TmdbSearchResult>? = { _, _ -> null },
    getDetail: suspend (imdbId: String) -> TmdbTitleDetail? = { null },
    onDismiss: () -> Unit = {},
    onSubmit: (MediaItem) -> Unit = {}
) {
    val isGameKind = kind == MediaKind.Game
    // `initial` with id == 0 means "Add with prefilled fields" (e.g. from the
    // Firefox extension via showoff:// deep link).  Only treat it as Edit when a
    // real saved row is being modified.
    val isEdit = initial != null && initial.id != 0L
    val scope = rememberCoroutineScope()

    var title by remember { mutableStateOf(initial?.title ?: "") }
    var originalTitle by remember { mutableStateOf(initial?.originalTitle ?: "") }
    var type by remember {
        mutableStateOf(initial?.type ?: if (isGameKind) MediaType.GAME else MediaType.MOVIE)
    }
    var yearText by remember { mutableStateOf(initial?.year?.toString() ?: "") }
    var rating by remember { mutableFloatStateOf(initial?.rating ?: 7f) }
    var status by remember { mutableStateOf(initial?.status ?: WatchStatus.COMPLETED) }
    var genre by remember { mutableStateOf(initial?.genre ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var posterUrl by remember { mutableStateOf(initial?.posterUrl ?: "") }
    var tmdbRating by remember { mutableFloatStateOf(initial?.tmdbRating ?: 0f) }
    var plot by remember { mutableStateOf(initial?.plot ?: "") }
    var tmdbId by remember { mutableStateOf(initial?.tmdbId ?: "") }
    var watchedDates by remember { mutableStateOf(initial?.watchedDates ?: emptyList()) }
    var newDateText by remember { mutableStateOf("") }
    var episodeWatches by remember { mutableStateOf(initial?.episodeWatches ?: emptyList()) }
    var newEpisodeSeasonText by remember { mutableStateOf("") }
    var newEpisodeNumberText by remember { mutableStateOf("") }
    var newEpisodeDateText by remember { mutableStateOf("") }

    // Locked when this entry is tied to a TMDB record; user can unlock to edit manually.
    var locked by remember { mutableStateOf(initial?.isFromTmdb == true) }

    var searchResults by remember { mutableStateOf<List<TmdbSearchResult>?>(null) }
    var isSearching by remember { mutableStateOf(false) }

    val uriHandler = LocalUriHandler.current

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = PrimaryPurple,
        unfocusedBorderColor = DarkSurfaceHigh,
        focusedLabelColor = PrimaryPurple,
        unfocusedLabelColor = TextSecondary,
        cursorColor = PrimaryPurple,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        disabledBorderColor = DarkSurfaceHigh,
        disabledTextColor = TextSecondary,
        disabledLabelColor = TextTertiary
    )

    fun mapApiType(apiType: String): MediaType = when (apiType.lowercase()) {
        "movie" -> MediaType.MOVIE
        "game", "games", "videogame", "video_game" -> MediaType.GAME
        else -> if (type == MediaType.ANIME) MediaType.ANIME else MediaType.TV_SERIES
    }

    fun doSearch() {
        if (title.isBlank() || !canSearch) return
        val searchType = if (isGameKind) "game" else when (type) {
            MediaType.MOVIE -> "movie"
            else -> "tv"
        }
        scope.launch {
            isSearching = true
            searchResults = null
            searchResults = search(title.trim(), searchType)
            isSearching = false
        }
    }

    fun selectResult(result: TmdbSearchResult) {
        searchResults = null
        title = result.title
        originalTitle = ""
        result.year?.let { yearText = it.toString() }
        type = mapApiType(result.type)
        posterUrl = result.posterUrl ?: ""
        tmdbId = result.imdbId ?: result.id
        locked = true

        // Movies/TV are looked up by IMDb id; games carry no IMDb id, so fall back to
        // the RAWG-prefixed result id (e.g. "rawg-12345") for the detail fetch.
        val isGameResult = result.type.equals("Game", ignoreCase = true) ||
            result.id.startsWith("rawg-")
        val lookupId = result.imdbId ?: result.id.takeIf { isGameResult } ?: return
        scope.launch {
            isSearching = true
            val detail = getDetail(lookupId)
            if (detail != null) {
                title = detail.title
                originalTitle = detail.originalTitle?.takeIf { it.isNotBlank() && it != detail.title }.orEmpty()
                detail.year?.let { yearText = it.toString() }
                type = mapApiType(detail.type)
                if (detail.genres.isNotEmpty()) genre = detail.genres.take(3).joinToString(", ")
                detail.rating?.let { tmdbRating = it.toFloat().coerceIn(0f, 10f) }
                detail.plot?.takeIf { it.isNotBlank() }?.let { plot = it }
                detail.posterUrl?.takeIf { it.isNotBlank() }?.let { posterUrl = it }
            }
            isSearching = false
        }
    }

    fun clearTmdbLink() {
        locked = false
        tmdbId = ""
        tmdbRating = 0f
        plot = ""
        posterUrl = ""
        originalTitle = ""
    }

    val allowedStatuses = WatchStatus.allowedFor(type)
    if (status !in allowedStatuses) status = allowedStatuses.first()

    val noun = if (isGameKind) "Game" else "Show"
    val titleText = if (isEdit) "Edit $noun" else "Add $noun"

    val formContent: @Composable () -> Unit = {
        val scrollState = rememberScrollState()
        Box {
            Column(
                modifier = Modifier.verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (posterUrl.isNotBlank() || locked) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AsyncPoster(
                            modifier = Modifier
                                .width(88.dp)
                                .height(120.dp)
                                .clip(RoundedCornerShape(8.dp)),
                            url = posterUrl.takeIf { it.isNotBlank() },
                            previewable = true,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            if (locked) {
                                Box(
                                    modifier = Modifier
                                        .background(PrimaryPurple.copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = if (type == MediaType.GAME) "Linked to RAWG" else "Linked to TMDB",
                                        fontSize = 11.sp,
                                        color = PrimaryPurpleLight,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                if (tmdbId.startsWith("tt")) {
                                    TextButton(
                                        onClick = { uriHandler.openUri("https://www.imdb.com/title/$tmdbId/") },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                    ) {
                                        Icon(
                                            modifier = Modifier.size(14.dp),
                                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                            contentDescription = null,
                                            tint = PrimaryPurpleLight
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "Show in",
                                            fontSize = 12.sp,
                                            color = PrimaryPurpleLight
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Image(
                                            modifier = Modifier.height(16.dp),
                                            painter = painterResource(Res.drawable.imdb_logo),
                                            contentDescription = "IMDb",
                                        )
                                    }
                                }
                                TextButton(
                                    onClick = { clearTmdbLink() },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                ) {
                                    Text(
                                        text = "Edit manually",
                                        fontSize = 12.sp,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                if (!isGameKind) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Type",
                            color = TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SHOW_TYPES.forEach { mediaType ->
                                FilterChip(
                                    selected = type == mediaType,
                                    enabled = !locked,
                                    onClick = {
                                        type = mediaType
                                        searchResults = null
                                    },
                                    label = { Text(text = mediaType.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = mediaType.color,
                                        selectedLabelColor = Color.White,
                                        containerColor = DarkSurfaceVariant,
                                        labelColor = TextSecondary,
                                        disabledContainerColor = DarkSurfaceVariant,
                                        disabledLabelColor = TextTertiary,
                                        disabledSelectedContainerColor = mediaType.color.copy(alpha = 0.5f),
                                        disabledLeadingIconColor = TextTertiary
                                    )
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        modifier = Modifier.weight(1f),
                        value = title,
                        onValueChange = {
                            title = it
                            if (searchResults != null) searchResults = null
                        },
                        label = { Text(text = "Title") },
                        singleLine = true,
                        enabled = !locked,
                        colors = textFieldColors
                    )
                    if (canSearch && !locked) {
                        IconButton(
                            modifier = Modifier
                                .size(52.dp)
                                .background(DarkSurfaceVariant, RoundedCornerShape(12.dp)),
                            onClick = { doSearch() },
                            enabled = title.isNotBlank() && !isSearching,
                        ) {
                            if (isSearching) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = PrimaryPurple,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    Icons.Default.Search,
                                    contentDescription = "Search",
                                    tint = PrimaryPurpleLight
                                )
                            }
                        }
                    }
                }

                if (originalTitle.isNotBlank()) {
                    OutlinedTextField(
                        modifier = Modifier.fillMaxWidth(),
                        value = originalTitle,
                        onValueChange = { originalTitle = it },
                        label = { Text(text = "Original title") },
                        singleLine = true,
                        enabled = !locked,
                        colors = textFieldColors
                    )
                }

                searchResults?.let { results ->
                    if (results.isEmpty()) {
                        Text(
                            modifier = Modifier.padding(start = 4.dp),
                            text = "No results found",
                            color = TextTertiary,
                            fontSize = 13.sp,
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(DarkSurfaceVariant, RoundedCornerShape(12.dp))
                                .padding(4.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            results.take(6).forEach { result ->
                                val resultType = when (result.type.lowercase()) {
                                    "movie" -> MediaType.MOVIE
                                    "game", "games", "videogame", "video_game" -> MediaType.GAME
                                    else -> MediaType.TV_SERIES
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { selectResult(result) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    AsyncPoster(
                                        modifier = Modifier
                                            .width(32.dp)
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(4.dp)),
                                        url = result.posterUrl,
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = result.title,
                                            color = TextPrimary,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 14.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (result.year != null) {
                                            Text(
                                                text = "${result.year}",
                                                color = TextTertiary,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .background(
                                                resultType.color.copy(alpha = 0.18f),
                                                RoundedCornerShape(6.dp)
                                            )
                                            .padding(horizontal = 7.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = resultType.label,
                                            color = resultType.color,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                            if (results.size > 6) {
                                Text(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                    text = "+ ${results.size - 6} more…",
                                    color = TextTertiary,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        modifier = Modifier.weight(1f),
                        value = yearText,
                        onValueChange = { yearText = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text(text = "Year") },
                        singleLine = true,
                        enabled = !locked,
                        colors = textFieldColors
                    )
                    OutlinedTextField(
                        modifier = Modifier.weight(1.5f),
                        value = genre,
                        onValueChange = { genre = it },
                        label = { Text(text = "Genre") },
                        singleLine = true,
                        enabled = !locked,
                        colors = textFieldColors
                    )
                }

                if (tmdbRating > 0f) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            modifier = Modifier.size(16.dp),
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = PrimaryPurpleLight
                        )
                        Text(
                            text = "${if (type == MediaType.GAME) "RAWG" else "TMDB"} rating: ${formatRating(tmdbRating)}/10",
                            fontSize = 13.sp,
                            color = TextSecondary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                if (status != WatchStatus.PLAN_TO_WATCH) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Your rating",
                                color = TextSecondary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    modifier = Modifier.size(16.dp),
                                    imageVector = Icons.Default.Star,
                                    contentDescription = null,
                                    tint = Color(0xFFFBBF24)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "${formatRating(rating)}/10",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextPrimary
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Slider(
                            value = rating,
                            onValueChange = { rating = it },
                            valueRange = 0f..10f,
                            steps = 19,
                            colors = SliderDefaults.colors(
                                thumbColor = PrimaryPurple,
                                activeTrackColor = PrimaryPurple,
                                inactiveTrackColor = DarkSurfaceHigh
                            )
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Status",
                        color = TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        allowedStatuses.forEach { watchStatus ->
                            FilterChip(
                                selected = status == watchStatus,
                                onClick = { status = watchStatus },
                                label = {
                                    Text(
                                        text = watchStatus.labelFor(type),
                                        fontSize = 12.sp
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = watchStatus.color,
                                    selectedLabelColor = Color.White,
                                    containerColor = DarkSurfaceVariant,
                                    labelColor = TextSecondary
                                )
                            )
                        }
                    }
                }

                val isMovie = type == MediaType.MOVIE
                val isGame = type == MediaType.GAME
                // Games and movies are one-shot completions (dated), not episodic.
                val showWatchedDates = (isMovie || isGame) && status == WatchStatus.COMPLETED
                val showLastEpisode = !isMovie && !isGame &&
                    (status == WatchStatus.ON_HOLD || status == WatchStatus.DROPPED)

                if (showWatchedDates) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (isGame) "Played on" else "Watched on",
                            color = TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            watchedDates.sortedDescending().forEach { ts ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(DarkSurfaceVariant, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        modifier = Modifier.weight(1f),
                                        text = formatDate(ts),
                                        color = TextPrimary,
                                        fontSize = 13.sp,
                                    )
                                    IconButton(
                                        modifier = Modifier.size(24.dp),
                                        onClick = { watchedDates = watchedDates - ts },
                                    ) {
                                        Icon(
                                            modifier = Modifier.size(14.dp),
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Remove date",
                                            tint = TextTertiary
                                        )
                                    }
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    modifier = Modifier.weight(1f),
                                    value = newDateText,
                                    onValueChange = { newDateText = it },
                                    placeholder = {
                                        Text(
                                            text = "YYYY-MM-DD",
                                            fontSize = 13.sp
                                        )
                                    },
                                    singleLine = true,
                                    colors = textFieldColors
                                )
                                TextButton(onClick = {
                                    parseDateOrNull(newDateText)?.let {
                                        watchedDates = watchedDates + it
                                        newDateText = ""
                                    }
                                }) {
                                    Text(
                                        text = "Add",
                                        color = PrimaryPurpleLight,
                                        fontSize = 13.sp
                                    )
                                }
                                TextButton(onClick = {
                                    watchedDates = watchedDates + currentTimeMillis()
                                }) {
                                    Text(
                                        text = "Today",
                                        color = PrimaryPurpleLight,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }
                }

                if (showLastEpisode) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Last episode watched",
                            color = TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            episodeWatches
                                .sortedByDescending { it.watchedAt ?: Long.MIN_VALUE }
                                .forEach { entry ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(DarkSurfaceVariant, RoundedCornerShape(8.dp))
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            modifier = Modifier.weight(1f),
                                            text = formatEpisodeWatchEntry(entry),
                                            color = TextPrimary,
                                            fontSize = 13.sp,
                                        )
                                        IconButton(
                                            modifier = Modifier.size(24.dp),
                                            onClick = { episodeWatches = episodeWatches - entry },
                                        ) {
                                            Icon(
                                                modifier = Modifier.size(14.dp),
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Remove episode",
                                                tint = TextTertiary
                                            )
                                        }
                                    }
                                }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    modifier = Modifier.weight(1f),
                                    value = newEpisodeSeasonText,
                                    onValueChange = {
                                        newEpisodeSeasonText = it.filter { c -> c.isDigit() }.take(3)
                                    },
                                    label = { Text(text = "Season") },
                                    singleLine = true,
                                    colors = textFieldColors
                                )
                                OutlinedTextField(
                                    modifier = Modifier.weight(1f),
                                    value = newEpisodeNumberText,
                                    onValueChange = {
                                        newEpisodeNumberText = it.filter { c -> c.isDigit() }.take(4)
                                    },
                                    label = { Text(text = "Episode") },
                                    singleLine = true,
                                    colors = textFieldColors
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    modifier = Modifier.weight(1f),
                                    value = newEpisodeDateText,
                                    onValueChange = { newEpisodeDateText = it },
                                    placeholder = {
                                        Text(
                                            text = "YYYY-MM-DD",
                                            fontSize = 13.sp
                                        )
                                    },
                                    singleLine = true,
                                    colors = textFieldColors
                                )
                                TextButton(onClick = {
                                    val season = newEpisodeSeasonText.toIntOrNull()
                                    val episode = newEpisodeNumberText.toIntOrNull()
                                    val date = parseDateOrNull(newEpisodeDateText)
                                    if (season != null || episode != null || date != null) {
                                        episodeWatches = episodeWatches +
                                            EpisodeWatch(season, episode, date)
                                        newEpisodeSeasonText = ""
                                        newEpisodeNumberText = ""
                                        newEpisodeDateText = ""
                                    }
                                }) {
                                    Text(
                                        text = "Add",
                                        color = PrimaryPurpleLight,
                                        fontSize = 13.sp
                                    )
                                }
                                TextButton(onClick = {
                                    newEpisodeDateText = formatDateIso(currentTimeMillis())
                                }) {
                                    Text(
                                        text = "Today",
                                        color = PrimaryPurpleLight,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }
                }

                if (plot.isNotBlank() || locked) {
                    OutlinedTextField(
                        modifier = Modifier.fillMaxWidth(),
                        value = plot,
                        onValueChange = { plot = it },
                        label = { Text(if (type == MediaType.GAME) "Description (from RAWG)" else "Plot (from TMDB)") },
                        minLines = 2,
                        maxLines = 4,
                        enabled = !locked,
                        colors = textFieldColors
                    )
                }

                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Your notes (optional)") },
                    minLines = 2,
                    maxLines = 3,
                    colors = textFieldColors
                )
            }
            DesktopVerticalScrollbar(
                state = scrollState,
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight()
            )
        }
    }

    val submit: () -> Unit = {
        if (title.isNotBlank()) {
            onSubmit(
                MediaItem(
                    id = initial?.id ?: 0,
                    title = title.trim(),
                    type = type,
                    year = yearText.toIntOrNull(),
                    rating = if (status == WatchStatus.PLAN_TO_WATCH) 0f else rating,
                    status = status,
                    genre = genre.trim(),
                    notes = notes.trim(),
                    posterUrl = posterUrl.trim(),
                    tmdbRating = tmdbRating,
                    plot = plot.trim(),
                    watchedDates = watchedDates.distinct().sorted(),
                    tmdbId = tmdbId.trim(),
                    episodeWatches = episodeWatches,
                    originalTitle = originalTitle.trim(),
                )
            )
        }
    }

    val confirmButton: @Composable () -> Unit = {
        Button(
            onClick = submit,
            enabled = title.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryPurple)
        ) {
            if (!isEdit) {
                Icon(Icons.Default.Add, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(if (isEdit) "Save" else "Add")
        }
    }

    val cancelButton: @Composable () -> Unit = {
        TextButton(onClick = onDismiss) {
            Text("Cancel", color = TextSecondary)
        }
    }

    if (embedded) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .background(DarkSurface)
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    modifier = Modifier.weight(1f),
                    text = titleText,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = TextPrimary,
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Close panel",
                        tint = TextSecondary
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Box(modifier = Modifier.weight(1f)) {
                formContent()
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                cancelButton()
                Spacer(Modifier.width(8.dp))
                confirmButton()
            }
        }
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = DarkSurface,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = {
                Text(
                    titleText,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                )
            },
            text = formContent,
            confirmButton = confirmButton,
            dismissButton = cancelButton
        )
    }
}

private fun formatEpisodeWatchEntry(entry: EpisodeWatch): String {
    val episodeLabel = when {
        entry.season != null && entry.episode != null -> "S${entry.season}E${entry.episode}"
        entry.season != null -> "S${entry.season}"
        entry.episode != null -> "E${entry.episode}"
        else -> null
    }
    val parts = listOfNotNull(episodeLabel, entry.watchedAt?.let { formatDate(it) })
    return parts.joinToString(" · ")
}
