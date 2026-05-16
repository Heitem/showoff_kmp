package com.heitemol.showoff.shared.dto

import kotlinx.serialization.Serializable

@Serializable
data class TitleInfo(
    val id: String,
    val type: String,
    val title: String,
    val originalTitle: String? = null,
    val year: Int? = null,
    val endYear: Int? = null,
    val rating: Double? = null,
    val voteCount: Long? = null,
    val runtimeMinutes: Int? = null,
    val genres: List<String> = emptyList(),
    val plot: String? = null,
    val posterUrl: String? = null,
    val directors: List<Person> = emptyList(),
    val writers: List<Person> = emptyList(),
    val cast: List<Person> = emptyList(),
    val countries: List<String> = emptyList(),
    val languages: List<String> = emptyList(),
    val isAnime: Boolean = false,
    val url: String,
)

@Serializable
data class Person(
    val name: String,
    val id: String? = null,
    val role: String? = null,
)

@Serializable
data class SearchResult(
    val id: String,
    val imdbId: String? = null,
    val title: String,
    val year: Int? = null,
    val type: String,
    val posterUrl: String? = null,
    val url: String,
)

@Serializable
data class SearchResponse(
    val query: String,
    val results: List<SearchResult> = emptyList(),
)

@Serializable
data class TmdbSearchResult(
    val id: String,
    val imdbId: String? = null,
    val title: String,
    val year: Int? = null,
    val type: String,
    val posterUrl: String? = null,
    val url: String? = null
)

@Serializable
data class TmdbSearchResponse(
    val query: String,
    val results: List<TmdbSearchResult> = emptyList()
)

@Serializable
data class TmdbTitleDetail(
    val id: String,
    val type: String,
    val title: String,
    val originalTitle: String? = null,
    val year: Int? = null,
    val rating: Double? = null,
    val genres: List<String> = emptyList(),
    val plot: String? = null,
    val posterUrl: String? = null,
    val runtimeMinutes: Int? = null
)
