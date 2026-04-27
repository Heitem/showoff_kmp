package com.heitemol.showoff.shared.model

enum class MediaType(val label: String) {
    MOVIE("Movie"),
    TV_SERIES("TV Series"),
    ANIME("Anime")
}

enum class WatchStatus(val label: String) {
    WATCHING("Watching"),
    COMPLETED("Completed"),
    PLAN_TO_WATCH("Plan to Watch"),
    ON_HOLD("On Hold"),
    DROPPED("Dropped");

    companion object {
        fun allowedFor(type: MediaType): List<WatchStatus> = when (type) {
            MediaType.MOVIE -> listOf(COMPLETED, PLAN_TO_WATCH)
            else -> entries
        }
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
    val tmdbId: String = ""
) {
    val lastWatched: Long? get() = watchedDates.maxOrNull()
    val isFromTmdb: Boolean get() = tmdbId.isNotBlank()
}

enum class SortOption(val label: String) {
    RECENT("Recent"),
    TITLE("Title"),
    RATING("Rating"),
    YEAR("Year"),
    LAST_WATCHED("Last watched")
}
