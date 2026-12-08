package com.pingbox.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val PingBoxColorScheme = darkColorScheme(
    primary = PingBoxColors.AmberAccent,
    onPrimary = PingBoxColors.AmberOnAccent,
    primaryContainer = PingBoxColors.AmberTint,
    onPrimaryContainer = PingBoxColors.AmberAccent,
    secondary = PingBoxColors.TextSecondary,
    onSecondary = PingBoxColors.InkDeepest,
    secondaryContainer = PingBoxColors.InkRaised,
    onSecondaryContainer = PingBoxColors.TextPrimary,
    background = PingBoxColors.InkBackground,
    onBackground = PingBoxColors.TextPrimary,
    surface = PingBoxColors.InkCard,
    onSurface = PingBoxColors.TextPrimary,
    surfaceVariant = PingBoxColors.InkRaised,
    onSurfaceVariant = PingBoxColors.TextSecondary,
    outline = PingBoxColors.InkHairline,
    outlineVariant = PingBoxColors.InkHairlineStrong,
    error = PingBoxColors.Negative,
    onError = PingBoxColors.TextPrimary,
    errorContainer = PingBoxColors.NegativeTint,
    onErrorContainer = PingBoxColors.Negative
)

@Composable
fun PingBoxTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = PingBoxColorScheme,
        typography = PingBoxTypography,
        content = content
    )
}
