package com.heitemol.showoff.network

import kotlinx.browser.localStorage
import org.w3c.dom.get

/**
 * Stores the JWT in `window.localStorage`. Persistence model is the browser's
 * (origin-scoped, survives reloads, cleared by user via site data).
 */
actual class TokenStorage {
    actual fun load(): String? = runCatching {
        localStorage[KEY]?.takeIf { it.isNotBlank() }
    }.getOrNull()

    actual fun save(token: String) {
        runCatching { localStorage.setItem(KEY, token) }
    }

    actual fun clear() {
        runCatching { localStorage.removeItem(KEY) }
    }

    private companion object {
        const val KEY = "showoff.token"
    }
}
