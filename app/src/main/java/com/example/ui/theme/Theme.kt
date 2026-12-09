package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AirHubDarkColorScheme = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = ObsidianBg,
    primaryContainer = AccentTealBg,
    onPrimaryContainer = EmeraldOnline,
    secondary = SlateCardElevated,
    onSecondary = TextPrimary,
    secondaryContainer = EmeraldDeepBubble,
    onSecondaryContainer = TextPrimary,
    tertiary = GoldAccent,
    onTertiary = Color(0xFF1C1917),
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = SlateSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlateCard,
    onSurfaceVariant = TextSecondary,
    outline = HairlineBorder,
    error = RoseDecline,
    onError = Color.White,
)

@Composable
fun AirHubLiteTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = AirHubDarkColorScheme,
        typography = Typography,
        content = content,
    )
}
