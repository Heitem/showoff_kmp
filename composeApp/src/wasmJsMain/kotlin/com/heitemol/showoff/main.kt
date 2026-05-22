package com.heitemol.showoff

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import com.heitemol.showoff.data.AuthRepository
import com.heitemol.showoff.data.RemoteMediaRepository
import com.heitemol.showoff.network.AuthApi
import com.heitemol.showoff.network.MediaApi
import com.heitemol.showoff.network.SERVER_BASE_URL
import com.heitemol.showoff.network.TmdbService
import com.heitemol.showoff.network.TokenStorage
import com.heitemol.showoff.network.createHttpClient
import com.heitemol.showoff.shared.model.MediaItem
import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.coroutines.launch

@OptIn(ExperimentalComposeUiApi::class, kotlin.js.ExperimentalWasmJsInterop::class)
fun main() {
    val tokenStorage = TokenStorage()

    var tokenSource: () -> String? = { null }
    val httpClient = createHttpClient { tokenSource() }

    val authApi = AuthApi(httpClient, SERVER_BASE_URL)
    val mediaApi = MediaApi(httpClient, SERVER_BASE_URL)
    val tmdbService = TmdbService(httpClient, SERVER_BASE_URL)

    val authRepo = AuthRepository(authApi, tokenStorage)
    tokenSource = authRepo::currentToken

    val mediaRepo = RemoteMediaRepository(mediaApi)

    ComposeViewport(document.body!!) {
        val scope = rememberCoroutineScope()

        // Web fallback target from the Firefox extension: /?add=tt1375666.
        // Held above the auth gate so it survives a login that happens after the
        // link is opened, then cleared from the address bar once consumed.
        var pendingAdd by remember { mutableStateOf(DeepLink.parseAddQuery(window.location.search)) }

        LaunchedEffect(Unit) { authRepo.bootstrap() }

        val token by authRepo.token.collectAsState()
        if (token == null) {
            LoginScreen(
                onLogin = { email, password -> authRepo.login(email, password) },
                onRegister = { email, password -> authRepo.register(email, password) },
            )
        } else {
            val items by mediaRepo.observeAll().collectAsState(initial = emptyList())
            val user by authRepo.user.collectAsState()
            LaunchedEffect(token) {
                runCatching { mediaRepo.refresh() }
            }
            ShowOffApp(
                items = items,
                currentUserEmail = user?.email,
                onDelete = { scope.launch { mediaRepo.delete(it) } },
                onAdd = { scope.launch { mediaRepo.insert(it) } },
                onEdit = { scope.launch { mediaRepo.update(it) } },
                onImport = { titles, type, status ->
                    scope.launch {
                        mediaRepo.bulkInsert(
                            titles.map { t ->
                                MediaItem(
                                    id = 0,
                                    title = t,
                                    type = type,
                                    status = status
                                )
                            }
                        )
                    }
                },
                onLogout = { scope.launch { authRepo.logout() } },
                tmdbService = tmdbService,
                prefillImdbId = pendingAdd,
                onPrefillConsumed = {
                    pendingAdd = null
                    // Drop ?add=... so a refresh doesn't re-open the dialog.
                    runCatching { window.history.replaceState(null, "", window.location.pathname) }
                },
            )
        }
    }
}
