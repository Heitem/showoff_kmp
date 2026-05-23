package com.heitemol.showoff

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Height reserved at the very top of the window for custom desktop chrome
 * (traffic lights + draggable title strip). Provided by the desktop entry point
 * in [Main]; defaults to 0 on platforms that keep their native window decorations
 * (Android, web).
 */
val LocalWindowInsetTop = staticCompositionLocalOf { 0.dp }

/**
 * Top inset that content (the toolbar, the side rail) must stay clear of:
 * the custom desktop chrome height ([LocalWindowInsetTop]) plus the platform
 * status-bar height.
 *
 * - Desktop: status-bar inset is 0, so this is just the custom chrome height.
 * - Android: the app is edge-to-edge, so this is the real status-bar height —
 *   without it, content draws behind the status bar.
 * - Web: both are 0.
 */
val titleBarInset: Dp
    @Composable
    get() = LocalWindowInsetTop.current +
        WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
