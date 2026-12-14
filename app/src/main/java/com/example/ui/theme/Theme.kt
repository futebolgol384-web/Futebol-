package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

private val VnxDarkColorScheme = darkColorScheme(
    primary = ElectricLime,
    onPrimary = StadiumObsidian,
    primaryContainer = ElectricLimeDark,
    onPrimaryContainer = StadiumObsidian,
    secondary = BroadcastCyan,
    onSecondary = StadiumObsidian,
    secondaryContainer = StadiumElevated,
    onSecondaryContainer = TextPrimary,
    tertiary = BroadcastGold,
    onTertiary = StadiumObsidian,
    background = StadiumObsidian,
    onBackground = TextPrimary,
    surface = StadiumNavy,
    onSurface = TextPrimary,
    surfaceVariant = StadiumCard,
    onSurfaceVariant = TextSecondary,
    outline = StadiumBorder,
    error = BroadcastCrimson,
    onError = TextPrimary
)

val VnxShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun VnxSoccerTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = VnxDarkColorScheme,
        typography = VnxTypography,
        shapes = VnxShapes,
        content = content
    )
}
