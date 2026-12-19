package com.heitemol.showoff.backend.routes

import com.heitemol.showoff.backend.client.ImaxClient
import com.heitemol.showoff.backend.client.TmdbClient
import com.heitemol.showoff.shared.dto.YearReleasesResponse
import io.ktor.server.response.*
import io.ktor.server.routing.*
import java.time.LocalDate
import java.time.ZoneId

fun Route.cinemaRoutes(tmdb: TmdbClient, imax: ImaxClient) {
    // Movies released in ?year= (defaults to the current year), with IMAX releases flagged.
    get("/cinema/releases") {
        val today = LocalDate.now(ZoneId.of("Africa/Casablanca"))
        val year = call.request.queryParameters["year"]?.toIntOrNull() ?: today.year
        call.respond(YearReleasesResponse(year = year, movies = tmdb.moviesOfYear(year, today, imax.releases(year))))
    }
}