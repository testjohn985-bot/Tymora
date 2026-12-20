package com.cadence.tasks.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.cadence.tasks.data.model.ThemeMode

// Stitch "Calm Companion" Light Color Scheme
private val LightColors = lightColorScheme(
    primary = Color(0xFF685688),
    onPrimary = Color(0xFFFEF7FF),
    primaryContainer = Color(0xFFDAC5FE),
    onPrimaryContainer = Color(0xFF4D3D6D),
    secondary = Color(0xFF645B71),
    onSecondary = Color(0xFFFEF7FF),
    secondaryContainer = Color(0xFFE9DEF8),
    onSecondaryContainer = Color(0xFF564E63),
    tertiary = Color(0xFF7D516E),
    onTertiary = Color(0xFFFFF7F8),
    tertiaryContainer = Color(0xFFFFC7E9),
    onTertiaryContainer = Color(0xFF673E59),
    error = Color(0xFFA8364B),
    onError = Color(0xFFFFF7F7),
    errorContainer = Color(0xFFF97386),
    onErrorContainer = Color(0xFF6E0523),
    background = Color(0xFFFEF7FE),
    onBackground = Color(0xFF35313A),
    surface = Color(0xFFFEF7FE),
    onSurface = Color(0xFF35313A),
    surfaceVariant = Color(0xFFE7E0EC),
    onSurfaceVariant = Color(0xFF625D67),
    surfaceDim = Color(0xFFDFD7E3),
    surfaceBright = Color(0xFFFEF7FE),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8F1FA),
    surfaceContainer = Color(0xFFF3EBF5),
    surfaceContainerHigh = Color(0xFFEDE6F0),
    surfaceContainerHighest = Color(0xFFE7E0EC),
    outline = Color(0xFF7E7983),
    outlineVariant = Color(0xFFB6AFBB),
    inverseSurface = Color(0xFF0F0D12),
    inverseOnSurface = Color(0xFFA09BA1),
    inversePrimary = Color(0xFFDAC5FE)
)

// Stitch "Calm Companion" Dark Color Scheme
private val DarkColors = darkColorScheme(
    primary = Color(0xFFD0BFEB),
    onPrimary = Color(0xFF463A5E),
    primaryContainer = Color(0xFF594C71),
    onPrimaryContainer = Color(0xFFEBDDFF),
    secondary = Color(0xFFCDC2DB),
    onSecondary = Color(0xFF443D51),
    secondaryContainer = Color(0xFF3F384C),
    onSecondaryContainer = Color(0xFFC6BBD4),
    tertiary = Color(0xFFFFDCEF),
    onTertiary = Color(0xFF704662),
    tertiaryContainer = Color(0xFFFFC7E9),
    onTertiaryContainer = Color(0xFF673E59),
    error = Color(0xFFF97386),
    onError = Color(0xFF490013),
    errorContainer = Color(0xFF871C34),
    onErrorContainer = Color(0xFFFF97A3),
    background = Color(0xFF0F0D12),
    onBackground = Color(0xFFEAE3EF),
    surface = Color(0xFF0F0D12),
    onSurface = Color(0xFFEAE3EF),
    surfaceVariant = Color(0xFF28242D),
    onSurfaceVariant = Color(0xFFAFA9B4),
    surfaceDim = Color(0xFF0F0D12),
    surfaceBright = Color(0xFF2E2A33),
    surfaceContainerLowest = Color(0xFF08070A),
    surfaceContainerLow = Color(0xFF151218),
    surfaceContainer = Color(0xFF1B181F),
    surfaceContainerHigh = Color(0xFF211E26),
    surfaceContainerHighest = Color(0xFF28242D),
    outline = Color(0xFF79737E),
    outlineVariant = Color(0xFF4A4650),
    inverseSurface = Color(0xFFFEF7FE),
    inverseOnSurface = Color(0xFF575459),
    inversePrimary = Color(0xFF66587F)
)

@Immutable
data class TymoraExtendedColors(
    val isDark: Boolean,
    val catSage: Color,
    val onCatSage: Color,
    val catSky: Color,
    val onCatSky: Color,
    val catPeach: Color,
    val onCatPeach: Color,
    val catAmber: Color,
    val onCatAmber: Color,
    val softDivider: Color,
    val previewScrim: Color
)

private val LightExtendedColors = TymoraExtendedColors(
    isDark = false,
    catSage = Color(0xFFE5EFE8),
    onCatSage = Color(0xFF223929),
    catSky = Color(0xFFE4EDF8),
    onCatSky = Color(0xFF1E334D),
    catPeach = Color(0xFFF7EAE2),
    onCatPeach = Color(0xFF4B2E1E),
    catAmber = Color(0xFFF5EFE0),
    onCatAmber = Color(0xFF443618),
    softDivider = Color(0x33B6AFBB),
    previewScrim = Color(0x990F0D12)
)

private val DarkExtendedColors = TymoraExtendedColors(
    isDark = true,
    catSage = Color(0xFF233328),
    onCatSage = Color(0xFFCFE3D5),
    catSky = Color(0xFF1F2E40),
    onCatSky = Color(0xFFC9DCF2),
    catPeach = Color(0xFF38261E),
    onCatPeach = Color(0xFFF0D5C6),
    catAmber = Color(0xFF342B1A),
    onCatAmber = Color(0xFFEBDFC2),
    softDivider = Color(0x404A4650),
    previewScrim = Color(0xCC08070A)
)

val LocalTymoraColors = staticCompositionLocalOf { LightExtendedColors }

/**
 * Motion tokens aligned with the Tymora Calm Companion design system.
 */
object TymoraMotion {
    const val STATE_CHANGE_MS = 120
    const val SURFACE_ENTER_MS = 240
    const val SURFACE_EXIT_MS = 160
}

/**
 * Layout spacing tokens aligned with the Tymora Calm Companion design system.
 */
object TymoraSpacing {
    val Xs: Dp = 4.dp
    val Sm: Dp = 8.dp
    val Md: Dp = 12.dp
    val Lg: Dp = 16.dp
    val PageMargin: Dp = 20.dp
    val Xl: Dp = 24.dp
    val Section: Dp = 28.dp
    val BottomNavClearance: Dp = 88.dp
}

/**
 * Accessor for extended Stitch design tokens inside any @Composable.
 */
object TymoraTheme {
    val colors: TymoraExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalTymoraColors.current

    /**
     * System monospace style for timestamps, dates, counters, and OCR snippets.
     * Uses tabular-nums feature settings for clean column alignment.
     */
    val monoSmall: TextStyle = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum"
    )
}

// Offline-safe system font families (no internet font loading).
// Swap to bundled Plus Jakarta Sans / Instrument Sans / Spline Sans Mono .ttf files
// in res/font/ if licensed font assets are added later.
private val HeadingFontFamily = FontFamily.SansSerif
private val BodyFontFamily = FontFamily.SansSerif

private val CadenceTypography = Typography(
    displayMedium = TextStyle(
        fontFamily = HeadingFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.4).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = HeadingFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.2).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = HeadingFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.15).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = HeadingFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.1).sp
    ),
    titleLarge = TextStyle(
        fontFamily = HeadingFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.sp
    ),
    titleMedium = TextStyle(
        fontFamily = HeadingFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    bodySmall = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.15.sp
    ),
    labelLarge = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp
    ),
    labelSmall = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.2.sp
    )
)

private val CadenceShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun CadenceTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    useDynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val context = LocalContext.current
    val colorScheme = if (useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        if (darkTheme) DarkColors else LightColors
    }

    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalTymoraColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CadenceTypography,
            shapes = CadenceShapes,
            content = content
        )
    }
}

