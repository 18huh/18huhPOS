package com.poweros.admin.ui

import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.poweros.admin.R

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

object AdminColors {
    val Obsidian = Color(0xFF070B18)
    val SurfaceDark = Color(0xFF10182B)
    val SurfaceElevated = Color(0xFF18243E)
    val SurfaceBorder = Color(0xFF2B3B5F)
    val Indigo = Color(0xFF818CF8)
    val IndigoSoft = Color(0xFF1F264F)
    val Emerald = Color(0xFF34D399)
    val EmeraldSoft = Color(0xFF0C2E25)
    val Amber = Color(0xFFFBBF24)
    val AmberSoft = Color(0xFF36250B)
    val Teal = Color(0xFF2DD4BF)
    val TealSoft = Color(0xFF0C2E2B)
    val Rose = Color(0xFFFB7185)
    val RoseSoft = Color(0xFF3B1522)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextMuted = Color(0xFF94A3B8)
}

@Immutable
data class AdminGlassPalette(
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
    val primary: Color,
    val primarySoft: Color,
    val teal: Color,
    val tealSoft: Color,
    val success: Color,
    val successSoft: Color,
    val warning: Color,
    val warningSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    val codeBg: Color
)

val AdminDarkGlassPalette = AdminGlassPalette(
    isDark = true,
    bgBase = Color(0xFF070B18),
    meshOrbA = Color(0xFF6366F1).copy(alpha = 0.25f),
    meshOrbB = Color(0xFF0EA5E9).copy(alpha = 0.18f),
    meshOrbC = Color(0xFF2DD4BF).copy(alpha = 0.14f),
    cardTop = Color(0xCC17213B),
    cardBottom = Color(0xB80F172A),
    cardElevated = Color(0xD91D2A4A),
    barSurface = Color(0xE80A1021),
    borderHighlight = Color(0x47FFFFFF),
    borderSubtle = Color(0x1EFFFFFF),
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFFCBD5E1),
    textMuted = Color(0xFF94A3B8),
    primary = Color(0xFF818CF8),
    primarySoft = Color(0x336366F1),
    teal = Color(0xFF2DD4BF),
    tealSoft = Color(0x3314B8A6),
    success = Color(0xFF34D399),
    successSoft = Color(0x3310B981),
    warning = Color(0xFFFBBF24),
    warningSoft = Color(0x33F59E0B),
    danger = Color(0xFFFB7185),
    dangerSoft = Color(0x33F43F5E),
    codeBg = Color(0xCC060A16)
)

val AdminLightGlassPalette = AdminGlassPalette(
    isDark = false,
    bgBase = Color(0xFFF0F1FA),
    meshOrbA = Color(0xFF818CF8).copy(alpha = 0.26f),
    meshOrbB = Color(0xFF38BDF8).copy(alpha = 0.20f),
    meshOrbC = Color(0xFF2DD4BF).copy(alpha = 0.16f),
    cardTop = Color(0xE0FFFFFF),
    cardBottom = Color(0xC7FFFFFF),
    cardElevated = Color(0xF0FFFFFF),
    barSurface = Color(0xEEEDEEFA),
    borderHighlight = Color(0xFAFFFFFF),
    borderSubtle = Color(0x2B0F172A),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF334155),
    textMuted = Color(0xFF475569),
    primary = Color(0xFF4F46E5),
    primarySoft = Color(0x224F46E5),
    teal = Color(0xFF0F766E),
    tealSoft = Color(0x200F766E),
    success = Color(0xFF059669),
    successSoft = Color(0x22059669),
    warning = Color(0xFFB45309),
    warningSoft = Color(0x24D97706),
    danger = Color(0xFFBE123C),
    dangerSoft = Color(0x22E11D48),
    codeBg = Color(0xE6E2E8F0)
)

val LocalAdminGlass = staticCompositionLocalOf { AdminDarkGlassPalette }

private val AdminDarkColorScheme = darkColorScheme(
    primary = Color(0xFF818CF8),
    onPrimary = Color(0xFF0B0E26),
    primaryContainer = Color(0xFF1F264F),
    onPrimaryContainer = Color(0xFFC7D2FE),
    secondary = Color(0xFF2DD4BF),
    onSecondary = Color(0xFF04201E),
    secondaryContainer = Color(0xFF0C2E2B),
    onSecondaryContainer = Color(0xFF99F6E4),
    tertiary = Color(0xFFFBBF24),
    onTertiary = Color(0xFF271900),
    tertiaryContainer = Color(0xFF36250B),
    onTertiaryContainer = Color(0xFFFDE68A),
    background = Color(0xFF070B18),
    onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF10182B),
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF18243E),
    onSurfaceVariant = Color(0xFFCBD5E1),
    outline = Color(0xFF2B3B5F),
    error = Color(0xFFFB7185),
    onError = Color(0xFF2B0710),
    errorContainer = Color(0xFF3B1522),
    onErrorContainer = Color(0xFFFECDD3)
)

private val AdminLightColorScheme = lightColorScheme(
    primary = Color(0xFF4F46E5),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E7FF),
    onPrimaryContainer = Color(0xFF312E81),
    secondary = Color(0xFF0F766E),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCFBF1),
    onSecondaryContainer = Color(0xFF134E4A),
    tertiary = Color(0xFFB45309),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF78350F),
    background = Color(0xFFF0F1FA),
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF334155),
    outline = Color(0xFF94A3B8),
    error = Color(0xFFBE123C),
    onError = Color.White,
    errorContainer = Color(0xFFFFE4E6),
    onErrorContainer = Color(0xFF881337)
)

private val AdminTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = SpaceGroteskFont,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.4).sp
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

private val AdminShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun PowerOsAdminTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) AdminDarkGlassPalette else AdminLightGlassPalette
    val colorScheme = if (darkTheme) AdminDarkColorScheme else AdminLightColorScheme

    CompositionLocalProvider(LocalAdminGlass provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AdminTypography,
            shapes = AdminShapes,
            content = content
        )
    }
}
