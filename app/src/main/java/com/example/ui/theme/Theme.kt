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
    primary = BrandCrimsonGlow,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = BrandCrimsonSoftDark,
    onPrimaryContainer = Color(0xFFFFD6DA),
    secondary = BrandSilver,
    onSecondary = Color(0xFF13151A),
    secondaryContainer = BrandSilverSoftDark,
    onSecondaryContainer = BrandSilverLight,
    tertiary = BrandAmberLight,
    onTertiary = Color(0xFF291A02),
    background = MatteBgDark,
    onBackground = NeutralTextPrimaryDark,
    surface = MatteSurfaceDark,
    onSurface = NeutralTextPrimaryDark,
    surfaceVariant = MatteSurfaceElevatedDark,
    onSurfaceVariant = NeutralTextSecondaryDark,
    surfaceContainerLow = MatteSurfaceDark,
    surfaceContainer = MatteSurfaceElevatedDark,
    surfaceContainerHigh = MatteSurfaceHighDark,
    outline = MatteDividerDark,
    outlineVariant = MatteDividerDark,
    error = Color(0xFFF87171),
    onError = Color(0xFF380909),
    errorContainer = Color(0xFF3A141A),
    onErrorContainer = Color(0xFFFECACA)
)

private val LightColorScheme = lightColorScheme(
    primary = BrandCrimson,
    onPrimary = Color.White,
    primaryContainer = BrandCrimsonSoftLight,
    onPrimaryContainer = BrandCrimsonDeep,
    secondary = BrandSilverDeep,
    onSecondary = Color.White,
    secondaryContainer = BrandSilverSoftLight,
    onSecondaryContainer = Color(0xFF1E293B),
    tertiary = BrandAmber,
    onTertiary = Color.White,
    background = PaperBgLight,
    onBackground = NeutralTextPrimaryLight,
    surface = PaperSurfaceLight,
    onSurface = NeutralTextPrimaryLight,
    surfaceVariant = PaperSurfaceElevatedLight,
    onSurfaceVariant = NeutralTextSecondaryLight,
    surfaceContainerLow = PaperSurfaceLight,
    surfaceContainer = PaperSurfaceElevatedLight,
    surfaceContainerHigh = PaperSurfaceHighLight,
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
    darkTheme: Boolean = true,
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
