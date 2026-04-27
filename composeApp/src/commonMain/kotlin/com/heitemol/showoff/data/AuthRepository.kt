package com.heitemol.showoff.data

import com.heitemol.showoff.network.AuthApi
import com.heitemol.showoff.network.TokenStorage
import com.heitemol.showoff.shared.dto.UserDto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Owns the auth token + current user. Exposes a StateFlow so UI can react to login/logout.
 * Call [bootstrap] once on startup: it reads a cached token and tries `GET /me`; if the
 * token is stale, it's cleared and user stays logged out.
 */
class AuthRepository(
    private val api: AuthApi,
    private val storage: TokenStorage,
) {
    private val _token = MutableStateFlow<String?>(null)
    val token: StateFlow<String?> = _token.asStateFlow()

    private val _user = MutableStateFlow<UserDto?>(null)
    val user: StateFlow<UserDto?> = _user.asStateFlow()

    /** Called by the HttpClient's tokenProvider lambda on every request. */
    fun currentToken(): String? = _token.value

    suspend fun bootstrap() = withContext(Dispatchers.Default) {
        val cached = storage.load() ?: return@withContext
        _token.value = cached
        val fresh = runCatching { api.me() }.getOrNull()
        if (fresh == null) {
            storage.clear()
            _token.value = null
            _user.value = null
        } else {
            _user.value = fresh
        }
    }

    suspend fun register(email: String, password: String): Result<Unit> = withContext(Dispatchers.Default) {
        api.register(email, password).map { resp ->
            storage.save(resp.token)
            _token.value = resp.token
            _user.value = resp.user
        }
    }

    suspend fun login(email: String, password: String): Result<Unit> = withContext(Dispatchers.Default) {
        api.login(email, password).map { resp ->
            storage.save(resp.token)
            _token.value = resp.token
            _user.value = resp.user
        }
    }

    suspend fun logout() = withContext(Dispatchers.Default) {
        storage.clear()
        _token.value = null
        _user.value = null
    }

    /** Fire-and-forget bootstrap from places without a CoroutineScope. */
    fun bootstrapIn(scope: CoroutineScope) {
        scope.launch { bootstrap() }
    }
}
