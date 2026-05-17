package com.heitemol.showoff.backend.routes

import com.heitemol.showoff.shared.dto.ErrorResponse
import com.heitemol.showoff.shared.dto.LatestVersion
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.route
import kotlinx.serialization.json.Json
import java.io.File

class ReleaseManifest(private val file: File) {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    fun load(): LatestVersion? {
        if (!file.isFile) return null
        return runCatching { json.decodeFromString<LatestVersion>(file.readText()) }.getOrNull()
    }
}

fun Route.versionRoutes(manifest: ReleaseManifest) {
    route("/api/version") {
        get("/latest") {
            val latest = manifest.load()
                ?: return@get call.respond(
                    HttpStatusCode.NotFound,
                    ErrorResponse("No release manifest configured")
                )
            call.respond(latest)
        }
    }
}
