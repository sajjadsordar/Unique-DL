package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = BrandCobaltLight,
    onPrimary = Color(0xFF071630),
    primaryContainer = BrandCobaltSoftDark,
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFF34D399),
    onSecondary = Color(0xFF042219),
    secondaryContainer = BrandMintSoftDark,
    onSecondaryContainer = Color(0xFFD1FAE5),
    tertiary = Color(0xFF818CF8),
    onTertiary = Color(0xFF141236),
    background = MatteBgDark,
    onBackground = NeutralTextPrimaryDark,
    surface = MatteSurfaceDark,
    onSurface = NeutralTextPrimaryDark,
    surfaceVariant = MatteSurfaceElevatedDark,
    onSurfaceVariant = NeutralTextSecondaryDark,
    surfaceContainerLow = MatteSurfaceDark,
    surfaceContainer = MatteSurfaceElevatedDark,
    surfaceContainerHigh = Color(0xFF1B2947),
    outline = MatteDividerDark,
    outlineVariant = MatteDividerDark,
    error = Color(0xFFF87171),
    onError = Color(0xFF380909),
    errorContainer = Color(0xFF3A141A),
    onErrorContainer = Color(0xFFFECACA)
)

private val LightColorScheme = lightColorScheme(
    primary = BrandCobalt,
    onPrimary = Color.White,
    primaryContainer = BrandCobaltSoftLight,
    onPrimaryContainer = BrandCobaltDeep,
    secondary = BrandMint,
    onSecondary = Color.White,
    secondaryContainer = BrandMintSoftLight,
    onSecondaryContainer = Color(0xFF065F46),
    tertiary = BrandIndigo,
    onTertiary = Color.White,
    background = PaperBgLight,
    onBackground = NeutralTextPrimaryLight,
    surface = PaperSurfaceLight,
    onSurface = NeutralTextPrimaryLight,
    surfaceVariant = PaperSurfaceElevatedLight,
    onSurfaceVariant = NeutralTextSecondaryLight,
    surfaceContainerLow = PaperSurfaceLight,
    surfaceContainer = PaperSurfaceElevatedLight,
    surfaceContainerHigh = Color(0xFFEAF0F9),
    outline = PaperDividerLight,
    outlineVariant = PaperDividerLight,
    error = ErrorRed,
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D)
)

val StudioShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SRMasterKitTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = StudioShapes,
        content = content
    )
}
