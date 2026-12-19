package com.heitemol.showoff

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.lifecycleScope
import com.heitemol.showoff.data.AuthRepository
import com.heitemol.showoff.data.RemoteMediaRepository
import com.heitemol.showoff.network.AuthApi
import com.heitemol.showoff.network.MediaApi
import com.heitemol.showoff.network.SERVER_BASE_URL
import com.heitemol.showoff.network.TmdbService
import com.heitemol.showoff.network.TokenStorage
import com.heitemol.showoff.network.createHttpClient
import com.heitemol.showoff.shared.model.MediaItem
import com.heitemol.showoff.update.AndroidUpdateInstaller
import com.heitemol.showoff.update.UpdateCheckHost
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    // Holds the most recent pending imdb id from a showoff:// intent. Composables
    // observe this and trigger the prefilled Add dialog when it goes non-null.
    private val pendingImdbId = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingImdbId.value = DeepLink.parseAddImdbId(intent?.dataString)

        val tokenStorage = TokenStorage(applicationContext)

        // `var` holder so the HttpClient's tokenProvider lambda can reach back into the
        // AuthRepository that we build just below. Kotlin closures capture `var` by
        // reference, so reassigning `tokenSource` after the repo exists breaks the
        // otherwise-circular dependency (HttpClient needs token provider; AuthRepository
        // needs HttpClient via AuthApi).
        var tokenSource: () -> String? = { null }
        val httpClient = createHttpClient { tokenSource() }

        val authApi = AuthApi(httpClient, SERVER_BASE_URL)
        val mediaApi = MediaApi(httpClient, SERVER_BASE_URL)
        val tmdbService = TmdbService(httpClient, SERVER_BASE_URL)

        val authRepo = AuthRepository(authApi, tokenStorage)
        tokenSource = authRepo::currentToken

        val mediaRepo = RemoteMediaRepository(mediaApi)

        // Try to restore a cached token on startup. If the server says it's still
        // valid, the user lands straight on the list; otherwise they see LoginScreen.
        authRepo.bootstrapIn(lifecycleScope)

        // The UI is always dark (see ShowOffTheme), so force the "dark" system-bar
        // style on both bars to keep the icons light/legible regardless of the
        // device's light/dark setting. Bare enableEdgeToEdge() follows the system
        // theme and would render dark, near-invisible icons on our dark toolbar.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        val installer = AndroidUpdateInstaller(this)
        val currentVersion = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
        setContent {
            UpdateCheckHost(
                client = httpClient,
                baseUrl = SERVER_BASE_URL,
                currentVersion = currentVersion,
                installer = installer,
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
                    onDelete = { lifecycleScope.launch { mediaRepo.delete(it) } },
                    onAdd = { lifecycleScope.launch { mediaRepo.insert(it) } },
                    onEdit = { lifecycleScope.launch { mediaRepo.update(it) } },
                    onImport = { titles, type, status ->
                        lifecycleScope.launch {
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
                    onLogout = { lifecycleScope.launch { authRepo.logout() } },
                    tmdbService = tmdbService,
                    prefillImdbId = prefill,
                    onPrefillConsumed = { pendingImdbId.value = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // App was already running; the OS handed us a fresh showoff:// link.
        DeepLink.parseAddImdbId(intent.dataString)?.let { pendingImdbId.value = it }
    }
}
