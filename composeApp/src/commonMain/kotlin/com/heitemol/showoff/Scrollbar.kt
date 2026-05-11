package com.heitemol.showoff

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Renders a desktop-style vertical scrollbar over a scrollable container. No-op on
 * platforms whose native UI already provides scroll indicators (Android) or
 * delegates to the host (web). Place inside a Box and align as needed.
 */
@Composable
expect fun DesktopVerticalScrollbar(state: ScrollState, modifier: Modifier = Modifier)

@Composable
expect fun DesktopVerticalScrollbar(state: LazyListState, modifier: Modifier = Modifier)

@Composable
expect fun DesktopVerticalScrollbar(state: LazyGridState, modifier: Modifier = Modifier)

@Composable
expect fun DesktopHorizontalScrollbar(state: ScrollState, modifier: Modifier = Modifier)

@Composable
expect fun DesktopHorizontalScrollbar(state: LazyListState, modifier: Modifier = Modifier)
