package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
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

@Composable
fun MetroStartTheme(
    accentColorHex: Long = 0xFF0078D7,
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.AUTO -> isSystemInDarkTheme()
    }
    val accent = Color(accentColorHex)
    val onAccent = if (accent.luminance() > 0.55f) Color(0xFF111111) else Color.White

    val colorScheme = if (useDark) {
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

    MaterialTheme(
        colorScheme = colorScheme,
        typography = MetroTypography,
        shapes = MetroSharpShapes,
        content = content
    )
}
