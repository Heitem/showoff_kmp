package com.heitemol.showoff.network

/**
 * Base URL of the ShowOff backend (Ktor server).
 *
 * All three service classes — [TmdbService], [AuthApi], [MediaApi] — target the
 * same host. Change this constant to point the app at a different environment
 * (e.g. `http://localhost:8080` during local development).
 */
const val SERVER_BASE_URL: String = "http://192.168.11.111:8080"
