package com.heitemol.showoff.backend.client

import com.github.benmanes.caffeine.cache.Caffeine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jsoup.Jsoup
import org.slf4j.LoggerFactory
import java.net.URLEncoder
import java.time.Duration

/**
 * IMAX release slate, read from Wikipedia's "List of films released in IMAX (20x0s)" pages
 * (TMDB has no IMAX data and imax.com blocks scripted access).
 */
class ImaxClient(private val timeoutMillis: Int) {
    /** [limited]: regional-only or a re-release, so it's marked but not added to the list. */
    data class ImaxRelease(val names: List<String>, val limited: Boolean)

    private val log = LoggerFactory.getLogger(ImaxClient::class.java)
    private val json = Json { ignoreUnknownKeys = true }
    private val cache = Caffeine.newBuilder()
        .expireAfterWrite(Duration.ofHours(12))
        .maximumSize(10)
        .build<Int, List<ImaxRelease>>()

    /** IMAX releases dated in [year]; empty (and not cached) if Wikipedia is unreachable. */
    fun releases(year: Int): List<ImaxRelease> {
        cache.getIfPresent(year)?.let { return it }
        return runCatching { fetch(year) }
            .onSuccess { cache.put(year, it) }
            .getOrElse {
                log.warn("IMAX list for $year unavailable: ${it.message}")
                emptyList()
            }
    }

    private fun fetch(year: Int): List<ImaxRelease> {
        val page = URLEncoder.encode("List of films released in IMAX (${year / 10 * 10}s)", Charsets.UTF_8)
        val body = Jsoup.connect(
            "https://en.wikipedia.org/w/api.php?action=parse&page=$page&prop=wikitext&format=json&formatversion=2&redirects=1"
        )
            .userAgent("ShowOff/1.0 (self-hosted media tracker)")
            .ignoreContentType(true)
            .timeout(timeoutMillis)
            .maxBodySize(0)
            .execute()
            .body()
        val text = json.parseToJsonElement(body).jsonObject["parse"]?.jsonObject
            ?.get("wikitext")?.jsonPrimitive?.contentOrNull ?: error("No wikitext")

        val start = Regex("""\n==\s*$year\s*==""").find(text) ?: return emptyList()
        val end = Regex("""\n==[^=]""").find(text, start.range.last + 1)?.range?.first ?: text.length

        return text.substring(start.range.last + 1, end).split("\n|-").mapNotNull { row ->
            val m = TITLE.find(row) ?: return@mapNotNull null
            val target = m.groups[1]?.value?.let(::clean)
            val display = (m.groups[2]?.value ?: m.groups[3]?.value)?.let(::clean)
            // "Wuthering Heights (2026 film)" -> "Wuthering Heights"
            val names = listOfNotNull(display, target?.replace(Regex("""\s*\([^)]*\)$"""), ""))
                .filter { it.isNotBlank() }.distinct()
            if (names.isEmpty()) return@mapNotNull null
            ImaxRelease(names = names, limited = LIMITED.containsMatchIn(row))
        }
    }

    companion object {
        // First ''italic'' cell of a row: ''[[Target|Display]]'', ''[[Target]]'' or ''Plain''.
        private val TITLE = Regex("""''\s*(?:\[\[([^\]|]+)(?:\|([^\]]+))?]]|([^'\[\n]+?))\s*''""")
        private val LIMITED = Regex("""only\.|originally released|re-released|re-release""", RegexOption.IGNORE_CASE)

        private fun clean(s: String) = s
            .replace(Regex("""\{\{[^}]*}}"""), "")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace('_', ' ')
            .trim()

        /** Loose title key so "Avengers: Doomsday" and "Avengers – Doomsday" match. */
        fun key(title: String): String =
            title.lowercase().replace("&", "and").filter { it.isLetterOrDigit() }
    }
}