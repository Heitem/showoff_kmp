package com.heitemol.showoff

/**
 * Lightweight parser for the `showoff://` URI scheme used by the Firefox extension.
 *
 * Recognised forms:
 *  - `showoff://add?imdb=tt1375666` — open the Add dialog prefilled with that title.
 *  - `showoff://add?imdb=tt0903747&title=Breaking%20Bad&type=tv` — extra hints, currently ignored.
 *
 * Parsing is intentionally tolerant: anything unrecognised yields `null` and the
 * caller falls back to the normal launch flow.
 */
object DeepLink {
    private const val SCHEME = "showoff://"
    private const val HOST_ADD = "add"

    fun parseAddImdbId(uri: String?): String? {
        if (uri.isNullOrBlank()) return null
        if (!uri.startsWith(SCHEME, ignoreCase = true)) return null
        val rest = uri.substring(SCHEME.length)
        val (host, queryRaw) = rest.split('?', limit = 2).let {
            it[0] to if (it.size > 1) it[1] else ""
        }
        if (!host.startsWith(HOST_ADD, ignoreCase = true)) return null
        return imdbFromQuery(queryRaw, "imdb")
    }

    /**
     * Web fallback: when the apps aren't installed the extension opens the web
     * app at `https://host/?add=tt1375666` instead of the `showoff://` scheme.
     * Pass `window.location.search` here.
     */
    fun parseAddQuery(query: String?): String? {
        if (query.isNullOrBlank()) return null
        return imdbFromQuery(query.removePrefix("?"), "add")
    }

    private fun imdbFromQuery(queryRaw: String, key: String): String? {
        val params = queryRaw.split('&').mapNotNull { pair ->
            if (pair.isBlank()) return@mapNotNull null
            val (k, v) = pair.split('=', limit = 2).let {
                it[0] to if (it.size > 1) it[1] else ""
            }
            k.lowercase() to decodeFormComponent(v)
        }.toMap()
        val imdb = params[key] ?: return null
        return imdb.takeIf { it.startsWith("tt") && it.length >= 3 }
    }

    private fun decodeFormComponent(s: String): String =
        runCatching {
            val replaced = s.replace('+', ' ')
            val out = StringBuilder()
            var i = 0
            while (i < replaced.length) {
                val c = replaced[i]
                if (c == '%' && i + 2 < replaced.length) {
                    val hex = replaced.substring(i + 1, i + 3)
                    val code = hex.toInt(16)
                    out.append(code.toChar())
                    i += 3
                } else {
                    out.append(c)
                    i++
                }
            }
            out.toString()
        }.getOrDefault(s)
}
