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
import com.cadence.tasks.data.model.AppColorTheme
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

// Blue Theme
private val BlueLightColors = lightColorScheme(
    primary = Color(0xFF1D4ED8),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = Color(0xFF475569),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE2E8F0),
    onSecondaryContainer = Color(0xFF1E293B),
    tertiary = Color(0xFF0284C7),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE0F2FE),
    onTertiaryContainer = Color(0xFF0C4A6E),
    error = Color(0xFFB91C1C),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    background = Color(0xFFF6F9FF),
    onBackground = Color(0xFF172033),
    surface = Color(0xFFF6F9FF),
    onSurface = Color(0xFF172033),
    surfaceVariant = Color(0xFFE1E8F5),
    onSurfaceVariant = Color(0xFF4A5872),
    surfaceDim = Color(0xFFD6DFEE),
    surfaceBright = Color(0xFFF6F9FF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F5FD),
    surfaceContainer = Color(0xFFE9F0FA),
    surfaceContainerHigh = Color(0xFFE3EBF6),
    surfaceContainerHighest = Color(0xFFDCE5F2),
    outline = Color(0xFF6B7B99),
    outlineVariant = Color(0xFFB8C5DB),
    inverseSurface = Color(0xFF0F172A),
    inverseOnSurface = Color(0xFFE2E8F0),
    inversePrimary = Color(0xFF93C5FD)
)

private val BlueDarkColors = darkColorScheme(
    primary = Color(0xFF93C5FD),
    onPrimary = Color(0xFF0F295C),
    primaryContainer = Color(0xFF1E3A8A),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFFCBD5E1),
    onSecondary = Color(0xFF283548),
    secondaryContainer = Color(0xFF334155),
    onSecondaryContainer = Color(0xFFE2E8F0),
    tertiary = Color(0xFF7DD3FC),
    onTertiary = Color(0xFF083344),
    tertiaryContainer = Color(0xFF0C4A6E),
    onTertiaryContainer = Color(0xFFE0F2FE),
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
    background = Color(0xFF0B1120),
    onBackground = Color(0xFFE6EDF8),
    surface = Color(0xFF0B1120),
    onSurface = Color(0xFFE6EDF8),
    surfaceVariant = Color(0xFF1E293B),
    onSurfaceVariant = Color(0xFFA6B4CC),
    surfaceDim = Color(0xFF0B1120),
    surfaceBright = Color(0xFF243248),
    surfaceContainerLowest = Color(0xFF060A14),
    surfaceContainerLow = Color(0xFF101829),
    surfaceContainer = Color(0xFF152035),
    surfaceContainerHigh = Color(0xFF1B2740),
    surfaceContainerHighest = Color(0xFF22304D),
    outline = Color(0xFF64748B),
    outlineVariant = Color(0xFF334155),
    inverseSurface = Color(0xFFF1F5F9),
    inverseOnSurface = Color(0xFF1E293B),
    inversePrimary = Color(0xFF1D4ED8)
)

// Green Theme
private val GreenLightColors = lightColorScheme(
    primary = Color(0xFF15803D),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCFCE7),
    onPrimaryContainer = Color(0xFF14532D),
    secondary = Color(0xFF4B6355),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDDEEE3),
    onSecondaryContainer = Color(0xFF1F3829),
    tertiary = Color(0xFF0F766E),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFCCFBF1),
    onTertiaryContainer = Color(0xFF134E4A),
    error = Color(0xFFB91C1C),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    background = Color(0xFFF4FBF6),
    onBackground = Color(0xFF16291D),
    surface = Color(0xFFF4FBF6),
    onSurface = Color(0xFF16291D),
    surfaceVariant = Color(0xFFDCEBE1),
    onSurfaceVariant = Color(0xFF435E4D),
    surfaceDim = Color(0xFFD1E2D7),
    surfaceBright = Color(0xFFF4FBF6),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEDF6F0),
    surfaceContainer = Color(0xFFE6F1EA),
    surfaceContainerHigh = Color(0xFFDFECE3),
    surfaceContainerHighest = Color(0xFFD7E6DC),
    outline = Color(0xFF637E6C),
    outlineVariant = Color(0xFFB2CBB9),
    inverseSurface = Color(0xFF0D1B12),
    inverseOnSurface = Color(0xFFDDEEE3),
    inversePrimary = Color(0xFF86EFAC)
)

private val GreenDarkColors = darkColorScheme(
    primary = Color(0xFF86EFAC),
    onPrimary = Color(0xFF08381B),
    primaryContainer = Color(0xFF14532D),
    onPrimaryContainer = Color(0xFFDCFCE7),
    secondary = Color(0xFFB6D2C0),
    onSecondary = Color(0xFF1F3629),
    secondaryContainer = Color(0xFF284233),
    onSecondaryContainer = Color(0xFFD6EADF),
    tertiary = Color(0xFF5EEAD4),
    onTertiary = Color(0xFF042F2E),
    tertiaryContainer = Color(0xFF115E59),
    onTertiaryContainer = Color(0xFFCCFBF1),
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
    background = Color(0xFF0A140E),
    onBackground = Color(0xFFE1F0E6),
    surface = Color(0xFF0A140E),
    onSurface = Color(0xFFE1F0E6),
    surfaceVariant = Color(0xFF1E2D24),
    onSurfaceVariant = Color(0xFFA2BBA9),
    surfaceDim = Color(0xFF0A140E),
    surfaceBright = Color(0xFF24372B),
    surfaceContainerLowest = Color(0xFF050B07),
    surfaceContainerLow = Color(0xFF0F1B14),
    surfaceContainer = Color(0xFF14221A),
    surfaceContainerHigh = Color(0xFF1A2A20),
    surfaceContainerHighest = Color(0xFF213328),
    outline = Color(0xFF5E7A67),
    outlineVariant = Color(0xFF2E4436),
    inverseSurface = Color(0xFFECFDF3),
    inverseOnSurface = Color(0xFF1A2A20),
    inversePrimary = Color(0xFF15803D)
)

// Purple Theme
private val PurpleLightColors = lightColorScheme(
    primary = Color(0xFF7C3AED),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFEDE9FE),
    onPrimaryContainer = Color(0xFF4C1D95),
    secondary = Color(0xFF6B5B85),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEBE4F7),
    onSecondaryContainer = Color(0xFF392B50),
    tertiary = Color(0xFFA21CAF),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFAE8FF),
    onTertiaryContainer = Color(0xFF701A75),
    error = Color(0xFFB91C1C),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    background = Color(0xFFFAF7FF),
    onBackground = Color(0xFF241A33),
    surface = Color(0xFFFAF7FF),
    onSurface = Color(0xFF241A33),
    surfaceVariant = Color(0xFFECE4F7),
    onSurfaceVariant = Color(0xFF5A4C70),
    surfaceDim = Color(0xFFE2D8F0),
    surfaceBright = Color(0xFFFAF7FF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF5F0FC),
    surfaceContainer = Color(0xFFEFE8F9),
    surfaceContainerHigh = Color(0xFFE9E0F5),
    surfaceContainerHighest = Color(0xFFE3D8F1),
    outline = Color(0xFF7C6D94),
    outlineVariant = Color(0xFFC8BADC),
    inverseSurface = Color(0xFF170F24),
    inverseOnSurface = Color(0xFFEDE9FE),
    inversePrimary = Color(0xFFC4B5FD)
)

private val PurpleDarkColors = darkColorScheme(
    primary = Color(0xFFC4B5FD),
    onPrimary = Color(0xFF2E1065),
    primaryContainer = Color(0xFF5B21B6),
    onPrimaryContainer = Color(0xFFEDE9FE),
    secondary = Color(0xFFCBBFE3),
    onSecondary = Color(0xFF33264B),
    secondaryContainer = Color(0xFF3C2F57),
    onSecondaryContainer = Color(0xFFE9DFFA),
    tertiary = Color(0xFFF0ABFC),
    onTertiary = Color(0xFF4A044E),
    tertiaryContainer = Color(0xFF701A75),
    onTertiaryContainer = Color(0xFFFAE8FF),
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
    background = Color(0xFF110B1C),
    onBackground = Color(0xFFEDE6F7),
    surface = Color(0xFF110B1C),
    onSurface = Color(0xFFEDE6F7),
    surfaceVariant = Color(0xFF2A213B),
    onSurfaceVariant = Color(0xFFB5A6CC),
    surfaceDim = Color(0xFF110B1C),
    surfaceBright = Color(0xFF332847),
    surfaceContainerLowest = Color(0xFF0A0611),
    surfaceContainerLow = Color(0xFF171124),
    surfaceContainer = Color(0xFF1E162E),
    surfaceContainerHigh = Color(0xFF251C38),
    surfaceContainerHighest = Color(0xFF2D2343),
    outline = Color(0xFF776694),
    outlineVariant = Color(0xFF43355E),
    inverseSurface = Color(0xFFF5F3FF),
    inverseOnSurface = Color(0xFF251C38),
    inversePrimary = Color(0xFF7C3AED)
)

// Pink Theme
private val PinkLightColors = lightColorScheme(
    primary = Color(0xFFBE185D),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFCE7F3),
    onPrimaryContainer = Color(0xFF831843),
    secondary = Color(0xFF755264),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF6E3EC),
    onSecondaryContainer = Color(0xFF4A2538),
    tertiary = Color(0xFF9333EA),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF3E8FF),
    onTertiaryContainer = Color(0xFF581C87),
    error = Color(0xFFB91C1C),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    background = Color(0xFFFFF6FA),
    onBackground = Color(0xFF331926),
    surface = Color(0xFFFFF6FA),
    onSurface = Color(0xFF331926),
    surfaceVariant = Color(0xFFF4DFE8),
    onSurfaceVariant = Color(0xFF6B4859),
    surfaceDim = Color(0xFFEBD2DD),
    surfaceBright = Color(0xFFFFF6FA),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFDF0F6),
    surfaceContainer = Color(0xFFF9E8F0),
    surfaceContainerHigh = Color(0xFFF4E0EA),
    surfaceContainerHighest = Color(0xFFEFD7E3),
    outline = Color(0xFF8F667A),
    outlineVariant = Color(0xFFD9B6C7),
    inverseSurface = Color(0xFF240F1A),
    inverseOnSurface = Color(0xFFFCE7F3),
    inversePrimary = Color(0xFFF9A8D4)
)

private val PinkDarkColors = darkColorScheme(
    primary = Color(0xFFF9A8D4),
    onPrimary = Color(0xFF500724),
    primaryContainer = Color(0xFF9D174D),
    onPrimaryContainer = Color(0xFFFCE7F3),
    secondary = Color(0xFFE2BCCE),
    onSecondary = Color(0xFF402131),
    secondaryContainer = Color(0xFF4A283A),
    onSecondaryContainer = Color(0xFFF6D9E8),
    tertiary = Color(0xFFD8B4FE),
    onTertiary = Color(0xFF3B0764),
    tertiaryContainer = Color(0xFF6B21A8),
    onTertiaryContainer = Color(0xFFF3E8FF),
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
    background = Color(0xFF170B12),
    onBackground = Color(0xFFF7E4ED),
    surface = Color(0xFF170B12),
    onSurface = Color(0xFFF7E4ED),
    surfaceVariant = Color(0xFF33202A),
    onSurfaceVariant = Color(0xFFC9A6B7),
    surfaceDim = Color(0xFF170B12),
    surfaceBright = Color(0xFF3D2632),
    surfaceContainerLowest = Color(0xFF0F060B),
    surfaceContainerLow = Color(0xFF1F1118),
    surfaceContainer = Color(0xFF26161F),
    surfaceContainerHigh = Color(0xFF2E1C26),
    surfaceContainerHighest = Color(0xFF37232E),
    outline = Color(0xFF8C6277),
    outlineVariant = Color(0xFF523544),
    inverseSurface = Color(0xFFFFF1F7),
    inverseOnSurface = Color(0xFF2E1C26),
    inversePrimary = Color(0xFFBE185D)
)

// Orange Theme
private val OrangeLightColors = lightColorScheme(
    primary = Color(0xFFC2410C),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFEDD5),
    onPrimaryContainer = Color(0xFF7C2D12),
    secondary = Color(0xFF74584B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF6E6DE),
    onSecondaryContainer = Color(0xFF422C21),
    tertiary = Color(0xFFB45309),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF78350F),
    error = Color(0xFFB91C1C),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    background = Color(0xFFFFF8F3),
    onBackground = Color(0xFF2F1E16),
    surface = Color(0xFFFFF8F3),
    onSurface = Color(0xFF2F1E16),
    surfaceVariant = Color(0xFFF3E4DA),
    onSurfaceVariant = Color(0xFF694F42),
    surfaceDim = Color(0xFFE9D6C9),
    surfaceBright = Color(0xFFFFF8F3),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFCF2EC),
    surfaceContainer = Color(0xFFF8EBE3),
    surfaceContainerHigh = Color(0xFFF2E3DA),
    surfaceContainerHighest = Color(0xFFECDAD0),
    outline = Color(0xFF8C6E5E),
    outlineVariant = Color(0xFFD6BBAE),
    inverseSurface = Color(0xFF21130C),
    inverseOnSurface = Color(0xFFFFEDD5),
    inversePrimary = Color(0xFFFDBA74)
)

private val OrangeDarkColors = darkColorScheme(
    primary = Color(0xFFFDBA74),
    onPrimary = Color(0xFF431407),
    primaryContainer = Color(0xFF9A3412),
    onPrimaryContainer = Color(0xFFFFEDD5),
    secondary = Color(0xFFE0C2B3),
    onSecondary = Color(0xFF3E291F),
    secondaryContainer = Color(0xFF4A3227),
    onSecondaryContainer = Color(0xFFF5DDD1),
    tertiary = Color(0xFFFCD34D),
    onTertiary = Color(0xFF451A03),
    tertiaryContainer = Color(0xFF92400E),
    onTertiaryContainer = Color(0xFFFEF3C7),
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
    background = Color(0xFF160E09),
    onBackground = Color(0xFFF5E6DD),
    surface = Color(0xFF160E09),
    onSurface = Color(0xFFF5E6DD),
    surfaceVariant = Color(0xFF31231B),
    onSurfaceVariant = Color(0xFFC7AA9B),
    surfaceDim = Color(0xFF160E09),
    surfaceBright = Color(0xFF3B2A20),
    surfaceContainerLowest = Color(0xFF0E0805),
    surfaceContainerLow = Color(0xFF1E140E),
    surfaceContainer = Color(0xFF241912),
    surfaceContainerHigh = Color(0xFF2C1F17),
    surfaceContainerHighest = Color(0xFF35261D),
    outline = Color(0xFF8A6B5B),
    outlineVariant = Color(0xFF4F382C),
    inverseSurface = Color(0xFFFFF7ED),
    inverseOnSurface = Color(0xFF2C1F17),
    inversePrimary = Color(0xFFC2410C)
)

// Teal Theme
private val TealLightColors = lightColorScheme(
    primary = Color(0xFF0F766E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCCFBF1),
    onPrimaryContainer = Color(0xFF134E4A),
    secondary = Color(0xFF4A6363),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDBEBEB),
    onSecondaryContainer = Color(0xFF1D3636),
    tertiary = Color(0xFF0369A1),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE0F2FE),
    onTertiaryContainer = Color(0xFF0C4A6E),
    error = Color(0xFFB91C1C),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    background = Color(0xFFF3FBFA),
    onBackground = Color(0xFF142828),
    surface = Color(0xFFF3FBFA),
    onSurface = Color(0xFF142828),
    surfaceVariant = Color(0xFFD9EAE9),
    onSurfaceVariant = Color(0xFF405B5B),
    surfaceDim = Color(0xFFCEE0DF),
    surfaceBright = Color(0xFFF3FBFA),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFECF6F5),
    surfaceContainer = Color(0xFFE4F0EF),
    surfaceContainerHigh = Color(0xFFDCEAE9),
    surfaceContainerHighest = Color(0xFFD4E4E3),
    outline = Color(0xFF5F7C7C),
    outlineVariant = Color(0xFFB0CACA),
    inverseSurface = Color(0xFF0B1919),
    inverseOnSurface = Color(0xFFCCFBF1),
    inversePrimary = Color(0xFF5EEAD4)
)

private val TealDarkColors = darkColorScheme(
    primary = Color(0xFF5EEAD4),
    onPrimary = Color(0xFF042F2E),
    primaryContainer = Color(0xFF115E59),
    onPrimaryContainer = Color(0xFFCCFBF1),
    secondary = Color(0xFFB2D0CF),
    onSecondary = Color(0xFF1B3434),
    secondaryContainer = Color(0xFF244040),
    onSecondaryContainer = Color(0xFFD3EAEA),
    tertiary = Color(0xFF7DD3FC),
    onTertiary = Color(0xFF082F49),
    tertiaryContainer = Color(0xFF075985),
    onTertiaryContainer = Color(0xFFE0F2FE),
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
    background = Color(0xFF091414),
    onBackground = Color(0xFFDFEEED),
    surface = Color(0xFF091414),
    onSurface = Color(0xFFDFEEED),
    surfaceVariant = Color(0xFF1C2D2D),
    onSurfaceVariant = Color(0xFF9FBAB9),
    surfaceDim = Color(0xFF091414),
    surfaceBright = Color(0xFF233737),
    surfaceContainerLowest = Color(0xFF050B0B),
    surfaceContainerLow = Color(0xFF0E1B1B),
    surfaceContainer = Color(0xFF132222),
    surfaceContainerHigh = Color(0xFF192A2A),
    surfaceContainerHighest = Color(0xFF203333),
    outline = Color(0xFF5B7A7A),
    outlineVariant = Color(0xFF2B4343),
    inverseSurface = Color(0xFFF0FDFA),
    inverseOnSurface = Color(0xFF192A2A),
    inversePrimary = Color(0xFF0F766E)
)

// Red Theme
private val RedLightColors = lightColorScheme(
    primary = Color(0xFFB91C1C),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFEE2E2),
    onPrimaryContainer = Color(0xFF7F1D1D),
    secondary = Color(0xFF775656),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF6E3E3),
    onSecondaryContainer = Color(0xFF452424),
    tertiary = Color(0xFFC2410C),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFEDD5),
    onTertiaryContainer = Color(0xFF7C2D12),
    error = Color(0xFF991B1B),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFECACA),
    onErrorContainer = Color(0xFF7F1D1D),
    background = Color(0xFFFFF6F6),
    onBackground = Color(0xFF331818),
    surface = Color(0xFFFFF6F6),
    onSurface = Color(0xFF331818),
    surfaceVariant = Color(0xFFF4DFE0),
    onSurfaceVariant = Color(0xFF6B4848),
    surfaceDim = Color(0xFFEAD2D2),
    surfaceBright = Color(0xFFFFF6F6),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFDF0F0),
    surfaceContainer = Color(0xFFF9E8E8),
    surfaceContainerHigh = Color(0xFFF4DFDF),
    surfaceContainerHighest = Color(0xFFEFD6D6),
    outline = Color(0xFF8F6666),
    outlineVariant = Color(0xFFD9B6B6),
    inverseSurface = Color(0xFF230E0E),
    inverseOnSurface = Color(0xFFFEE2E2),
    inversePrimary = Color(0xFFFCA5A5)
)

private val RedDarkColors = darkColorScheme(
    primary = Color(0xFFFCA5A5),
    onPrimary = Color(0xFF450A0A),
    primaryContainer = Color(0xFF991B1B),
    onPrimaryContainer = Color(0xFFFEE2E2),
    secondary = Color(0xFFE2BEBE),
    onSecondary = Color(0xFF402121),
    secondaryContainer = Color(0xFF4A2828),
    onSecondaryContainer = Color(0xFFF5DADA),
    tertiary = Color(0xFFFDBA74),
    onTertiary = Color(0xFF431407),
    tertiaryContainer = Color(0xFF9A3412),
    onTertiaryContainer = Color(0xFFFFEDD5),
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
    background = Color(0xFF170A0A),
    onBackground = Color(0xFFF6E3E3),
    surface = Color(0xFF170A0A),
    onSurface = Color(0xFFF6E3E3),
    surfaceVariant = Color(0xFF331F1F),
    onSurfaceVariant = Color(0xFFC9A6A6),
    surfaceDim = Color(0xFF170A0A),
    surfaceBright = Color(0xFF3D2525),
    surfaceContainerLowest = Color(0xFF0E0505),
    surfaceContainerLow = Color(0xFF1F1010),
    surfaceContainer = Color(0xFF261515),
    surfaceContainerHigh = Color(0xFF2E1B1B),
    surfaceContainerHighest = Color(0xFF372222),
    outline = Color(0xFF8C6262),
    outlineVariant = Color(0xFF523535),
    inverseSurface = Color(0xFFFEF2F2),
    inverseOnSurface = Color(0xFF2E1B1B),
    inversePrimary = Color(0xFFB91C1C)
)

private fun resolveColorScheme(colorTheme: AppColorTheme, darkTheme: Boolean) = when (colorTheme) {
    AppColorTheme.DEFAULT -> if (darkTheme) DarkColors else LightColors
    AppColorTheme.BLUE -> if (darkTheme) BlueDarkColors else BlueLightColors
    AppColorTheme.GREEN -> if (darkTheme) GreenDarkColors else GreenLightColors
    AppColorTheme.PURPLE -> if (darkTheme) PurpleDarkColors else PurpleLightColors
    AppColorTheme.PINK -> if (darkTheme) PinkDarkColors else PinkLightColors
    AppColorTheme.ORANGE -> if (darkTheme) OrangeDarkColors else OrangeLightColors
    AppColorTheme.TEAL -> if (darkTheme) TealDarkColors else TealLightColors
    AppColorTheme.RED -> if (darkTheme) RedDarkColors else RedLightColors
}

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
    colorTheme: AppColorTheme = AppColorTheme.DEFAULT,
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
        resolveColorScheme(colorTheme, darkTheme)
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

