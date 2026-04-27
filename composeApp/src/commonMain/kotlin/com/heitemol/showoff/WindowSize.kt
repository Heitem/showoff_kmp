package com.heitemol.showoff

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class WindowSize(
    val width: Dp,
    val height: Dp,
) {
    val isCompact: Boolean get() = width < 600.dp
    val isMedium: Boolean get() = width in 600.dp..<1000.dp
    val isExpanded: Boolean get() = width >= 1000.dp

    val gridColumns: Int = when {
        width < 600.dp -> 1
        width < 900.dp -> 2
        width < 1300.dp -> 3
        width < 1700.dp -> 4
        else -> 5
    }
}
