package com.heitemol.showoff.network

import io.ktor.client.HttpClient

/**
 * Platform-specific HttpClient builder.
 *
 * @param tokenProvider called on every request — returning a non-null token attaches
 * an `Authorization: Bearer …` header. Returning null leaves the request unauthenticated.
 */
expect fun createHttpClient(tokenProvider: () -> String? = { null }): HttpClient
