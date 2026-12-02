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
    primary = BrandAurora,
    onPrimary = Color(0xFF042622),
    primaryContainer = BrandEmeraldSoftDark,
    onPrimaryContainer = Color(0xFFCCFBF1),
    secondary = BrandAmberLight,
    onSecondary = Color(0xFF2B1902),
    secondaryContainer = BrandAmberSoftDark,
    onSecondaryContainer = Color(0xFFFDE68A),
    tertiary = Color(0xFF34D399),
    onTertiary = Color(0xFF032319),
    background = MatteBgDark,
    onBackground = NeutralTextPrimaryDark,
    surface = MatteSurfaceDark,
    onSurface = NeutralTextPrimaryDark,
    surfaceVariant = MatteSurfaceElevatedDark,
    onSurfaceVariant = NeutralTextSecondaryDark,
    surfaceContainerLow = MatteSurfaceDark,
    surfaceContainer = MatteSurfaceElevatedDark,
    surfaceContainerHigh = Color(0xFF1A2C29),
    outline = MatteDividerDark,
    outlineVariant = MatteDividerDark,
    error = Color(0xFFF87171),
    onError = Color(0xFF380909),
    errorContainer = Color(0xFF3A141A),
    onErrorContainer = Color(0xFFFECACA)
)

private val LightColorScheme = lightColorScheme(
    primary = BrandEmerald,
    onPrimary = Color.White,
    primaryContainer = BrandEmeraldSoftLight,
    onPrimaryContainer = BrandEmeraldDeep,
    secondary = BrandAmber,
    onSecondary = Color.White,
    secondaryContainer = BrandAmberSoftLight,
    onSecondaryContainer = Color(0xFF92400E),
    tertiary = BrandMint,
    onTertiary = Color.White,
    background = PaperBgLight,
    onBackground = NeutralTextPrimaryLight,
    surface = PaperSurfaceLight,
    onSurface = NeutralTextPrimaryLight,
    surfaceVariant = PaperSurfaceElevatedLight,
    onSurfaceVariant = NeutralTextSecondaryLight,
    surfaceContainerLow = PaperSurfaceLight,
    surfaceContainer = PaperSurfaceElevatedLight,
    surfaceContainerHigh = Color(0xFFE9F0EC),
    outline = PaperDividerLight,
    outlineVariant = PaperDividerLight,
    error = ErrorRed,
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D)
)

val StudioShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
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
