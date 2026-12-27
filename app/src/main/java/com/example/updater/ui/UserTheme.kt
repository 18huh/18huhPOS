package com.example.updater.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.R

val SpaceGroteskFont = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal),
    Font(R.font.space_grotesk, FontWeight.Medium),
    Font(R.font.space_grotesk, FontWeight.SemiBold),
    Font(R.font.space_grotesk, FontWeight.Bold),
    Font(R.font.space_grotesk, FontWeight.ExtraBold)
)

val PlusJakartaSansFont = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold)
)

val JetBrainsMonoFont = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.SemiBold),
    Font(R.font.jetbrains_mono, FontWeight.Bold)
)

/**
 * Legacy static fallback tokens (dark theme). Prefer [LocalUserGlass.current] or
 * [MaterialTheme.colorScheme] inside Composables so both Light and Dark modes stay sharp.
 */
object UserColors {
    val Obsidian = Color(0xFF060B18)
    val SurfaceDark = Color(0xFF0F182D)
    val SurfaceElevated = Color(0xFF17243F)
    val SurfaceBorder = Color(0xFF283B60)
    val Cyan = Color(0xFF38BDF8)
    val CyanSoft = Color(0xFF0C2D47)
    val Emerald = Color(0xFF10B981)
    val EmeraldSoft = Color(0xFF0A3026)
    val Amber = Color(0xFFF59E0B)
    val AmberSoft = Color(0xFF382609)
    val Coral = Color(0xFFFB7185)
    val CoralSoft = Color(0xFF3D1523)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextMuted = Color(0xFF94A3B8)
}

@Immutable
data class GlassPalette(
    val isDark: Boolean,
    val bgBase: Color,
    val meshOrbA: Color,
    val meshOrbB: Color,
    val meshOrbC: Color,
    val cardTop: Color,
    val cardBottom: Color,
    val cardElevated: Color,
    val barSurface: Color,
    val borderHighlight: Color,
    val borderSubtle: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val accentSoft: Color,
    val success: Color,
    val successSoft: Color,
    val warning: Color,
    val warningSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    val info: Color,
    val infoSoft: Color,
    val codeBg: Color
)

val UserDarkGlassPalette = GlassPalette(
    isDark = true,
    bgBase = Color(0xFF060B18),
    meshOrbA = Color(0xFF0EA5E9).copy(alpha = 0.24f),
    meshOrbB = Color(0xFF6366F1).copy(alpha = 0.22f),
    meshOrbC = Color(0xFF14B8A6).copy(alpha = 0.14f),
    cardTop = Color(0xCC16233D),
    cardBottom = Color(0xB80E1729),
    cardElevated = Color(0xD61B2A48),
    barSurface = Color(0xE60A1224),
    borderHighlight = Color(0x47FFFFFF),
    borderSubtle = Color(0x1EFFFFFF),
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFFCBD5E1),
    textMuted = Color(0xFF94A3B8),
    accent = Color(0xFF38BDF8),
    accentSoft = Color(0x330EA5E9),
    success = Color(0xFF34D399),
    successSoft = Color(0x3310B981),
    warning = Color(0xFFFBBF24),
    warningSoft = Color(0x33F59E0B),
    danger = Color(0xFFFB7185),
    dangerSoft = Color(0x33F43F5E),
    info = Color(0xFF818CF8),
    infoSoft = Color(0x336366F1),
    codeBg = Color(0xCC060B18)
)

val UserLightGlassPalette = GlassPalette(
    isDark = false,
    bgBase = Color(0xFFECF3FC),
    meshOrbA = Color(0xFF38BDF8).copy(alpha = 0.26f),
    meshOrbB = Color(0xFF818CF8).copy(alpha = 0.22f),
    meshOrbC = Color(0xFF2DD4BF).copy(alpha = 0.18f),
    cardTop = Color(0xDBFFFFFF),
    cardBottom = Color(0xBFFFFFFF),
    cardElevated = Color(0xECFFFFFF),
    barSurface = Color(0xEBEDF4FC),
    borderHighlight = Color(0xFAFFFFFF),
    borderSubtle = Color(0x2B0F172A),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF334155),
    textMuted = Color(0xFF475569),
    accent = Color(0xFF0284C7),
    accentSoft = Color(0x240284C7),
    success = Color(0xFF059669),
    successSoft = Color(0x22059669),
    warning = Color(0xFFB45309),
    warningSoft = Color(0x24D97706),
    danger = Color(0xFFBE123C),
    dangerSoft = Color(0x22E11D48),
    info = Color(0xFF4F46E5),
    infoSoft = Color(0x224F46E5),
    codeBg = Color(0xE6E2E8F0)
)

val LocalUserGlass = staticCompositionLocalOf { UserDarkGlassPalette }

private val UserDarkColorScheme = darkColorScheme(
    primary = Color(0xFF38BDF8),
    onPrimary = Color(0xFF041D2D),
    primaryContainer = Color(0xFF0C2D47),
    onPrimaryContainer = Color(0xFFBAE6FD),
    secondary = Color(0xFF34D399),
    onSecondary = Color(0xFF032117),
    secondaryContainer = Color(0xFF0A3026),
    onSecondaryContainer = Color(0xFFA7F3D0),
    tertiary = Color(0xFFFBBF24),
    onTertiary = Color(0xFF261800),
    tertiaryContainer = Color(0xFF382609),
    onTertiaryContainer = Color(0xFFFDE68A),
    background = Color(0xFF060B18),
    onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF0F182D),
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF17243F),
    onSurfaceVariant = Color(0xFFCBD5E1),
    outline = Color(0xFF283B60),
    error = Color(0xFFFB7185),
    onError = Color(0xFF2C0610),
    errorContainer = Color(0xFF3D1523),
    onErrorContainer = Color(0xFFFECDD3)
)

private val UserLightColorScheme = lightColorScheme(
    primary = Color(0xFF0284C7),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF0C4A6E),
    secondary = Color(0xFF059669),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD1FAE5),
    onSecondaryContainer = Color(0xFF064E3B),
    tertiary = Color(0xFFB45309),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF78350F),
    background = Color(0xFFECF3FC),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF334155),
    outline = Color(0xFF94A3B8),
    error = Color(0xFFBE123C),
    onError = Color.White,
    errorContainer = Color(0xFFFFE4E6),
    onErrorContainer = Color(0xFF881337)
)

private val UserTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = SpaceGroteskFont,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.6).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = SpaceGroteskFont,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 27.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontFamily = SpaceGroteskFont,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaSansFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaSansFont,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = PlusJakartaSansFont,
        fontSize = 12.sp,
        lineHeight = 17.sp
    ),
    labelMedium = TextStyle(
        fontFamily = PlusJakartaSansFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        letterSpacing = 0.3.sp
    ),
    labelSmall = TextStyle(
        fontFamily = SpaceGroteskFont,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        letterSpacing = 0.9.sp
    )
)

private val UserShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun PowerOsUserTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) UserDarkGlassPalette else UserLightGlassPalette
    val colorScheme = if (darkTheme) UserDarkColorScheme else UserLightColorScheme

    CompositionLocalProvider(LocalUserGlass provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = UserTypography,
            shapes = UserShapes,
            content = content
        )
    }
}
