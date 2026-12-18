package com.procut.studio.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgObsidian = Color(0xFF0B0F17)
val SurfaceSlate = Color(0xFF131A26)
val SurfaceElevated = Color(0xFF1C2535)
val BorderSubtle = Color(0xFF283347)
val AccentEmerald = Color(0xFF10B981)
val AccentEmeraldDark = Color(0xFF059669)
val AccentGold = Color(0xFFF59E0B)
val AccentRed = Color(0xFFEF4444)
val TextPrimary = Color(0xFFF3F4F6)
val TextMuted = Color(0xFF9CA3AF)

private val ProCutDarkScheme = darkColorScheme(
    primary = AccentEmerald,
    onPrimary = Color(0xFF042016),
    secondary = AccentGold,
    onSecondary = Color(0xFF221600),
    background = BgObsidian,
    onBackground = TextPrimary,
    surface = SurfaceSlate,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextMuted,
    outline = BorderSubtle,
    error = AccentRed
)

@Composable
fun ProCutStudioTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ProCutDarkScheme,
        content = content
    )
}
