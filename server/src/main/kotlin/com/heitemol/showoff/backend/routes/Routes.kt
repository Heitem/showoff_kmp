package com.heitemol.showoff.backend.routes

import com.heitemol.showoff.backend.client.RawgClient
import com.heitemol.showoff.backend.client.TmdbClient
import com.heitemol.showoff.shared.dto.AnimeCheckResponse
import com.heitemol.showoff.shared.dto.ErrorResponse
import com.heitemol.showoff.shared.dto.HealthResponse
import com.heitemol.showoff.shared.dto.SearchResponse
import com.heitemol.showoff.shared.dto.ServiceInfo
import io.ktor.http.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Route.imdbRoutes(client: TmdbClient, rawg: RawgClient? = null) {
    get("/") {
        call.respond(
            ServiceInfo(
                service = "imdb-scraper-ktor (TMDB-backed)",
                endpoints = listOf(
                    "GET /search?q={query}&type={movie|tv|game}",
                    "GET /title/{ttId|rawg-id}",
                    "GET /movies/{ttId}",
                    "GET /tv/{ttId}",
                    "GET /anime/{ttId}",
                    "GET /cinema/releases?year={year}",
                    "GET /health",
                ),
            )
        )
    }

    get("/health") { call.respond(HealthResponse("ok")) }

    get("/search") {
        val q = call.request.queryParameters["q"]?.takeIf { it.isNotBlank() }
            ?: return@get call.respond(HttpStatusCode.BadRequest, ErrorResponse("Missing q parameter"))
        val type = call.request.queryParameters["type"]
        val results = if (isGameType(type)) {
            rawg?.search(q) ?: emptyList()
        } else {
            client.search(q, type)
        }
        call.respond(SearchResponse(q, results))
    }

    get("/title/{id}") {
        val id = call.parameters["id"]!!
        if (id.startsWith("rawg-")) {
            val gameClient = rawg
                ?: return@get call.respond(
                    HttpStatusCode.ServiceUnavailable,
                    ErrorResponse("Game lookups are not configured (set RAWG_API_KEY)"),
                )
            call.respond(gameClient.getGame(id))
        } else {
            call.respond(client.getTitle(id))
        }
    }
    get("/movies/{id}") { call.respond(client.getTitle(call.parameters["id"]!!)) }
    get("/tv/{id}") { call.respond(client.getTitle(call.parameters["id"]!!)) }

    get("/anime/{id}") {
        val info = client.getTitle(call.parameters["id"]!!)
        if (!info.isAnime) {
            call.respond(
                AnimeCheckResponse(
                    warning = "Title does not match anime heuristic (Animation + Japanese origin)",
                    title = info,
                )
            )
        } else {
            call.respond(info)
        }
    }
}

private fun isGameType(type: String?): Boolean =
    type?.lowercase() in setOf("game", "games", "videogame", "video_game")
