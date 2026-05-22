package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val ImmersiveDarkColorScheme = darkColorScheme(
    primary = MossyAccent,
    onPrimary = MossyAccentDarkText,
    secondary = ForestSurfaceVariant,
    onSecondary = LightPlumage,
    tertiary = MossyAccent,
    background = ForestDarkBg,
    onBackground = LightPlumage,
    surface = ForestSurface,
    onSurface = LightPlumage,
    surfaceVariant = ForestSurfaceVariant,
    onSurfaceVariant = LightPlumage,
    error = TrackerRed,
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true, // Force Dark Theme for a constant Immersive UI landscape!
    dynamicColor: Boolean = false, // Preserve bespoke branding colors
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = ImmersiveDarkColorScheme,
        typography = Typography,
        content = content
    )
}
