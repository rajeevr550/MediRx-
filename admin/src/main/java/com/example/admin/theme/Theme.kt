package com.example.admin.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val SurgicalTeal = Color(0xFF0B5E5B)
private val MintContainer = Color(0xFFD4F1EC)
private val OnMintContainer = Color(0xFF052B29)
private val SlateSecondary = Color(0xFF28556B)
private val SoftSlateContainer = Color(0xFFDCEBF2)
private val OnSoftSlateContainer = Color(0xFF0D2836)
private val ClinicalCoral = Color(0xFFC2532B)
private val WarmCoralContainer = Color(0xFFFFE5DA)
private val OnWarmCoralContainer = Color(0xFF421504)
private val ClinicalCanvas = Color(0xFFF2F6F6)
private val PaperWhite = Color(0xFFFFFFFF)
private val SurfaceLow = Color(0xFFF8FAFA)
private val SurfaceStd = Color(0xFFECF2F2)
private val SurfaceHigh = Color(0xFFE1EAE9)
private val InkCharcoal = Color(0xFF0E1F1F)
private val MutedSlate = Color(0xFF4B6262)
private val HairlineSlate = Color(0xFFCFE0DF)
private val HairlineSubtle = Color(0xFFE2ECEC)
private val ClinicalRed = Color(0xFFBA1A1A)
private val ClinicalRedContainer = Color(0xFFFFDAD6)
private val OnClinicalRedContainer = Color(0xFF410002)

private val DarkTeal = Color(0xFF7AD6CE)
private val OnDarkTeal = Color(0xFF003734)
private val DarkTealContainer = Color(0xFF0D4E4B)
private val OnDarkTealContainer = Color(0xFFB5F2EC)
private val DarkSecondary = Color(0xFF9AC9E0)
private val OnDarkSecondary = Color(0xFF0D2E3E)
private val DarkSecondaryContainer = Color(0xFF1F4557)
private val OnDarkSecondaryContainer = Color(0xFFCBE7F6)
private val DarkTertiary = Color(0xFFFFB599)
private val OnDarkTertiary = Color(0xFF5A1D06)
private val DarkTertiaryContainer = Color(0xFF7D3113)
private val OnDarkTertiaryContainer = Color(0xFFFFDBCE)
private val DarkCanvas = Color(0xFF0D1717)
private val DarkSurface = Color(0xFF132020)
private val DarkSurfaceVariant = Color(0xFF1C2D2D)
private val DarkOnSurface = Color(0xFFE2EDED)
private val DarkOnSurfaceVariant = Color(0xFFA7BEBD)
private val DarkOutline = Color(0xFF3A5252)

private val AdminLightColors = lightColorScheme(
    primary = SurgicalTeal,
    onPrimary = Color.White,
    primaryContainer = MintContainer,
    onPrimaryContainer = OnMintContainer,
    secondary = SlateSecondary,
    onSecondary = Color.White,
    secondaryContainer = SoftSlateContainer,
    onSecondaryContainer = OnSoftSlateContainer,
    tertiary = ClinicalCoral,
    onTertiary = Color.White,
    tertiaryContainer = WarmCoralContainer,
    onTertiaryContainer = OnWarmCoralContainer,
    background = ClinicalCanvas,
    onBackground = InkCharcoal,
    surface = PaperWhite,
    onSurface = InkCharcoal,
    surfaceVariant = SurfaceStd,
    onSurfaceVariant = MutedSlate,
    surfaceContainerLowest = PaperWhite,
    surfaceContainerLow = SurfaceLow,
    surfaceContainer = SurfaceStd,
    surfaceContainerHigh = SurfaceHigh,
    outline = HairlineSlate,
    outlineVariant = HairlineSubtle,
    error = ClinicalRed,
    errorContainer = ClinicalRedContainer,
    onErrorContainer = OnClinicalRedContainer,
)

private val AdminDarkColors = darkColorScheme(
    primary = DarkTeal,
    onPrimary = OnDarkTeal,
    primaryContainer = DarkTealContainer,
    onPrimaryContainer = OnDarkTealContainer,
    secondary = DarkSecondary,
    onSecondary = OnDarkSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = OnDarkSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = OnDarkTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = OnDarkTertiaryContainer,
    background = DarkCanvas,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = DarkCanvas,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutline,
)

private val AdminTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 27.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 19.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.5.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
    ),
)

private val AdminShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun MediRxAdminTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) AdminDarkColors else AdminLightColors,
        typography = AdminTypography,
        shapes = AdminShapes,
        content = content,
    )
}
