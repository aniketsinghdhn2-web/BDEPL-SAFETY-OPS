package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = SafetyNavy,
    onPrimary = Color.White,
    primaryContainer = SafetyNavyContainerLight,
    onPrimaryContainer = SafetyNavy,
    secondary = SafetyAmberDark,
    onSecondary = Color.White,
    secondaryContainer = SlateSurfaceAltLight,
    onSecondaryContainer = InkPrimaryLight,
    tertiary = SafetyAmberDark,
    onTertiary = Color.White,
    tertiaryContainer = SafetyAmberContainerLight,
    onTertiaryContainer = SafetyAmberDeep,
    background = SlateCanvasLight,
    onBackground = InkPrimaryLight,
    surface = SlateSurfaceLight,
    onSurface = InkPrimaryLight,
    surfaceVariant = SlateSurfaceAltLight,
    onSurfaceVariant = InkSecondaryLight,
    outline = SlateBorderLight,
    outlineVariant = Color(0xFFE2E8F0),
    error = StatusDangerRedDark,
    onError = Color.White,
    errorContainer = StatusDangerRedBgLight,
    onErrorContainer = Color(0xFF7F1D1D),
)

private val DarkColors = darkColorScheme(
    primary = StatusOpsBlueLight,
    onPrimary = Obsidian950,
    primaryContainer = SafetyNavyContainerDark,
    onPrimaryContainer = Color(0xFFBAE6FD),
    secondary = SafetyAmber,
    onSecondary = Obsidian950,
    secondaryContainer = SlateSurfaceAltDark,
    onSecondaryContainer = InkPrimaryDark,
    tertiary = SafetyAmber,
    onTertiary = Obsidian950,
    tertiaryContainer = SafetyAmberContainerDark,
    onTertiaryContainer = Color(0xFFFDE68A),
    background = SlateCanvasDark,
    onBackground = InkPrimaryDark,
    surface = SlateSurfaceDark,
    onSurface = InkPrimaryDark,
    surfaceVariant = SlateSurfaceAltDark,
    onSurfaceVariant = InkSecondaryDark,
    outline = SlateBorderDark,
    outlineVariant = Color(0xFF1F3145),
    error = StatusDangerRed,
    onError = Obsidian950,
    errorContainer = StatusDangerRedBgDark,
    onErrorContainer = Color(0xFFFECACA),
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp),
)

@Composable
fun BDSafetyOpsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
