package com.heitemol.showoff.backend.client

import com.github.benmanes.caffeine.cache.Caffeine
import com.heitemol.showoff.shared.dto.Person
import com.heitemol.showoff.shared.dto.SearchResult
import com.heitemol.showoff.shared.dto.TitleInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.jsoup.Jsoup
import org.slf4j.LoggerFactory
import java.net.URLEncoder
import java.time.Duration

/**
 * Thin TMDB v3 client. Accepts IMDB ids (ttXXXXXXX) on the outside — resolves them
 * to TMDB via /find, then fetches full details with appended credits & external ids.
 */
class TmdbClient(
    private val apiKey: String,
    private val timeoutMillis: Int,
    cacheMinutes: Long,
    private val language: String = "en-US",
) {
    private val log = LoggerFactory.getLogger(TmdbClient::class.java)

    private val titleCache = Caffeine.newBuilder()
        .expireAfterWrite(Duration.ofMinutes(cacheMinutes))
        .maximumSize(500)
        .build<String, TitleInfo>()

    private val searchCache = Caffeine.newBuilder()
        .expireAfterWrite(Duration.ofMinutes(cacheMinutes))
        .maximumSize(500)
        .build<String, List<SearchResult>>()

    // key = "movie:123" / "tv:456". Value may be null (no imdb id on TMDB) — cached to avoid retries.
    private val externalIdsCache = Caffeine.newBuilder()
        .expireAfterWrite(Duration.ofHours(24))
        .maximumSize(5000)
        .build<String, java.util.Optional<String>>()

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val base = "https://api.themoviedb.org/3"
    private val posterBase = "https://image.tmdb.org/t/p/w500"

    init {
        require(apiKey.isNotBlank()) { "TMDB_API_KEY is empty. Set it as an env var or in application.conf." }
    }

    fun getTitle(rawId: String): TitleInfo {
        val imdbId = normalizeId(rawId)
        titleCache.getIfPresent(imdbId)?.let { return it }

        val find = getJson("$base/find/$imdbId?external_source=imdb_id&api_key=$apiKey&language=$language").jsonObject
        val movie = find["movie_results"]?.jsonArray?.firstOrNull()?.jsonObject
        val tv = find["tv_results"]?.jsonArray?.firstOrNull()?.jsonObject

        val info = when {
            movie != null -> loadMovie(movie["id"]!!.jsonPrimitive.int, imdbId)
            tv != null -> loadTv(tv["id"]!!.jsonPrimitive.int, imdbId)
            else -> error("No TMDB match for IMDB id $imdbId")
        }
        titleCache.put(imdbId, info)
        return info
    }

    fun search(query: String, type: String? = null): List<SearchResult> {
        val key = "${type ?: "any"}::${query.lowercase()}"
        searchCache.getIfPresent(key)?.let { return it }

        val endpoint = when (type?.lowercase()) {
            "movie" -> "search/movie"
            "tv", "tvseries", "series" -> "search/tv"
            else -> "search/multi"
        }
        val q = URLEncoder.encode(query.trim(), Charsets.UTF_8)
        val resp = getJson("$base/$endpoint?query=$q&api_key=$apiKey&language=$language&include_adult=false").jsonObject
        val items = resp["results"]?.jsonArray ?: return emptyList()

        data class Raw(
            val mediaType: String,
            val tmdbId: Int,
            val name: String,
            val year: Int?,
            val poster: String?,
        )

        val raws = items.mapNotNull { el ->
            val o = el.jsonObject
            val mediaType = o["media_type"]?.jsonPrimitive?.contentOrNull
                ?: if (endpoint == "search/movie") "movie" else "tv"
            if (mediaType == "person") return@mapNotNull null
            val tmdbId = o["id"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
            val name = o["title"]?.jsonPrimitive?.contentOrNull
                ?: o["name"]?.jsonPrimitive?.contentOrNull
                ?: return@mapNotNull null
            val date = o["release_date"]?.jsonPrimitive?.contentOrNull
                ?: o["first_air_date"]?.jsonPrimitive?.contentOrNull
            val year = date?.take(4)?.toIntOrNull()
            val poster = o["poster_path"]?.jsonPrimitive?.contentOrNull?.let { posterBase + it }
            Raw(mediaType, tmdbId, name, year, poster)
        }

        // Fan out IMDB-id lookups in parallel (TMDB's search endpoints don't include external ids).
        val imdbIds = runBlocking(Dispatchers.IO) {
            raws.map { r -> async { r to getImdbId(r.mediaType, r.tmdbId) } }.awaitAll()
        }.toMap()

        val results = raws.map { r ->
            SearchResult(
                id = "tmdb-${r.mediaType}-${r.tmdbId}",
                imdbId = imdbIds[r],
                title = r.name,
                year = r.year,
                type = if (r.mediaType == "tv") "TVSeries" else "Movie",
                posterUrl = r.poster,
                url = "https://www.themoviedb.org/${r.mediaType}/${r.tmdbId}",
            )
        }
        searchCache.put(key, results)
        return results
    }

    private fun getImdbId(mediaType: String, tmdbId: Int): String? {
        val key = "$mediaType:$tmdbId"
        externalIdsCache.getIfPresent(key)?.let { return it.orElse(null) }
        val imdbId = try {
            val o = getJson("$base/$mediaType/$tmdbId/external_ids?api_key=$apiKey").jsonObject
            o["imdb_id"]?.jsonPrimitive?.contentOrNull?.takeIf { it.startsWith("tt") }
        } catch (t: Throwable) {
            log.warn("external_ids lookup failed for $key: ${t.message}")
            null
        }
        externalIdsCache.put(key, java.util.Optional.ofNullable(imdbId))
        return imdbId
    }

    private fun loadMovie(tmdbId: Int, imdbId: String): TitleInfo {
        val o = getJson("$base/movie/$tmdbId?api_key=$apiKey&language=$language&append_to_response=credits,external_ids").jsonObject
        val credits = o["credits"]?.jsonObject
        val year = o["release_date"]?.jsonPrimitive?.contentOrNull?.take(4)?.toIntOrNull()
        val genres = o["genres"]?.jsonArray?.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.contentOrNull }.orEmpty()
        val countries = o["production_countries"]?.jsonArray?.mapNotNull {
            it.jsonObject["name"]?.jsonPrimitive?.contentOrNull
        }.orEmpty()
        val countryCodes = o["production_countries"]?.jsonArray?.mapNotNull {
            it.jsonObject["iso_3166_1"]?.jsonPrimitive?.contentOrNull
        }.orEmpty()
        val langs = o["spoken_languages"]?.jsonArray?.mapNotNull {
            it.jsonObject["english_name"]?.jsonPrimitive?.contentOrNull
                ?: it.jsonObject["name"]?.jsonPrimitive?.contentOrNull
        }.orEmpty()

        return TitleInfo(
            id = imdbId,
            type = "Movie",
            title = o["title"]?.jsonPrimitive?.contentOrNull ?: "Unknown",
            originalTitle = o["original_title"]?.jsonPrimitive?.contentOrNull,
            year = year,
            endYear = null,
            rating = o["vote_average"]?.jsonPrimitive?.doubleOrNull,
            voteCount = o["vote_count"]?.jsonPrimitive?.longOrNull,
            runtimeMinutes = o["runtime"]?.jsonPrimitive?.intOrNull?.takeIf { it > 0 },
            genres = genres,
            plot = o["overview"]?.jsonPrimitive?.contentOrNull,
            posterUrl = o["poster_path"]?.jsonPrimitive?.contentOrNull?.let { posterBase + it },
            directors = crew(credits, jobs = setOf("Director")),
            writers = crew(credits, departments = setOf("Writing")),
            cast = cast(credits, limit = 20),
            countries = countries,
            languages = langs,
            isAnime = animeHeuristic(
                genres = genres,
                countryCodes = countryCodes,
                originalLanguage = o["original_language"]?.jsonPrimitive?.contentOrNull,
            ),
            url = "https://www.imdb.com/title/$imdbId/",
        )
    }

    private fun loadTv(tmdbId: Int, imdbId: String): TitleInfo {
        val o = getJson("$base/tv/$tmdbId?api_key=$apiKey&language=$language&append_to_response=credits,external_ids").jsonObject
        val credits = o["credits"]?.jsonObject
        val firstAir = o["first_air_date"]?.jsonPrimitive?.contentOrNull?.take(4)?.toIntOrNull()
        val lastAir = o["last_air_date"]?.jsonPrimitive?.contentOrNull?.take(4)?.toIntOrNull()
        val status = o["status"]?.jsonPrimitive?.contentOrNull
        val endYear = if (status.equals("Ended", true) || status.equals("Canceled", true)) lastAir else null

        val genres = o["genres"]?.jsonArray?.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.contentOrNull }.orEmpty()
        val originCodes = o["origin_country"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty()
        val runtime = o["episode_run_time"]?.jsonArray?.firstOrNull()?.jsonPrimitive?.intOrNull?.takeIf { it > 0 }
        val langs = o["spoken_languages"]?.jsonArray?.mapNotNull {
            it.jsonObject["english_name"]?.jsonPrimitive?.contentOrNull
                ?: it.jsonObject["name"]?.jsonPrimitive?.contentOrNull
        }.orEmpty()

        return TitleInfo(
            id = imdbId,
            type = "TVSeries",
            title = o["name"]?.jsonPrimitive?.contentOrNull ?: "Unknown",
            originalTitle = o["original_name"]?.jsonPrimitive?.contentOrNull,
            year = firstAir,
            endYear = endYear,
            rating = o["vote_average"]?.jsonPrimitive?.doubleOrNull,
            voteCount = o["vote_count"]?.jsonPrimitive?.longOrNull,
            runtimeMinutes = runtime,
            genres = genres,
            plot = o["overview"]?.jsonPrimitive?.contentOrNull,
            posterUrl = o["poster_path"]?.jsonPrimitive?.contentOrNull?.let { posterBase + it },
            directors = crew(credits, jobs = setOf("Director")),
            writers = crew(credits, departments = setOf("Writing")),
            cast = cast(credits, limit = 20),
            countries = originCodes,
            languages = langs,
            isAnime = animeHeuristic(
                genres = genres,
                countryCodes = originCodes,
                originalLanguage = o["original_language"]?.jsonPrimitive?.contentOrNull,
            ),
            url = "https://www.imdb.com/title/$imdbId/",
        )
    }

    private fun cast(credits: JsonObject?, limit: Int): List<Person> {
        val arr = credits?.get("cast")?.jsonArray ?: return emptyList()
        return arr.take(limit).mapNotNull { el ->
            val o = el.jsonObject
            val name = o["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            Person(
                name = name,
                id = o["id"]?.jsonPrimitive?.intOrNull?.toString(),
                role = o["character"]?.jsonPrimitive?.contentOrNull,
            )
        }
    }

    private fun crew(
        credits: JsonObject?,
        jobs: Set<String> = emptySet(),
        departments: Set<String> = emptySet(),
    ): List<Person> {
        val arr = credits?.get("crew")?.jsonArray ?: return emptyList()
        return arr.mapNotNull { el ->
            val o = el.jsonObject
            val job = o["job"]?.jsonPrimitive?.contentOrNull
            val dept = o["department"]?.jsonPrimitive?.contentOrNull
            val match = (jobs.isNotEmpty() && job != null && job in jobs) ||
                (departments.isNotEmpty() && dept != null && dept in departments)
            if (!match) return@mapNotNull null
            Person(
                name = o["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null,
                id = o["id"]?.jsonPrimitive?.intOrNull?.toString(),
                role = job,
            )
        }.distinctBy { it.name + (it.role ?: "") }
    }

    private fun animeHeuristic(genres: List<String>, countryCodes: List<String>, originalLanguage: String?): Boolean {
        val animated = genres.any { it.equals("Animation", true) }
        val japanese = "JP" in countryCodes || originalLanguage.equals("ja", true)
        return animated && japanese
    }

    private fun normalizeId(raw: String): String {
        val t = raw.trim()
        return if (t.startsWith("tt")) t else "tt$t"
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
                    log.warn("TMDB ${resp.statusCode()} for ${url.replace(apiKey, "***")}: $preview")
                    error("TMDB returned HTTP ${resp.statusCode()}")
                }
                resp.body()
            }
        return json.parseToJsonElement(body)
    }
}
