package com.heitemol.showoff.shared.dto

import kotlinx.serialization.Serializable

@Serializable
data class RegisterRequest(val email: String, val password: String)

@Serializable
data class LoginRequest(val email: String, val password: String)

@Serializable
data class UserDto(val id: Long, val email: String, val createdAt: Long)

@Serializable
data class AuthResponse(val token: String, val user: UserDto)
