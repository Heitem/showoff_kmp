package com.heitemol.showoff.backend.routes

import com.heitemol.showoff.shared.dto.ErrorResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.http.content.LocalFileContent
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import java.io.File

/**
 * Serves the distributable app builds (Android APK + desktop installers) that
 * the web app's "Desktop & mobile apps" buttons link to — the same self-hosted
 * pattern as the Firefox extension in [extensionRoutes].
 *
 *   GET /downloads/{name}  — streams the file as an attachment.
 *
 * Files live in a plain folder (configured via `downloads.path`, default
 * `./downloads`). Drop the built artifacts there under the stable names the UI
 * expects:
 *   ShowOff-windows.msi, ShowOff-macos.dmg, ShowOff-linux.deb, ShowOff-android.apk
 * A missing file returns 404, so the UI can offer every platform before each
 * binary has been built and copied in.
 */
private val DOWNLOAD_CONTENT_TYPES = mapOf(
    "apk" to ContentType("application", "vnd.android.package-archive"),
    "msi" to ContentType("application", "x-msi"),
    "dmg" to ContentType("application", "x-apple-diskimage"),
    "deb" to ContentType("application", "vnd.debian.binary-package"),
)

fun Route.downloadRoutes(dir: File) {
    get("/downloads/{name}") {
        val name = call.parameters["name"].orEmpty()
        // Only a bare filename is allowed — block path traversal out of the folder.
        if (name.isBlank() || '/' in name || '\\' in name || ".." in name) {
            call.respond(HttpStatusCode.BadRequest, ErrorResponse("Invalid download name"))
            return@get
        }
        val file = File(dir, name)
        if (!file.isFile) {
            call.respond(
                HttpStatusCode.NotFound,
                ErrorResponse(
                    "No download named '$name' on this server",
                    "Looked in '${dir.absolutePath}'. Build the artifact and copy it there " +
                        "(or set DOWNLOADS_PATH), then retry.",
                ),
            )
            return@get
        }
        val contentType = DOWNLOAD_CONTENT_TYPES[file.extension.lowercase()]
            ?: ContentType.Application.OctetStream
        call.response.header(
            HttpHeaders.ContentDisposition,
            "attachment; filename=\"${file.name}\"",
        )
        call.respond(LocalFileContent(file, contentType = contentType))
    }
}
