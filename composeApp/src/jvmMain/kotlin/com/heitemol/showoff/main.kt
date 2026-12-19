package com.heitemol.showoff

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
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
import com.heitemol.showoff.update.DesktopUpdateInstaller
import com.heitemol.showoff.update.UpdateCheckHost
import com.jetbrains.JBR
import com.jetbrains.WindowDecorations
import com.jetbrains.WindowDecorations.CustomTitleBar
import io.ktor.client.HttpClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import java.awt.Cursor
import java.awt.MouseInfo
import androidx.compose.ui.awt.ComposeWindow

private val TitleBarHeight = 32.dp

fun main(args: Array<String>) = application {
    ensureWindowsProtocolRegistered()

    val tokenStorage = TokenStorage()

    // Pick up `showoff://add?imdb=tt...` either as the only arg (when invoked
    // via a registered Windows protocol handler) or anywhere in the arg list.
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

    // JBR window decorations let us keep native resize/snap/traffic-lights with a
    // custom title bar. Null on non-JetBrains runtimes — we fall back to a fully
    // custom (undecorated) chrome that draws its own controls.
    val decorations = remember {
        runCatching { if (JBR.isAvailable()) JBR.getWindowDecorations() else null }.getOrNull()
    }
    val useJbr = decorations != null
    val isLinux = remember {
        System.getProperty("os.name").orEmpty().contains("linux", ignoreCase = true)
    }

    val windowState = rememberWindowState(
        placement = WindowPlacement.Floating,
        position = WindowPosition(Alignment.Center),
        size = DpSize(1280.dp, 832.dp),
    )

    Window(
        onCloseRequest = ::exitApplication,
        title = "Show Off",
        icon = painterResource(Res.drawable.logo_mark),
        undecorated = if (useJbr) isLinux else true,
        transparent = !useJbr,
        state = windowState,
    ) {
        val content: @Composable () -> Unit = {
            AppRoot(authRepo, mediaRepo, httpClient, tmdbService, pendingImdbId)
        }

        if (decorations != null) {
            JbrChrome(decorations, window, content)
        } else {
            ManualChrome(
                windowState = windowState,
                window = window,
                onClose = ::exitApplication,
                content = content,
            )
        }
    }
}

@Composable
private fun AppRoot(
    authRepo: AuthRepository,
    mediaRepo: RemoteMediaRepository,
    httpClient: HttpClient,
    tmdbService: TmdbService,
    pendingImdbId: MutableStateFlow<String?>,
) {
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) { authRepo.bootstrap() }

    UpdateCheckHost(
        client = httpClient,
        baseUrl = SERVER_BASE_URL,
        currentVersion = BuildConfig.VERSION,
        installer = remember { DesktopUpdateInstaller() },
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
                            MediaItem(id = 0, title = t, type = type, status = status)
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

/**
 * Native window frame (resize, shadow, Snap Layouts, macOS traffic lights) with a
 * custom title bar supplied through JBR. The app content fills the whole client
 * area; [LocalWindowInsetTop] reserves the title-bar strip so nothing draws under
 * the native controls.
 */
@Composable
private fun JbrChrome(
    decorations: WindowDecorations,
    window: ComposeWindow,
    content: @Composable () -> Unit,
) {
    val titleBar = remember { decorations.createCustomTitleBar() }
    var insets by remember { mutableStateOf(0f to 0f) }

    LaunchedEffect(titleBar) {
        titleBar.height = TitleBarHeight.value
        titleBar.putProperty("controls.dark", true)
        decorations.setCustomTitleBar(window, titleBar)
        insets = titleBar.leftInset to titleBar.rightInset
    }

    Box(modifier = Modifier.fillMaxSize().background(DarkBackground)) {
        CompositionLocalProvider(LocalWindowInsetTop provides TitleBarHeight) {
            content()
        }
        // Draggable strip between the native controls (left/right insets).
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(TitleBarHeight)
                .padding(start = insets.first.dp, end = insets.second.dp)
                .titleBarHitTest(titleBar),
        )
    }
}

/** Reports empty title-bar regions as draggable to JBR. */
private fun Modifier.titleBarHitTest(titleBar: CustomTitleBar): Modifier =
    this.pointerInput(titleBar) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Main)
                event.changes.forEach { change ->
                    if (!change.isConsumed) titleBar.forceHitTest(false)
                }
            }
        }
    }

// ---------------------------------------------------------------------------
// Fallback chrome for non-JBR runtimes: a fully custom undecorated window that
// draws its own traffic lights, drag strip, and resize handles.
// ---------------------------------------------------------------------------

@Composable
private fun ManualChrome(
    windowState: androidx.compose.ui.window.WindowState,
    window: ComposeWindow,
    onClose: () -> Unit,
    content: @Composable () -> Unit,
) {
    val floating = windowState.placement == WindowPlacement.Floating
    val cornerRadius = if (floating) 12.dp else 0.dp
    val shape = RoundedCornerShape(cornerRadius)

    val toggleMaximize = {
        windowState.placement =
            if (windowState.placement == WindowPlacement.Maximized) WindowPlacement.Floating
            else WindowPlacement.Maximized
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(shape)
            .background(DarkBackground)
            .then(if (floating) Modifier.border(1.dp, Hairline, shape) else Modifier),
    ) {
        CompositionLocalProvider(LocalWindowInsetTop provides TitleBarHeight) {
            content()
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(TitleBarHeight)
                .then(if (floating) Modifier.windowDrag(window) else Modifier),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(start = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TrafficLights(
                    onClose = onClose,
                    onMinimize = { windowState.isMinimized = true },
                    onMaximize = toggleMaximize,
                )
            }
        }

        if (floating) {
            ResizeHandles(window)
        }
    }
}

@Composable
private fun TrafficLights(
    onClose: () -> Unit,
    onMinimize: () -> Unit,
    onMaximize: () -> Unit,
) {
    val groupInteraction = remember { MutableInteractionSource() }
    val groupHovered by groupInteraction.collectIsHoveredAsState()
    Row(
        modifier = Modifier.hoverable(groupInteraction),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TrafficLight(TrafficRed, "×", groupHovered, onClose)
        TrafficLight(TrafficYellow, "−", groupHovered, onMinimize)
        TrafficLight(TrafficGreen, "+", groupHovered, onMaximize)
    }
}

@Composable
private fun TrafficLight(
    color: Color,
    glyph: String,
    showGlyph: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(13.dp)
            .clip(CircleShape)
            .background(color)
            .pointerHoverIcon(PointerIcon(Cursor(Cursor.HAND_CURSOR)))
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        val up = waitForUpOrCancellation()
                        up?.consume()
                        if (up != null) onClick()
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (showGlyph) {
            androidx.compose.material3.Text(
                text = glyph,
                color = Color.Black.copy(alpha = 0.55f),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/** Drag the undecorated window by its title strip (non-JBR fallback). */
private fun Modifier.windowDrag(window: ComposeWindow): Modifier = this.pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val down = awaitFirstDown(requireUnconsumed = true)
            val startMouse = MouseInfo.getPointerInfo().location
            val startLoc = window.location
            var dragging = true
            while (dragging) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: continue
                if (!change.pressed) {
                    dragging = false
                } else {
                    val now = MouseInfo.getPointerInfo().location
                    window.setLocation(
                        startLoc.x + (now.x - startMouse.x),
                        startLoc.y + (now.y - startMouse.y),
                    )
                    change.consume()
                }
            }
        }
    }
}

/** Edge & corner drag handles that resize the undecorated window (non-JBR fallback). */
@Composable
private fun BoxScope.ResizeHandles(window: ComposeWindow) {
    val edge = 6.dp
    val corner = 14.dp
    ResizeHandle(window, Modifier.align(Alignment.CenterStart).fillMaxHeight().width(edge),
        Cursor.W_RESIZE_CURSOR, left = true)
    ResizeHandle(window, Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(edge),
        Cursor.E_RESIZE_CURSOR, right = true)
    ResizeHandle(window, Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(edge),
        Cursor.S_RESIZE_CURSOR, bottom = true)
    ResizeHandle(window, Modifier.align(Alignment.BottomStart).size(corner),
        Cursor.SW_RESIZE_CURSOR, left = true, bottom = true)
    ResizeHandle(window, Modifier.align(Alignment.BottomEnd).size(corner),
        Cursor.SE_RESIZE_CURSOR, right = true, bottom = true)
}

@Composable
private fun ResizeHandle(
    window: ComposeWindow,
    modifier: Modifier,
    cursor: Int,
    left: Boolean = false,
    top: Boolean = false,
    right: Boolean = false,
    bottom: Boolean = false,
) {
    Box(
        modifier = modifier
            .pointerHoverIcon(PointerIcon(Cursor(cursor)))
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startMouse = MouseInfo.getPointerInfo().location
                        val start = window.bounds
                        var dragging = true
                        while (dragging) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: continue
                            if (!change.pressed) {
                                dragging = false
                            } else {
                                val now = MouseInfo.getPointerInfo().location
                                val dx = now.x - startMouse.x
                                val dy = now.y - startMouse.y
                                var x = start.x
                                var y = start.y
                                var w = start.width
                                var h = start.height
                                if (left) { x = start.x + dx; w = start.width - dx }
                                if (right) { w = start.width + dx }
                                if (top) { y = start.y + dy; h = start.height - dy }
                                if (bottom) { h = start.height + dy }
                                val minW = 760
                                val minH = 520
                                if (w < minW) {
                                    if (left) x = start.x + (start.width - minW)
                                    w = minW
                                }
                                if (h < minH) {
                                    if (top) y = start.y + (start.height - minH)
                                    h = minH
                                }
                                window.setBounds(x, y, w, h)
                                change.consume()
                            }
                        }
                    }
                }
            },
    )
}
