package com.heitemol.showoff.network

import com.heitemol.showoff.shared.dto.AuthResponse
import com.heitemol.showoff.shared.dto.ErrorResponse
import com.heitemol.showoff.shared.dto.LoginRequest
import com.heitemol.showoff.shared.dto.MediaItemDto
import com.heitemol.showoff.shared.dto.MediaUpsertRequest
import com.heitemol.showoff.shared.dto.RegisterRequest
import com.heitemol.showoff.shared.dto.UserDto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json

class AuthApi(private val client: HttpClient, private val baseUrl: String) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun register(email: String, password: String): Result<AuthResponse> = runCatching {
        val resp = client.post("$baseUrl/auth/register") {
            contentType(ContentType.Application.Json)
            setBody(RegisterRequest(email, password))
        }
        if (resp.status.isSuccess()) resp.body() else throw AuthError(extractError(resp.bodyAsText()))
    }

    suspend fun login(email: String, password: String): Result<AuthResponse> = runCatching {
        val resp = client.post("$baseUrl/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(LoginRequest(email, password))
        }
        if (resp.status.isSuccess()) resp.body() else throw AuthError(extractError(resp.bodyAsText()))
    }

    /** Returns null on 401 (token invalid/expired), throws on other errors. */
    suspend fun me(): UserDto? {
        val resp = client.get("$baseUrl/me")
        if (resp.status == HttpStatusCode.Unauthorized) return null
        if (!resp.status.isSuccess()) error("GET /me failed: ${resp.status}")
        return resp.body()
    }

    private fun extractError(body: String): String =
        runCatching { json.decodeFromString<ErrorResponse>(body).error }.getOrDefault(body.take(200))
}

class MediaApi(private val client: HttpClient, private val baseUrl: String) {
    suspend fun list(): List<MediaItemDto> = client.get("$baseUrl/media").body()

    suspend fun create(req: MediaUpsertRequest): MediaItemDto =
        client.post("$baseUrl/media") {
            contentType(ContentType.Application.Json)
            setBody(req)
        }.body()

    suspend fun update(id: Long, req: MediaUpsertRequest): MediaItemDto =
        client.put("$baseUrl/media/$id") {
            contentType(ContentType.Application.Json)
            setBody(req)
        }.body()

    suspend fun delete(id: Long) {
        val resp = client.delete("$baseUrl/media/$id")
        if (!resp.status.isSuccess() && resp.status != HttpStatusCode.NotFound) {
            error("DELETE /media/$id failed: ${resp.status}")
        }
    }
}

class AuthError(message: String) : RuntimeException(message)
