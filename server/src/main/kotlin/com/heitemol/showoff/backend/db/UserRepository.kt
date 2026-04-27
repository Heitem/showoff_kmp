package com.heitemol.showoff.backend.db

import com.heitemol.showoff.shared.dto.UserDto
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.insertAndGetId
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

class UserRepository {

    fun findByEmail(email: String): UserRow? = transaction {
        Users.selectAll().where { Users.email eq email.lowercase() }
            .limit(1)
            .firstOrNull()
            ?.toUserRow()
    }

    fun findById(id: Long): UserRow? = transaction {
        Users.selectAll().where { Users.id eq id }
            .limit(1)
            .firstOrNull()
            ?.toUserRow()
    }

    /** Returns the created user, or null if the email is already taken. */
    fun create(email: String, passwordHash: String): UserRow? = transaction {
        val normalized = email.lowercase()
        if (Users.selectAll().where { Users.email eq normalized }.limit(1).any()) return@transaction null
        val now = System.currentTimeMillis()
        val id = Users.insertAndGetId {
            it[Users.email] = normalized
            it[Users.passwordHash] = passwordHash
            it[Users.createdAt] = now
        }.value
        UserRow(id = id, email = normalized, passwordHash = passwordHash, createdAt = now)
    }
}

data class UserRow(
    val id: Long,
    val email: String,
    val passwordHash: String,
    val createdAt: Long,
) {
    fun toDto() = UserDto(id = id, email = email, createdAt = createdAt)
}

private fun ResultRow.toUserRow() = UserRow(
    id = this[Users.id].value,
    email = this[Users.email],
    passwordHash = this[Users.passwordHash],
    createdAt = this[Users.createdAt],
)
