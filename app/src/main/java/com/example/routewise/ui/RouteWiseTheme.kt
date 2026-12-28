package com.example.routewise.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.routewise.R

// Keep these roles aligned with docs/DESIGN_SYSTEM.md in both themes.
private val DarkColors = darkColorScheme(
    primary = Color(0xFFF59E0B), onPrimary = Color(0xFF111827),
    primaryContainer = Color(0xFFD97706), onPrimaryContainer = Color(0xFF2C2A23),
    secondary = Color(0xFF06B6D4), onSecondary = Color(0xFF083344),
    secondaryContainer = Color(0xFF164E63), onSecondaryContainer = Color(0xFFCFFAFE),
    tertiary = Color(0xFFFDBA74), onTertiary = Color(0xFF431407),
    tertiaryContainer = Color(0xFF7C2D12), onTertiaryContainer = Color(0xFFFFEDD5),
    error = Color(0xFFFCA5A5), onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D), onErrorContainer = Color(0xFFFEE2E2),
    background = Color(0xFF0C0F14), onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF0C0F14), onSurface = Color(0xFFF8FAFC),
    surfaceDim = Color(0xFF090B0F), surfaceBright = Color(0xFF1D2430),
    surfaceContainerLowest = Color(0xFF090B0F), surfaceContainerLow = Color(0xFF151A22),
    surfaceContainer = Color(0xFF1D2430), surfaceContainerHigh = Color(0xFF232B39),
    surfaceContainerHighest = Color(0xFF2A3342), surfaceVariant = Color(0xFF1D2430),
    onSurfaceVariant = Color(0xFF94A3B8), outline = Color(0xFF64748B), outlineVariant = Color(0xFF2A3342),
    inverseSurface = Color(0xFFF8FAFC), inverseOnSurface = Color(0xFF0C0F14), inversePrimary = Color(0xFFB45309),
)
private val LightColors = lightColorScheme(
    primary = Color(0xFFB45309), onPrimary = Color.White,
    primaryContainer = Color(0xFFFEF3C7), onPrimaryContainer = Color(0xFF78350F),
    secondary = Color(0xFF0E7490), onSecondary = Color.White,
    secondaryContainer = Color(0xFFCFFAFE), onSecondaryContainer = Color(0xFF164E63),
    tertiary = Color(0xFF7F4025), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDBCE), onTertiaryContainer = Color(0xFF552007),
    error = Color(0xFFBA1A1A), onError = Color.White,
    errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF93000A),
    background = Color(0xFFF8FAFC), onBackground = Color(0xFF0C0F14),
    surface = Color(0xFFF8FAFC), onSurface = Color(0xFF0C0F14),
    surfaceDim = Color(0xFFE2E8F0), surfaceBright = Color.White,
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF1F5F9),
    surfaceContainer = Color(0xFFE2E8F0), surfaceContainerHigh = Color(0xFFCBD5E1),
    surfaceContainerHighest = Color(0xFF94A3B8), surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF475569), outline = Color(0xFF64748B), outlineVariant = Color(0xFFCBD5E1),
    inverseSurface = Color(0xFF151A22), inverseOnSurface = Color(0xFFF8FAFC), inversePrimary = Color(0xFFF59E0B),
)
private val Space = FontFamily(Font(R.font.space_grotesk))
private val Inter = FontFamily(Font(R.font.inter))
private val Mono = FontFamily(Font(R.font.ibm_plex_mono))
private val MaterialTypography = Typography()
private val AppTypography = Typography(
    displayLarge = MaterialTypography.displayLarge.copy(fontFamily = Space),
    displayMedium = MaterialTypography.displayMedium.copy(fontFamily = Space),
    displaySmall = MaterialTypography.displaySmall.copy(fontFamily = Space),
    headlineLarge = TextStyle(fontFamily = Space, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontFamily = Space, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = (-0.3).sp),
    headlineSmall = TextStyle(fontFamily = Space, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp, letterSpacing = (-0.2).sp),
    titleLarge = TextStyle(fontFamily = Space, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp, letterSpacing = (-0.1).sp),
    titleMedium = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp, fontFeatureSettings = "tnum"),
    titleSmall = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp, fontFeatureSettings = "tnum"),
    bodyLarge = TextStyle(fontFamily = Inter, fontSize = 15.sp, lineHeight = 22.sp, fontFeatureSettings = "tnum"),
    bodyMedium = TextStyle(fontFamily = Inter, fontSize = 14.sp, lineHeight = 20.sp, fontFeatureSettings = "tnum"),
    bodySmall = TextStyle(fontFamily = Inter, fontSize = 12.sp, lineHeight = 16.sp, fontFeatureSettings = "tnum"),
    labelLarge = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp, fontFeatureSettings = "tnum"),
    labelMedium = MaterialTypography.labelMedium.copy(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
    labelSmall = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.1.sp, fontFeatureSettings = "tnum"),
)
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(20.dp),
)

@Composable
internal fun RouteWiseTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}

// Warning colors are shared across themes for unknown and incomplete data.
internal object RouteWiseWarningColors {
    val container = Color(0xFF451A03)
    val onContainer = Color(0xFFFDE68A)
    val border = Color(0xFFF59E0B)
}

internal val RouteWiseMetroSchematicColor = Color(0xFFEF4444)

internal val RouteWiseMonoSmall = TextStyle(
    fontFamily = Mono,
    fontWeight = FontWeight.SemiBold,
    fontSize = 12.sp,
    lineHeight = 16.sp,
    letterSpacing = 0.1.sp,
    fontFeatureSettings = "tnum",
)

internal val RouteWiseMinimumTouchTarget = 48.dp

internal object RouteWiseSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val section = 32.dp
}
