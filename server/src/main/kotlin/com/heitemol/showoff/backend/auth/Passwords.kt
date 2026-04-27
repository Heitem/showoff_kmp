package com.heitemol.showoff.backend.auth

import at.favre.lib.crypto.bcrypt.BCrypt

object Passwords {
    private const val COST = 12

    fun hash(plain: String): String = BCrypt.withDefaults().hashToString(COST, plain.toCharArray())

    fun verify(plain: String, hash: String): Boolean =
        BCrypt.verifyer().verify(plain.toCharArray(), hash).verified
}
