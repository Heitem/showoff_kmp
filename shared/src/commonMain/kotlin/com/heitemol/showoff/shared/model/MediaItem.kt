package com.heitemol.showoff.shared.model

enum class MediaType(val label: String) {
    MOVIE("Movie"),
    TV_SERIES("TV Series"),
    ANIME("Anime"),
    GAME("Game")
}

enum class WatchStatus(val label: String) {
    WATCHING("Watching"),
    COMPLETED("Completed"),
    PLAN_TO_WATCH("Plan to Watch"),
    ON_HOLD("On Hold"),
    DROPPED("Dropped");

    /** Label adapted to the media type — games "play" rather than "watch". */
    fun labelFor(type: MediaType): String = when {
        type != MediaType.GAME -> label
        this == WATCHING -> "Playing"
        this == PLAN_TO_WATCH -> "Plan to Play"
        else -> label
    }

    companion object {
        fun allowedFor(type: MediaType): List<WatchStatus> = when (type) {
            MediaType.MOVIE -> listOf(COMPLETED, PLAN_TO_WATCH)
            else -> entries
        }
    }
}

data class EpisodeWatch(
    val season: Int? = null,
    val episode: Int? = null,
    val watchedAt: Long? = null,
) {
    val isEmpty: Boolean get() = season == null && episode == null && watchedAt == null
}

/** Encode a list of [EpisodeWatch] as a single string for storage in a text column. */
fun encodeEpisodeWatches(items: List<EpisodeWatch>): String =
    items.joinToString(";") {
        "${it.season ?: ""}|${it.episode ?: ""}|${it.watchedAt ?: ""}"
    }

/** Decode the text-column form produced by [encodeEpisodeWatches]. */
fun decodeEpisodeWatches(text: String): List<EpisodeWatch> {
    if (text.isBlank()) return emptyList()
    return text.split(";").mapNotNull { entry ->
        val parts = entry.split("|")
        if (parts.size < 3) return@mapNotNull null
        EpisodeWatch(
            season = parts[0].toIntOrNull(),
            episode = parts[1].toIntOrNull(),
            watchedAt = parts[2].toLongOrNull(),
        ).takeUnless { it.isEmpty }
    }
}

data class MediaItem(
    val id: Long,
    val title: String,
    val type: MediaType,
    val year: Int? = null,
    val rating: Float = 0f,
    val status: WatchStatus = WatchStatus.COMPLETED,
    val genre: String = "",
    val notes: String = "",
    val posterUrl: String = "",
    val tmdbRating: Float = 0f,
    val plot: String = "",
    val watchedDates: List<Long> = emptyList(),
    val tmdbId: String = "",
    val episodeWatches: List<EpisodeWatch> = emptyList(),
    val originalTitle: String = "",
) {
    val lastWatched: Long? get() = watchedDates.maxOrNull()
    val isFromTmdb: Boolean get() = tmdbId.isNotBlank()

    /** Most recent episode watch — by date when present, otherwise by (season, episode). */
    val latestEpisodeWatch: EpisodeWatch?
        get() = episodeWatches.maxWithOrNull(
            compareBy(
                { it.watchedAt ?: Long.MIN_VALUE },
                { it.season ?: Int.MIN_VALUE },
                { it.episode ?: Int.MIN_VALUE },
            )
        )
}

enum class SortOption(val label: String) {
    RECENT("Recent"),
    TITLE("Title"),
    RATING("Rating"),
    YEAR("Year"),
    LAST_WATCHED("Last watched")
}
