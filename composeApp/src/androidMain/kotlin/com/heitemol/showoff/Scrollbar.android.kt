package com.heitemol.showoff

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
actual fun DesktopVerticalScrollbar(state: ScrollState, modifier: Modifier) = Unit

@Composable
actual fun DesktopVerticalScrollbar(state: LazyListState, modifier: Modifier) = Unit

@Composable
actual fun DesktopVerticalScrollbar(state: LazyGridState, modifier: Modifier) = Unit

@Composable
actual fun DesktopHorizontalScrollbar(state: ScrollState, modifier: Modifier) = Unit

@Composable
actual fun DesktopHorizontalScrollbar(state: LazyListState, modifier: Modifier) = Unit
