package com.dimple.journal.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import com.dimple.journal.data.ThemeMode

@Composable
fun DimpleTheme(
    mode: Int = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val dark = when (mode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        else -> isSystemInDarkTheme()
    }
    val c = if (dark) DarkDimpleColors else LightDimpleColors

    val scheme = if (dark) {
        darkColorScheme(
            primary = c.coral,
            onPrimary = Color(0xFF1B1109),
            primaryContainer = c.coralSoft,
            onPrimaryContainer = c.ink,
            secondary = c.jade,
            onSecondary = Color(0xFF11190F),
            background = c.paper,
            onBackground = c.ink,
            surface = c.paperRaised,
            onSurface = c.ink,
            surfaceVariant = c.paperRaised,
            onSurfaceVariant = c.inkSoft,
            outline = c.hairline,
            error = Color(0xFFE88C7D),
        )
    } else {
        lightColorScheme(
            primary = c.coral,
            onPrimary = Color(0xFFFFF8F1),
            primaryContainer = c.coralSoft,
            onPrimaryContainer = c.ink,
            secondary = c.jade,
            onSecondary = Color(0xFFF7F3E9),
            background = c.paper,
            onBackground = c.ink,
            surface = c.paperRaised,
            onSurface = c.ink,
            surfaceVariant = c.paperRaised,
            onSurfaceVariant = c.inkSoft,
            outline = c.hairline,
            error = Color(0xFF9F3A2B),
        )
    }

    CompositionLocalProvider(LocalDimpleColors provides c) {
        MaterialTheme(
            colorScheme = scheme,
            typography = DimpleTypography,
            content = content,
        )
    }
}
