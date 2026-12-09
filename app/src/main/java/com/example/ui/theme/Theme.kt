package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MediRxLightColorScheme = lightColorScheme(
    primary = SurgicalTeal,
    onPrimary = OnSurgicalTeal,
    primaryContainer = MintContainer,
    onPrimaryContainer = OnMintContainer,
    secondary = SlateTealSecondary,
    onSecondary = OnSlateTealSecondary,
    secondaryContainer = SoftSeafoamContainer,
    onSecondaryContainer = OnSoftSeafoamContainer,
    tertiary = ClinicalCoral,
    onTertiary = OnClinicalCoral,
    tertiaryContainer = WarmCoralContainer,
    onTertiaryContainer = OnWarmCoralContainer,
    background = ClinicalCanvas,
    onBackground = InkCharcoal,
    surface = PaperWhite,
    onSurface = InkCharcoal,
    surfaceVariant = SurfaceContainer,
    onSurfaceVariant = MutedSlate,
    surfaceContainerLowest = PaperWhite,
    surfaceContainerLow = SurfaceContainerLow,
    surfaceContainer = SurfaceContainer,
    surfaceContainerHigh = SurfaceContainerHigh,
    outline = HairlineSlate,
    outlineVariant = HairlineSubtle,
    error = ClinicalRed,
    errorContainer = ClinicalRedContainer,
    onErrorContainer = OnClinicalRedContainer,
)

private val MediRxDarkColorScheme = darkColorScheme(
    primary = TealMintDarkPrimary,
    onPrimary = OnTealMintDarkPrimary,
    primaryContainer = TealDarkContainer,
    onPrimaryContainer = OnTealDarkContainer,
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

val MediRxShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp),
)

@Composable
fun MediRxTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) MediRxDarkColorScheme else MediRxLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = MediRxTypography,
        shapes = MediRxShapes,
        content = content,
    )
}
