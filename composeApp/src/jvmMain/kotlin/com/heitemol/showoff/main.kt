package com.heitemol.showoff

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.heitemol.showoff.data.AuthRepository
import com.heitemol.showoff.data.RemoteMediaRepository
import com.heitemol.showoff.network.AuthApi
import com.heitemol.showoff.network.MediaApi
import com.heitemol.showoff.network.SERVER_BASE_URL
import com.heitemol.showoff.network.TmdbService
import com.heitemol.showoff.network.TokenStorage
import com.heitemol.showoff.network.createHttpClient
import com.heitemol.showoff.resources.Res
import com.heitemol.showoff.resources.logo_mark
import com.heitemol.showoff.shared.model.MediaItem
import com.heitemol.showoff.update.UpdateCheckHost
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource

fun main(args: Array<String>) = application {
    ensureWindowsProtocolRegistered()

    val tokenStorage = TokenStorage()

    // Pick up `showoff://add?imdb=tt...` either as the only arg (when invoked
    // via a registered Windows protocol handler) or anywhere in the arg list.
    // When the desktop already has a running instance, the OS still launches a
    // new process with the URI as its arg; single-instancing is left to the
    // packaging step (jpackage) — see browserExtension/firefox/README.md.
    val pendingImdbId = MutableStateFlow(
        args.firstNotNullOfOrNull { DeepLink.parseAddImdbId(it) }
    )

    var tokenSource: () -> String? = { null }
    val httpClient = createHttpClient { tokenSource() }

    val authApi = AuthApi(httpClient, SERVER_BASE_URL)
    val mediaApi = MediaApi(httpClient, SERVER_BASE_URL)
    val tmdbService = TmdbService(httpClient, SERVER_BASE_URL)

    val authRepo = AuthRepository(authApi, tokenStorage)
    tokenSource = authRepo::currentToken

    val mediaRepo = RemoteMediaRepository(mediaApi)

    Window(
        onCloseRequest = ::exitApplication,
        title = "Show Off",
        icon = painterResource(Res.drawable.logo_mark),
        state = rememberWindowState(placement = WindowPlacement.Maximized)
    ) {
        val scope = rememberCoroutineScope()

        LaunchedEffect(Unit) { authRepo.bootstrap() }

        UpdateCheckHost(
            client = httpClient,
            baseUrl = SERVER_BASE_URL,
            currentVersion = BuildConfig.VERSION,
        )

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
            val prefill by pendingImdbId.collectAsState()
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
                prefillImdbId = prefill,
                onPrefillConsumed = { pendingImdbId.value = null },
            )
        }
    }
}
