package io.github.khaled97sh.soundstickers.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * Sound Stickers design system (same palette, shapes and type scale as the iOS Theme.swift).
 * No dynamic color: the brand must look the same on every phone. Contrast ratios are in docs/design.md.
 */

/** Spacing scale: use these instead of ad-hoc dp values. */
object Space {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
    /** Minimum touch target (Material: 48 dp). */
    val touch = 48.dp
    val button = 56.dp
}

/** Colors Material3 has no slot for. */
@Immutable
class BrandColors(
    val success: Color, val successContainer: Color,
    val warning: Color, val warningContainer: Color,
    val errorContainer: Color,
    /** Sound badge: ember disc + the icon on it. */
    val badge: Color, val onBadge: Color,
    /** Backdrop behind stickers, and the checkerboard squares for transparent pictures. */
    val tile: Color, val checkerA: Color, val checkerB: Color,
    val outlineStrong: Color,
    /** Main action gradient (amber to ember) and the ink that sits on it. */
    val ctaStart: Color, val ctaEnd: Color, val onCta: Color,
    /** Midnight gradient of the home header (white text on it). */
    val headerStart: Color, val headerEnd: Color,
) {
    val cta: Brush get() = Brush.horizontalGradient(listOf(ctaStart, ctaEnd))
    val header: Brush get() = Brush.linearGradient(listOf(headerStart, headerEnd))
}

private val LightBrand = BrandColors(
    success = Color(0xFF17734F), successContainer = Color(0xFFDDF3E8),
    warning = Color(0xFF6B4A00), warningContainer = Color(0xFFFFF1CC),
    errorContainer = Color(0xFFFCE4E2),
    badge = Color(0xFFC8341F), onBadge = Color(0xFFFFFFFF),
    tile = Color(0xFFFFEBD6), checkerA = Color(0xFFFFF6EC), checkerB = Color(0xFFF3E2CF),
    outlineStrong = Color(0xFF7C7A93),
    ctaStart = Color(0xFFFFB02E), ctaEnd = Color(0xFFFF6B4A), onCta = Color(0xFF2A0F00),
    headerStart = Color(0xFF101B4D), headerEnd = Color(0xFF26409E),
)
private val DarkBrand = BrandColors(
    success = Color(0xFF5FD3A5), successContainer = Color(0xFF12382B),
    warning = Color(0xFFFFD25E), warningContainer = Color(0xFF3F3010),
    errorContainer = Color(0xFF4A1C1A),
    badge = Color(0xFFFF8A5C), onBadge = Color(0xFF2A0F00),
    tile = Color(0xFF1D2757), checkerA = Color(0xFF263168), checkerB = Color(0xFF18204D),
    outlineStrong = Color(0xFF8089C0),
    ctaStart = Color(0xFFFFB02E), ctaEnd = Color(0xFFFF6B4A), onCta = Color(0xFF2A0F00),
    headerStart = Color(0xFF0A1030), headerEnd = Color(0xFF1B2A78),
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF14246B), onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE1E7FF), onPrimaryContainer = Color(0xFF0B1650),
    secondary = Color(0xFFC8341F), onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFDDD2), onSecondaryContainer = Color(0xFF5A1308),
    tertiary = Color(0xFF6B4A00), onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFE3A8), onTertiaryContainer = Color(0xFF2A1B00),
    background = Color(0xFFFFF8F0), onBackground = Color(0xFF141330),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF141330),
    surfaceVariant = Color(0xFFFFEBD6), onSurfaceVariant = Color(0xFF54526E),
    surfaceTint = Color(0xFF14246B),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFFFBF6),
    surfaceContainer = Color(0xFFFFF3E6), surfaceContainerHigh = Color(0xFFFFFFFF),
    surfaceContainerHighest = Color(0xFFFFEBD6),
    outline = Color(0xFF7C7A93), outlineVariant = Color(0xFFE6DDD2),
    error = Color(0xFFB3261E), onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFCE4E2), onErrorContainer = Color(0xFF5C0A07),
    inverseSurface = Color(0xFF1D2757), inverseOnSurface = Color(0xFFF5F3FF), inversePrimary = Color(0xFFFFB84D),
    scrim = Color(0xFF000000),
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFFFFB84D), onPrimary = Color(0xFF2A1700),
    primaryContainer = Color(0xFF26327A), onPrimaryContainer = Color(0xFFDDE4FF),
    secondary = Color(0xFFFF8A5C), onSecondary = Color(0xFF2A0F00),
    secondaryContainer = Color(0xFF6B2A12), onSecondaryContainer = Color(0xFFFFDDD2),
    tertiary = Color(0xFFFFD25E), onTertiary = Color(0xFF2A1B00),
    tertiaryContainer = Color(0xFF5A4000), onTertiaryContainer = Color(0xFFFFE3A8),
    background = Color(0xFF0A1030), onBackground = Color(0xFFF5F3FF),
    surface = Color(0xFF131B45), onSurface = Color(0xFFF5F3FF),
    surfaceVariant = Color(0xFF1D2757), onSurfaceVariant = Color(0xFFB6BBDD),
    surfaceTint = Color(0xFFFFB84D),
    surfaceContainerLowest = Color(0xFF070B24), surfaceContainerLow = Color(0xFF0F1639),
    surfaceContainer = Color(0xFF161F4E), surfaceContainerHigh = Color(0xFF1D2757),
    surfaceContainerHighest = Color(0xFF273268),
    outline = Color(0xFF8089C0), outlineVariant = Color(0xFF2C3768),
    error = Color(0xFFFF8A80), onError = Color(0xFF4A0A06),
    errorContainer = Color(0xFF4A1C1A), onErrorContainer = Color(0xFFFFDAD6),
    inverseSurface = Color(0xFFF5F3FF), inverseOnSurface = Color(0xFF141330), inversePrimary = Color(0xFF14246B),
    scrim = Color(0xFF000000),
)

/** Shape scale: 8 chips and thumbnails, 14 inner tiles, 20 cards and buttons, 28 sheets and dialogs. */
private val BrandShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/*
 * Type: the system font (Roboto for Latin, Noto Naskh/Sans Arabic or the phone's Arabic font for Arabic).
 * Nothing is bundled, so it works offline and with every Arabic script variant the phone supports.
 * Arabic needs more line height than Latin, so line heights are generous (about 1.5x).
 */
private val Family = FontFamily.Default
private fun t(size: Int, line: Int, weight: FontWeight, spacing: Double = 0.0) =
    TextStyle(fontFamily = Family, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, letterSpacing = spacing.sp)

private val BrandType = Typography(
    displaySmall = t(32, 44, FontWeight.Bold),
    headlineMedium = t(28, 40, FontWeight.Bold),
    headlineSmall = t(24, 34, FontWeight.Bold),
    titleLarge = t(22, 32, FontWeight.Bold),
    titleMedium = t(18, 28, FontWeight.SemiBold),
    titleSmall = t(16, 24, FontWeight.SemiBold),
    bodyLarge = t(17, 26, FontWeight.Normal),
    bodyMedium = t(15, 23, FontWeight.Normal),
    bodySmall = t(13, 20, FontWeight.Normal),
    labelLarge = t(16, 24, FontWeight.SemiBold),
    labelMedium = t(14, 20, FontWeight.Medium),
    labelSmall = t(12, 18, FontWeight.Medium),
)

private val LocalBrand = staticCompositionLocalOf { LightBrand }

val MaterialTheme.brand: BrandColors
    @Composable @ReadOnlyComposable get() = LocalBrand.current

@Composable
fun SoundStickersTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val scheme: ColorScheme = if (dark) DarkScheme else LightScheme
    CompositionLocalProvider(LocalBrand provides if (dark) DarkBrand else LightBrand) {
        MaterialTheme(colorScheme = scheme, typography = BrandType, shapes = BrandShapes, content = content)
    }
}
