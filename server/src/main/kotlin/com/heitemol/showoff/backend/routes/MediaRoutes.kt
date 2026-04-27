package com.heitemol.showoff.backend.routes

import com.heitemol.showoff.backend.auth.UID_CLAIM
import com.heitemol.showoff.backend.db.MediaRepository
import com.heitemol.showoff.shared.dto.ErrorResponse
import com.heitemol.showoff.shared.dto.MediaUpsertRequest
import io.ktor.http.*
import io.ktor.server.auth.*
import io.ktor.server.auth.jwt.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Route.mediaRoutes(media: MediaRepository) {
    authenticate("auth-jwt") {
        route("/media") {
            get {
                val uid = call.uid() ?: return@get call.respond(HttpStatusCode.Unauthorized, ErrorResponse("No token"))
                call.respond(media.listForUser(uid))
            }

            post {
                val uid = call.uid() ?: return@post call.respond(HttpStatusCode.Unauthorized, ErrorResponse("No token"))
                val req = call.receive<MediaUpsertRequest>()
                val created = media.create(uid, req)
                call.respond(HttpStatusCode.Created, created)
            }

            put("{id}") {
                val uid = call.uid() ?: return@put call.respond(HttpStatusCode.Unauthorized, ErrorResponse("No token"))
                val id = call.parameters["id"]?.toLongOrNull()
                    ?: return@put call.respond(HttpStatusCode.BadRequest, ErrorResponse("Bad id"))
                val req = call.receive<MediaUpsertRequest>()
                val updated = media.update(uid, id, req)
                    ?: return@put call.respond(HttpStatusCode.NotFound, ErrorResponse("Not found"))
                call.respond(updated)
            }

            delete("{id}") {
                val uid = call.uid() ?: return@delete call.respond(HttpStatusCode.Unauthorized, ErrorResponse("No token"))
                val id = call.parameters["id"]?.toLongOrNull()
                    ?: return@delete call.respond(HttpStatusCode.BadRequest, ErrorResponse("Bad id"))
                if (!media.delete(uid, id)) {
                    call.respond(HttpStatusCode.NotFound, ErrorResponse("Not found"))
                } else {
                    call.respond(HttpStatusCode.NoContent)
                }
            }
        }
    }
}

private fun io.ktor.server.application.ApplicationCall.uid(): Long? =
    principal<JWTPrincipal>()?.payload?.getClaim(UID_CLAIM)?.asLong()
