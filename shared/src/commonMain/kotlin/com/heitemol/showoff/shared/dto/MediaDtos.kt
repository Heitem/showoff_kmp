package com.heitemol.showoff.shared.dto

import kotlinx.serialization.Serializable

@Serializable
data class EpisodeWatchDto(
    val season: Int? = null,
    val episode: Int? = null,
    val watchedAt: Long? = null,
)

@Serializable
data class MediaItemDto(
    val id: Long,
    val title: String,
    val type: String,
    val year: Int? = null,
    val rating: Float = 0f,
    val status: String,
    val genre: String = "",
    val notes: String = "",
    val posterUrl: String = "",
    val tmdbRating: Float = 0f,
    val plot: String = "",
    val watchedDates: List<Long> = emptyList(),
    val tmdbId: String = "",
    val episodeWatches: List<EpisodeWatchDto> = emptyList(),
    val originalTitle: String = "",
    val updatedAt: Long,
)

@Serializable
data class MediaUpsertRequest(
    val title: String,
    val type: String,
    val year: Int? = null,
    val rating: Float = 0f,
    val status: String,
    val genre: String = "",
    val notes: String = "",
    val posterUrl: String = "",
    val tmdbRating: Float = 0f,
    val plot: String = "",
    val watchedDates: List<Long> = emptyList(),
    val tmdbId: String = "",
    val episodeWatches: List<EpisodeWatchDto> = emptyList(),
    val originalTitle: String = "",
)
