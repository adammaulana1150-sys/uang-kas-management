package com.personal.uangkasmanagement.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = DarkGreenPrimary,
    onPrimary = DarkGreenOnPrimary,
    primaryContainer = DarkGreenContainer,
    onPrimaryContainer = DarkGreenOnContainer,
    secondary = DarkGoldAccent,
    secondaryContainer = DarkGoldContainer,
    onSecondaryContainer = DarkGoldOnContainer
)

private val LightColorScheme = lightColorScheme(
    primary = DeepGreenPrimary,
    onPrimary = DeepGreenOnPrimary,
    primaryContainer = DeepGreenContainer,
    onPrimaryContainer = DeepGreenOnContainer,
    secondary = WarmGoldAccent,
    secondaryContainer = WarmGoldContainer,
    onSecondaryContainer = WarmGoldOnContainer,
    background = OffWhiteBackground,
    surface = OffWhiteSurface
)

@Composable
fun UangKasManagementTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}