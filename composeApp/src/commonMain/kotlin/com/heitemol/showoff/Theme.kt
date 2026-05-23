package com.heitemol.showoff

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.heitemol.showoff.shared.model.MediaType
import com.heitemol.showoff.shared.model.WatchStatus

// Background & surface
val DarkBackground = Color(0xFF0D1117)
val DarkSurface = Color(0xFF161B22)
val DarkSurfaceVariant = Color(0xFF21262D)
val DarkSurfaceHigh = Color(0xFF2D333B)

// Primary palette
val PrimaryPurple = Color(0xFF7C3AED)
val PrimaryPurpleLight = Color(0xFF9F67FF)
val SecondaryPink = Color(0xFFEC4899)
val TertiaryCyan = Color(0xFF06B6D4)

// Media type accents
val MovieBlue = Color(0xFF3B82F6)
val SeriesPurple = Color(0xFF8B5CF6)
val AnimePink = Color(0xFFEC4899)
val GameGreen = Color(0xFF22C55E)

// Text
val TextPrimary = Color(0xFFF0F6FC)
val TextSecondary = Color(0xFF8B949E)
val TextTertiary = Color(0xFF6E7681)

// Status colors
val StatusWatching = Color(0xFF3B82F6)
val StatusCompleted = Color(0xFF10B981)
val StatusPlanToWatch = Color(0xFFF59E0B)
val StatusOnHold = Color(0xFFF97316)
val StatusDropped = Color(0xFFEF4444)

// Accents
val RatingGold = Color(0xFFFBBF24)
val Divider = Color(0xFF1F242D)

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
