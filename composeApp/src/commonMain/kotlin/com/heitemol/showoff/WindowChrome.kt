package com.heitemol.showoff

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

/** Convenience accessor that reads as a plain value at call sites. */
val titleBarInset: Dp
    @androidx.compose.runtime.Composable
    @androidx.compose.runtime.ReadOnlyComposable
    get() = LocalWindowInsetTop.current
