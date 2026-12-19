package com.heitemol.showoff.shared.dto

import kotlinx.serialization.Serializable

/** A movie whose primary release falls in the given year. */
@Serializable
data class YearReleaseMovie(
    val id: String,
    val imdbId: String? = null,
    val title: String,
    val releaseDate: String? = null,
    val posterUrl: String? = null,
    val rating: Double? = null,
    val overview: String? = null,
    val url: String,
    val isImax: Boolean = false,
)

@Serializable
data class YearReleasesResponse(
    val year: Int,
    val movies: List<YearReleaseMovie> = emptyList(),
)