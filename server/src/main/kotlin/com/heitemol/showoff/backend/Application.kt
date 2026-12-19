package com.heitemol.showoff.backend

import com.heitemol.showoff.backend.auth.JwtConfig
import com.heitemol.showoff.backend.auth.authRoutes
import com.heitemol.showoff.backend.client.ImaxClient
import com.heitemol.showoff.backend.client.RawgClient
import com.heitemol.showoff.backend.client.TmdbClient
import com.heitemol.showoff.backend.db.DatabaseFactory
import com.heitemol.showoff.backend.db.MediaRepository
import com.heitemol.showoff.backend.db.UserRepository
import com.heitemol.showoff.backend.routes.ExtensionBundle
import com.heitemol.showoff.backend.routes.ReleaseManifest
import com.heitemol.showoff.backend.routes.cinemaRoutes
import com.heitemol.showoff.backend.routes.downloadRoutes
import com.heitemol.showoff.backend.routes.extensionRoutes
import com.heitemol.showoff.backend.routes.imdbRoutes
import com.heitemol.showoff.backend.routes.mediaRoutes
import com.heitemol.showoff.backend.routes.versionRoutes
import java.io.File
import com.heitemol.showoff.shared.dto.ErrorResponse
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.auth.jwt.*
import io.ktor.server.netty.EngineMain
import io.ktor.server.plugins.calllogging.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.plugins.cors.routing.*
import io.ktor.server.plugins.defaultheaders.*
import io.ktor.server.plugins.statuspages.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.serialization.json.Json

fun main(args: Array<String>) = EngineMain.main(args)

fun Application.module() {
    val apiKey = environment.config.propertyOrNull("tmdb.apiKey")?.getString().orEmpty()
        .ifBlank { System.getenv("TMDB_API_KEY").orEmpty() }
    check(apiKey.isNotBlank()) {
        "TMDB_API_KEY is not set. Export it as an env var or add tmdb.apiKey to application.conf."
    }
    val tmdbTimeout = environment.config.property("tmdb.timeoutMillis").getString().toInt()
    val tmdbCacheMinutes = environment.config.property("tmdb.cacheMinutes").getString().toLong()
    val tmdbLanguage = environment.config.propertyOrNull("tmdb.language")?.getString() ?: "en-US"

    val rawgKey = environment.config.propertyOrNull("rawg.apiKey")?.getString().orEmpty()
        .ifBlank { System.getenv("RAWG_API_KEY").orEmpty() }
    val rawgTimeout = environment.config.propertyOrNull("rawg.timeoutMillis")?.getString()?.toInt() ?: tmdbTimeout
    val rawgCacheMinutes = environment.config.propertyOrNull("rawg.cacheMinutes")?.getString()?.toLong() ?: tmdbCacheMinutes

    val dbPath = environment.config.property("db.path").getString()
    val extensionPath = environment.config.propertyOrNull("extension.path")?.getString()
        ?: "./browserExtension/firefox"
    val extensionBundle = ExtensionBundle.resolve(extensionPath)
    if (extensionBundle.exists()) {
        log.info("Serving Firefox extension from ${extensionBundle.resolvedPath}")
    } else {
        log.warn(
            "Extension folder not found (looked near '$extensionPath', cwd=${System.getProperty("user.dir")}) " +
            "— /extension/* routes will 404. Set EXTENSION_PATH to the browserExtension/firefox folder."
        )
    }

    val releaseManifestPath = environment.config.propertyOrNull("release.manifestPath")?.getString()
        ?: "./release.json"
    val releaseManifest = ReleaseManifest(File(releaseManifestPath))
    if (releaseManifest.load() == null) {
        log.info(
            "Release manifest not found at $releaseManifestPath — /api/version/latest will 404. " +
            "Drop a release.json there (or set RELEASE_MANIFEST_PATH) to enable update checks."
        )
    }

    val downloadsDir = File(
        environment.config.propertyOrNull("downloads.path")?.getString() ?: "./downloads"
    )
    if (downloadsDir.isDirectory) {
        log.info("Serving app downloads from ${downloadsDir.absolutePath}")
    } else {
        log.info(
            "Downloads folder not found at ${downloadsDir.absolutePath} — /downloads/* will 404 " +
            "until you create it and add builds (or set DOWNLOADS_PATH)."
        )
    }

    val jwtCfg = JwtConfig(
        secret = environment.config.property("jwt.secret").getString(),
        issuer = environment.config.property("jwt.issuer").getString(),
        audience = environment.config.property("jwt.audience").getString(),
        realm = environment.config.property("jwt.realm").getString(),
        expiryDays = environment.config.property("jwt.expiryDays").getString().toLong(),
    )
    if (jwtCfg.secret.startsWith("dev-change-me")) {
        log.warn("JWT secret is the default dev value — set JWT_SECRET before exposing this server.")
    }

    DatabaseFactory.init(dbPath)
    val users = UserRepository()
    val media = MediaRepository()
    val tmdb = TmdbClient(apiKey, tmdbTimeout, tmdbCacheMinutes, tmdbLanguage)
    val imax = ImaxClient(tmdbTimeout)
    val rawg = if (rawgKey.isNotBlank()) {
        RawgClient(rawgKey, rawgTimeout, rawgCacheMinutes)
    } else {
        log.warn("RAWG_API_KEY is not set — game search/detail will be unavailable. Get a free key at rawg.io/apidocs.")
        null
    }

    install(DefaultHeaders)
    install(CallLogging)
    // CORS must be installed before routing/auth so the OPTIONS preflight gets a 2xx
    // before any handler (incl. JWT challenges) sees the request. anyHost() is fine
    // for a LAN-only service; lock it down to specific origins if you ever expose it.
    install(CORS) {
        anyHost()
        allowMethod(HttpMethod.Options)
        allowMethod(HttpMethod.Get)
        allowMethod(HttpMethod.Post)
        allowMethod(HttpMethod.Put)
        allowMethod(HttpMethod.Delete)
        allowHeader(HttpHeaders.ContentType)
        allowHeader(HttpHeaders.Authorization)
        allowCredentials = true
    }
    install(ContentNegotiation) {
        json(Json { prettyPrint = true; ignoreUnknownKeys = true })
    }
    install(Authentication) {
        jwt("auth-jwt") {
            realm = jwtCfg.realm
            verifier(jwtCfg.verifier)
            validate { cred ->
                val uid = cred.payload.getClaim("uid").asLong()
                if (uid != null && cred.payload.audience.contains(jwtCfg.audience)) JWTPrincipal(cred.payload) else null
            }
            challenge { _, _ ->
                call.respond(HttpStatusCode.Unauthorized, ErrorResponse("Invalid or missing token"))
            }
        }
    }
    install(StatusPages) {
        exception<Throwable> { call, cause ->
            call.application.log.error("Request failed", cause)
            call.respond(HttpStatusCode.InternalServerError, ErrorResponse("Request failed", cause.message))
        }
    }

    routing {
        get("/health") { call.respondText("ok") }
        imdbRoutes(tmdb, rawg)
        cinemaRoutes(tmdb, imax)
        authRoutes(users, jwtCfg)
        mediaRoutes(media)
        extensionRoutes(extensionBundle)
        versionRoutes(releaseManifest)
        downloadRoutes(downloadsDir)
    }
}
