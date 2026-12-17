package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val PdgDarkColorScheme = darkColorScheme(
    primary = NitroCoral,
    onPrimary = TextPrimary,
    primaryContainer = NitroCoralDark,
    onPrimaryContainer = TextPrimary,
    secondary = ElectricCyan,
    onSecondary = MidnightAsphalt,
    secondaryContainer = ElevatedCarbon,
    onSecondaryContainer = ElectricCyan,
    tertiary = ChampionshipGold,
    onTertiary = MidnightAsphalt,
    background = MidnightAsphalt,
    onBackground = TextPrimary,
    surface = DeepCarbon,
    onSurface = TextPrimary,
    surfaceVariant = ElevatedCarbon,
    onSurfaceVariant = TextSecondary,
    outline = CardBorderCarbon,
    error = CrimsonAlert,
    onError = TextPrimary
)

val PdgShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PdgTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PdgDarkColorScheme,
        typography = PdgTypography,
        shapes = PdgShapes,
        content = content
    )
}
