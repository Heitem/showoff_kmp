package com.heitemol.showoff.backend.client

import com.github.benmanes.caffeine.cache.Caffeine
import com.heitemol.showoff.shared.dto.SearchResult
import com.heitemol.showoff.shared.dto.TitleInfo
import kotlinx.serialization.json.*
import org.jsoup.Jsoup
import org.slf4j.LoggerFactory
import java.net.URLEncoder
import java.time.Duration

/**
 * Thin RAWG (rawg.io) client — the "TMDB for games". Search and detail are normalized
 * into the same [SearchResult] / [TitleInfo] DTOs used by [TmdbClient] so the rest of the
 * stack stays type-agnostic. Game ids are surfaced prefixed as "rawg-{id}" so routing can
 * tell them apart from IMDB ids (ttXXXXXXX).
 */
class RawgClient(
    private val apiKey: String,
    private val timeoutMillis: Int,
    cacheMinutes: Long,
) {
    private val log = LoggerFactory.getLogger(RawgClient::class.java)

    private val gameCache = Caffeine.newBuilder()
        .expireAfterWrite(Duration.ofMinutes(cacheMinutes))
        .maximumSize(500)
        .build<String, TitleInfo>()

    private val searchCache = Caffeine.newBuilder()
        .expireAfterWrite(Duration.ofMinutes(cacheMinutes))
        .maximumSize(500)
        .build<String, List<SearchResult>>()

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val base = "https://api.rawg.io/api"

    init {
        require(apiKey.isNotBlank()) { "RAWG_API_KEY is empty. Set it as an env var or in application.conf." }
    }

    fun search(query: String): List<SearchResult> {
        val key = query.lowercase().trim()
        searchCache.getIfPresent(key)?.let { return it }

        val q = URLEncoder.encode(query.trim(), Charsets.UTF_8)
        val resp = getJson("$base/games?key=$apiKey&search=$q&page_size=20").jsonObject
        val items = resp["results"]?.jsonArray ?: return emptyList()

        val results = items.mapNotNull { el ->
            val o = el.jsonObject
            val id = o["id"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
            val name = o["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val slug = o["slug"]?.jsonPrimitive?.contentOrNull
            val year = o["released"]?.jsonPrimitive?.contentOrNull?.take(4)?.toIntOrNull()
            val poster = o["background_image"]?.jsonPrimitive?.contentOrNull
            SearchResult(
                id = "rawg-$id",
                imdbId = null,
                title = name,
                year = year,
                type = "Game",
                posterUrl = poster,
                url = slug?.let { "https://rawg.io/games/$it" } ?: "https://rawg.io/games/$id",
            )
        }
        searchCache.put(key, results)
        return results
    }

    /** Accepts either a bare RAWG id/slug or the "rawg-{id}" form used externally. */
    fun getGame(rawId: String): TitleInfo {
        val id = rawId.removePrefix("rawg-")
        gameCache.getIfPresent(id)?.let { return it }

        val o = getJson("$base/games/$id?key=$apiKey").jsonObject
        val gameId = o["id"]?.jsonPrimitive?.intOrNull ?: error("No RAWG game for id $id")
        val slug = o["slug"]?.jsonPrimitive?.contentOrNull
        val genres = o["genres"]?.jsonArray
            ?.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.contentOrNull }
            .orEmpty()
        // RAWG user rating is on a 0–5 scale; scale to the app-wide 0–10.
        val rating = o["rating"]?.jsonPrimitive?.doubleOrNull?.let { (it * 2).coerceIn(0.0, 10.0) }

        val info = TitleInfo(
            id = "rawg-$gameId",
            type = "Game",
            title = o["name"]?.jsonPrimitive?.contentOrNull ?: "Unknown",
            originalTitle = null,
            year = o["released"]?.jsonPrimitive?.contentOrNull?.take(4)?.toIntOrNull(),
            endYear = null,
            rating = rating,
            voteCount = o["ratings_count"]?.jsonPrimitive?.longOrNull,
            runtimeMinutes = null,
            genres = genres,
            plot = o["description_raw"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() },
            posterUrl = o["background_image"]?.jsonPrimitive?.contentOrNull,
            countries = emptyList(),
            languages = emptyList(),
            isAnime = false,
            url = slug?.let { "https://rawg.io/games/$it" } ?: "https://rawg.io/games/$gameId",
        )
        gameCache.put(id, info)
        return info
    }

    private fun getJson(url: String): JsonElement {
        val body = Jsoup.connect(url)
            .ignoreContentType(true)
            .ignoreHttpErrors(true)
            .timeout(timeoutMillis)
            .maxBodySize(0)
            .execute()
            .let { resp ->
                if (resp.statusCode() !in 200..299) {
                    val preview = resp.body().take(300)
                    log.warn("RAWG ${resp.statusCode()} for ${url.replace(apiKey, "***")}: $preview")
                    error("RAWG returned HTTP ${resp.statusCode()}")
                }
                resp.body()
            }
        return json.parseToJsonElement(body)
    }
}
