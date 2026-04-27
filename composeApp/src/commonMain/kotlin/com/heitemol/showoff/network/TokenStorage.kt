package com.heitemol.showoff.network

/**
 * Persistent storage for the user's auth token.
 *
 * `expect class` on purpose — each platform gets its own ctor signature:
 *  - Android: `TokenStorage(context: Context)` (file in app-private filesDir)
 *  - JVM: `TokenStorage()` (file at ~/.showoff/token with 0600 perms)
 *  - wasmJs: `TokenStorage()` (window.localStorage)
 */
expect class TokenStorage {
    fun load(): String?
    fun save(token: String)
    fun clear()
}
