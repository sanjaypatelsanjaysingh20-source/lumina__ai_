package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LuminaDarkColorScheme = darkColorScheme(
    primary = LuminaTeal,
    onPrimary = LuminaTealDeep,
    primaryContainer = LuminaTealContainer,
    onPrimaryContainer = LuminaTealOnContainer,
    secondary = LuminaIndigo,
    onSecondary = LuminaIndigoDeep,
    secondaryContainer = LuminaIndigoContainer,
    onSecondaryContainer = LuminaIndigoOnContainer,
    tertiary = LuminaAmber,
    onTertiary = Color(0xFF3E2400),
    tertiaryContainer = LuminaAmberContainer,
    onTertiaryContainer = LuminaAmberOnContainer,
    error = LuminaCoral,
    onError = Color(0xFF4A0D15),
    errorContainer = LuminaCoralContainer,
    onErrorContainer = LuminaCoralOnContainer,
    background = ObsidianBackground,
    onBackground = InkLight,
    surface = ObsidianSurface,
    onSurface = InkLight,
    surfaceVariant = ObsidianSurfaceContainerHigh,
    onSurfaceVariant = InkMuted,
    surfaceContainerLowest = ObsidianSurfaceContainerLowest,
    surfaceContainerLow = ObsidianSurfaceContainerLow,
    surfaceContainer = ObsidianSurfaceContainer,
    surfaceContainerHigh = ObsidianSurfaceContainerHigh,
    surfaceContainerHighest = ObsidianSurfaceContainerHighest,
    outline = OutlineDark,
    outlineVariant = OutlineSubtleDark
)

private val LuminaLightColorScheme = lightColorScheme(
    primary = PaperTealPrimary,
    onPrimary = Color.White,
    primaryContainer = PaperTealContainer,
    onPrimaryContainer = Color(0xFF00201A),
    secondary = PaperIndigoSecondary,
    onSecondary = Color.White,
    secondaryContainer = PaperIndigoContainer,
    onSecondaryContainer = Color(0xFF0B154A),
    tertiary = PaperAmberTertiary,
    onTertiary = Color.White,
    tertiaryContainer = PaperAmberContainer,
    onTertiaryContainer = Color(0xFF311B00),
    background = PaperBackground,
    onBackground = InkDark,
    surface = PaperSurface,
    onSurface = InkDark,
    surfaceVariant = PaperSurfaceHigh,
    onSurfaceVariant = InkDarkMuted,
    surfaceContainerLowest = PaperSurface,
    surfaceContainerLow = PaperSurfaceLow,
    surfaceContainer = PaperSurfaceLow,
    surfaceContainerHigh = PaperSurfaceHigh,
    surfaceContainerHighest = Color(0xFFDCE2EE),
    outline = OutlineLight,
    outlineVariant = OutlineSubtleLight
)

val LuminaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun LuminaTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) LuminaDarkColorScheme else LuminaLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = LuminaTypography,
        shapes = LuminaShapes,
        content = content
    )
}
