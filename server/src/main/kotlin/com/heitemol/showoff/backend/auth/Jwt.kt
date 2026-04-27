package com.heitemol.showoff.backend.auth

import com.auth0.jwt.JWT
import com.auth0.jwt.JWTVerifier
import com.auth0.jwt.algorithms.Algorithm
import java.util.Date

data class JwtConfig(
    val secret: String,
    val issuer: String,
    val audience: String,
    val realm: String,
    val expiryDays: Long,
) {
    private val algorithm = Algorithm.HMAC256(secret)
    val verifier: JWTVerifier = JWT.require(algorithm)
        .withIssuer(issuer)
        .withAudience(audience)
        .build()

    fun issue(userId: Long, email: String): String = JWT.create()
        .withIssuer(issuer)
        .withAudience(audience)
        .withSubject(email)
        .withClaim("uid", userId)
        .withIssuedAt(Date())
        .withExpiresAt(Date(System.currentTimeMillis() + expiryDays * 24 * 60 * 60 * 1000))
        .sign(algorithm)
}

const val UID_CLAIM = "uid"
