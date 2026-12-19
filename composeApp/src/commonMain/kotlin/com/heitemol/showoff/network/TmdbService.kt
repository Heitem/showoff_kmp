package com.heitemol.showoff.network

import com.heitemol.showoff.shared.dto.TmdbSearchResponse
import com.heitemol.showoff.shared.dto.TmdbSearchResult
import com.heitemol.showoff.shared.dto.TmdbTitleDetail
import com.heitemol.showoff.shared.dto.YearReleasesResponse
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter

class TmdbService(
    private val client: HttpClient,
    val baseUrl: String,
) {
    /**
     * Search for titles.
     * @param query The search query
     * @param type "movie" or "tv"
     */
    suspend fun search(query: String, type: String = "movie"): List<TmdbSearchResult> =
        runCatching {
            client.get("$baseUrl/search") {
                parameter("q", query)
                parameter("type", type)
            }.body<TmdbSearchResponse>().results
        }.getOrElse { emptyList() }

    /**
     * Fetch full details for a title by its IMDb ID (e.g. "tt1375666").
     */
    suspend fun getDetail(imdbId: String): TmdbTitleDetail? =
        runCatching {
            client.get("$baseUrl/title/$imdbId").body<TmdbTitleDetail>()
        }.getOrNull()

    /** Movies released in [year] (server default: current year); throws on failure. */
    suspend fun releasesOfYear(year: Int? = null): YearReleasesResponse =
        client.get("$baseUrl/cinema/releases") {
            if (year != null) parameter("year", year)
        }.body()
}