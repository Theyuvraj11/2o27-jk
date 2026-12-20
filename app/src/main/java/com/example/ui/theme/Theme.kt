package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = GlacierTeal,
    onPrimary = OnGlacierTeal,
    primaryContainer = FrostBlueContainer,
    onPrimaryContainer = OnFrostBlueContainer,
    secondary = CampfireCoral,
    onSecondary = OnCampfireCoral,
    secondaryContainer = PeachGlowContainer,
    onSecondaryContainer = OnPeachGlowContainer,
    tertiary = PineEmerald,
    onTertiary = OnPineEmerald,
    tertiaryContainer = MintSnowContainer,
    onTertiaryContainer = OnMintSnowContainer,
    background = AlpineMist,
    onBackground = OnAlpineInk,
    surface = SnowWhite,
    onSurface = OnAlpineInk,
    surfaceVariant = FrostSurfaceVariant,
    onSurfaceVariant = OnFrostMuted,
    outline = IceOutline,
    outlineVariant = IceOutlineVariant,
    error = AlpineError,
    onError = OnAlpineError,
    errorContainer = AlpineErrorContainer,
    onErrorContainer = OnAlpineErrorContainer,
)

private val DarkColorScheme = darkColorScheme(
    primary = NightGlacierPrimary,
    onPrimary = OnNightGlacier,
    primaryContainer = NightGlacierContainer,
    onPrimaryContainer = OnNightGlacierContainer,
    secondary = NightCoralSecondary,
    onSecondary = OnNightCoral,
    secondaryContainer = NightCoralContainer,
    onSecondaryContainer = OnNightCoralContainer,
    tertiary = NightPineTertiary,
    onTertiary = OnNightPine,
    tertiaryContainer = NightPineContainer,
    onTertiaryContainer = OnNightPineContainer,
    background = NightSummitBg,
    onBackground = OnNightSnow,
    surface = NightCabinSurface,
    onSurface = OnNightSnow,
    surfaceVariant = NightRidgeSurfaceVariant,
    onSurfaceVariant = OnNightMuted,
    outline = NightOutline,
    outlineVariant = NightOutlineVariant,
)

val SquadTripShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun SquadTripTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = SquadTripTypography,
        shapes = SquadTripShapes,
        content = content,
    )
}
