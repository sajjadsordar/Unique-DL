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
    primary = UdlRed,
    onPrimary = Color.White,
    primaryContainer = UdlRedContainerDark,
    onPrimaryContainer = Color(0xFFFFD5D5),
    secondary = Color(0xFF60A5FA),
    onSecondary = Color(0xFF0A192F),
    secondaryContainer = Color(0xFF1E293B),
    onSecondaryContainer = Color(0xFFDBEAFE),
    tertiary = EmeraldSuccess,
    onTertiary = Color(0xFF032219),
    background = MatteBgDark,
    onBackground = NeutralTextPrimaryDark,
    surface = MatteSurfaceDark,
    onSurface = NeutralTextPrimaryDark,
    surfaceVariant = MatteSurfaceElevatedDark,
    onSurfaceVariant = NeutralTextSecondaryDark,
    surfaceContainerLow = MatteSurfaceDark,
    surfaceContainer = MatteSurfaceElevatedDark,
    surfaceContainerHigh = Color(0xFF1C202C),
    outline = MatteDividerDark,
    outlineVariant = MatteDividerDark,
    error = ErrorRed,
    onError = Color.White,
    errorContainer = Color(0xFF3B1518),
    onErrorContainer = Color(0xFFFECACA)
)

private val LightColorScheme = lightColorScheme(
    primary = UdlRedDark,
    onPrimary = Color.White,
    primaryContainer = UdlRedContainerLight,
    onPrimaryContainer = Color(0xFF7F1D1D),
    secondary = Color(0xFF2563EB),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDBEAFE),
    onSecondaryContainer = Color(0xFF1E3A8A),
    tertiary = Color(0xFF059669),
    onTertiary = Color.White,
    background = PaperBgLight,
    onBackground = NeutralTextPrimaryLight,
    surface = PaperSurfaceLight,
    onSurface = NeutralTextPrimaryLight,
    surfaceVariant = PaperSurfaceElevatedLight,
    onSurfaceVariant = NeutralTextSecondaryLight,
    surfaceContainerLow = PaperSurfaceLight,
    surfaceContainer = PaperSurfaceElevatedLight,
    surfaceContainerHigh = Color(0xFFE9EDF5),
    outline = PaperDividerLight,
    outlineVariant = PaperDividerLight,
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D)
)

val StudioShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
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
