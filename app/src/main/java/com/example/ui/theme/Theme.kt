package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import com.example.domain.model.ThemeMode

private val SharpCorner = RoundedCornerShape(0.dp)

private val MetroSharpShapes = Shapes(
    extraSmall = SharpCorner,
    small = SharpCorner,
    medium = SharpCorner,
    large = SharpCorner,
    extraLarge = SharpCorner
)

private val Win11RoundedShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

/**
 * Provides whether the launcher is currently rendering in Windows 11 Fluent / Mica mode.
 */
val LocalIsWindows11 = compositionLocalOf { false }

@Composable
fun MetroStartTheme(
    accentColorHex: Long = 0xFF0078D7,
    themeMode: ThemeMode = ThemeMode.DARK,
    windows11Mode: Boolean = false,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.AUTO -> isSystemInDarkTheme()
    }
    val accent = Color(accentColorHex)
    val onAccent = if (accent.luminance() > 0.55f) Color(0xFF111111) else Color.White

    val colorScheme = if (windows11Mode) {
        if (useDark) {
            darkColorScheme(
                primary = accent,
                onPrimary = onAccent,
                primaryContainer = accent.copy(alpha = 0.85f),
                onPrimaryContainer = onAccent,
                secondary = accent,
                onSecondary = onAccent,
                background = Win11DarkMicaBackground,
                onBackground = Win11DarkTextPrimary,
                surface = Win11DarkMicaBackground,
                onSurface = Win11DarkTextPrimary,
                surfaceVariant = Win11DarkChrome,
                onSurfaceVariant = Win11DarkTextSecondary,
                surfaceContainer = Win11DarkCard,
                outline = Win11DarkBorder,
                outlineVariant = Win11DarkBorder
            )
        } else {
            lightColorScheme(
                primary = accent,
                onPrimary = onAccent,
                primaryContainer = accent.copy(alpha = 0.88f),
                onPrimaryContainer = onAccent,
                secondary = accent,
                onSecondary = onAccent,
                background = Win11LightMicaBackground,
                onBackground = Win11LightTextPrimary,
                surface = Win11LightMicaBackground,
                onSurface = Win11LightTextPrimary,
                surfaceVariant = Win11LightChrome,
                onSurfaceVariant = Win11LightTextSecondary,
                surfaceContainer = Win11LightCard,
                outline = Win11LightBorder,
                outlineVariant = Win11LightBorder
            )
        }
    } else if (useDark) {
        darkColorScheme(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = accent.copy(alpha = 0.85f),
            onPrimaryContainer = onAccent,
            secondary = accent,
            onSecondary = onAccent,
            background = MetroPureBlack,
            onBackground = MetroDarkTextPrimary,
            surface = MetroPureBlack,
            onSurface = MetroDarkTextPrimary,
            surfaceVariant = MetroDarkChrome,
            onSurfaceVariant = MetroDarkTextSecondary,
            surfaceContainer = MetroDarkPanel,
            outline = MetroDarkBorder,
            outlineVariant = MetroDarkBorder
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = accent.copy(alpha = 0.88f),
            onPrimaryContainer = onAccent,
            secondary = accent,
            onSecondary = onAccent,
            background = MetroPureWhite,
            onBackground = MetroLightTextPrimary,
            surface = MetroPureWhite,
            onSurface = MetroLightTextPrimary,
            surfaceVariant = MetroLightChrome,
            onSurfaceVariant = MetroLightTextSecondary,
            surfaceContainer = MetroLightPanel,
            outline = MetroLightBorder,
            outlineVariant = MetroLightBorder
        )
    }

    CompositionLocalProvider(LocalIsWindows11 provides windows11Mode) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MetroTypography,
            shapes = if (windows11Mode) Win11RoundedShapes else MetroSharpShapes,
            content = content
        )
    }
}
