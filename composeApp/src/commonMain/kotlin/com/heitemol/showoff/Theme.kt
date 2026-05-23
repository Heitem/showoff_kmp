package com.heitemol.showoff

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.heitemol.showoff.shared.model.MediaType
import com.heitemol.showoff.shared.model.WatchStatus

// ---------------------------------------------------------------------------
// macOS-style neutral dark palette. Surfaces are true grays (no blue tint) so
// the app reads like a native desktop window; the purple brand is reserved for
// accents, primary actions, and selection.
// ---------------------------------------------------------------------------

// Background & surfaces
val DarkBackground = Color(0xFF1E1E20)      // content area
val DarkSurface = Color(0xFF2A2A2D)         // cards / panels
val DarkSurfaceVariant = Color(0xFF323236)  // inputs / chips / inset fills
val DarkSurfaceHigh = Color(0xFF3A3A40)     // borders / slider tracks

// Desktop chrome materials
val SidebarBg = Color(0xFF252528)           // source-list sidebar
val ToolbarBg = Color(0xFF2D2D31)           // unified toolbar / title bar
val ControlTrack = Color(0xFF202023)        // segmented-control trough
val SelectionFill = Color(0x14FFFFFF)       // neutral selected/hover fill
val HoverFill = Color(0x0DFFFFFF)
val Hairline = Color(0x14FFFFFF)            // subtle separators

// Primary palette
val PrimaryPurple = Color(0xFF8B5CF6)
val PrimaryPurpleLight = Color(0xFFB794FF)
val SecondaryPink = Color(0xFFEC4899)
val TertiaryCyan = Color(0xFF22C7DE)

// Media type accents
val MovieBlue = Color(0xFF4B9BFF)
val SeriesPurple = Color(0xFFB07CFF)
val AnimePink = Color(0xFFFF6FB5)
val GameGreen = Color(0xFF34D399)

// Text
val TextPrimary = Color(0xFFECECEE)
val TextSecondary = Color(0xFF9C9CA3)
val TextTertiary = Color(0xFF6E6E76)

// Status colors
val StatusWatching = Color(0xFF4B9BFF)
val StatusCompleted = Color(0xFF34D399)
val StatusPlanToWatch = Color(0xFFFBBF24)
val StatusOnHold = Color(0xFFFB923C)
val StatusDropped = Color(0xFFF87171)

// Accents
val RatingGold = Color(0xFFFBBF24)
val Divider = Color(0xFF333338)

// Traffic-light window controls (standard macOS hues)
val TrafficRed = Color(0xFFFF5F57)
val TrafficYellow = Color(0xFFFEBC2E)
val TrafficGreen = Color(0xFF28C840)

val MediaType.color: Color
    get() = when (this) {
        MediaType.MOVIE -> MovieBlue
        MediaType.TV_SERIES -> SeriesPurple
        MediaType.ANIME -> AnimePink
        MediaType.GAME -> GameGreen
    }

val WatchStatus.color: Color
    get() = when (this) {
        WatchStatus.WATCHING -> StatusWatching
        WatchStatus.COMPLETED -> StatusCompleted
        WatchStatus.PLAN_TO_WATCH -> StatusPlanToWatch
        WatchStatus.ON_HOLD -> StatusOnHold
        WatchStatus.DROPPED -> StatusDropped
    }

private val ShowOffDarkColorScheme = darkColorScheme(
    primary = PrimaryPurple,
    onPrimary = Color.White,
    primaryContainer = PrimaryPurple.copy(alpha = 0.2f),
    onPrimaryContainer = PrimaryPurpleLight,
    secondary = SecondaryPink,
    onSecondary = Color.White,
    tertiary = TertiaryCyan,
    onTertiary = Color.White,
    background = DarkBackground,
    onBackground = TextPrimary,
    surface = DarkSurface,
    onSurface = TextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    outline = DarkSurfaceHigh,
    outlineVariant = DarkSurfaceVariant,
)

@Composable
fun ShowOffTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ShowOffDarkColorScheme,
        content = content
    )
}
