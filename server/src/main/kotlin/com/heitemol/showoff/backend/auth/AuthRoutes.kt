package com.heitemol.showoff.backend.auth

import com.heitemol.showoff.backend.db.UserRepository
import com.heitemol.showoff.shared.dto.AuthResponse
import com.heitemol.showoff.shared.dto.ErrorResponse
import com.heitemol.showoff.shared.dto.LoginRequest
import com.heitemol.showoff.shared.dto.RegisterRequest
import io.ktor.http.*
import io.ktor.server.auth.*
import io.ktor.server.auth.jwt.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Route.authRoutes(users: UserRepository, jwt: JwtConfig) {
    post("/auth/register") {
        val req = call.receive<RegisterRequest>()
        val email = req.email.trim()
        if (!isValidEmail(email)) {
            call.respond(HttpStatusCode.BadRequest, ErrorResponse("Invalid email"))
            return@post
        }
        if (req.password.length < 8) {
            call.respond(HttpStatusCode.BadRequest, ErrorResponse("Password must be at least 8 characters"))
            return@post
        }
        val hash = Passwords.hash(req.password)
        val user = users.create(email, hash)
            ?: return@post call.respond(HttpStatusCode.Conflict, ErrorResponse("Email already registered"))
        val token = jwt.issue(user.id, user.email)
        call.respond(HttpStatusCode.Created, AuthResponse(token = token, user = user.toDto()))
    }

    post("/auth/login") {
        val req = call.receive<LoginRequest>()
        val user = users.findByEmail(req.email.trim())
        if (user == null || !Passwords.verify(req.password, user.passwordHash)) {
            call.respond(HttpStatusCode.Unauthorized, ErrorResponse("Invalid credentials"))
            return@post
        }
        val token = jwt.issue(user.id, user.email)
        call.respond(AuthResponse(token = token, user = user.toDto()))
    }

    authenticate("auth-jwt") {
        get("/me") {
            val uid = call.principal<JWTPrincipal>()?.payload?.getClaim(UID_CLAIM)?.asLong()
                ?: return@get call.respond(HttpStatusCode.Unauthorized, ErrorResponse("No token"))
            val user = users.findById(uid)
                ?: return@get call.respond(HttpStatusCode.Unauthorized, ErrorResponse("User not found"))
            call.respond(user.toDto())
        }
    }
}

private val emailRegex = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
private fun isValidEmail(s: String) = s.length in 3..255 && emailRegex.matches(s)
