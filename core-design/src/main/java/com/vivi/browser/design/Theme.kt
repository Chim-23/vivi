package com.vivi.browser.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = ViviPrimary,
    onPrimary = Color.White,
    primaryContainer = ViviPrimaryContainer,
    onPrimaryContainer = ViviOnPrimaryContainer,
    background = ViviPaper,
    onBackground = ViviInk,
    surface = ViviSurface,
    onSurface = ViviInk,
    surfaceVariant = ViviPrimaryContainer,
    onSurfaceVariant = ViviInkMuted,
    outline = ViviDivider,
    outlineVariant = ViviDivider,
    error = ViviError,
    onError = Color.White,
)

private val DarkColors = darkColorScheme(
    primary = ViviPrimaryDark,
    onPrimary = Color.White,
    primaryContainer = ViviPrimaryContainerDark,
    onPrimaryContainer = ViviOnPrimaryContainerDark,
    background = ViviPaperDark,
    onBackground = ViviInkDark,
    surface = ViviSurfaceDark,
    onSurface = ViviInkDark,
    surfaceVariant = ViviPrimaryContainerDark,
    onSurfaceVariant = ViviInkMutedDark,
    outline = ViviDividerDark,
    outlineVariant = ViviDividerDark,
    error = ViviErrorDark,
    onError = Color(0xFF111827),
)

@Composable
fun ViviTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = ViviShellTypography,
        content = content,
    )
}