package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LbwDarkColorScheme = darkColorScheme(
    primary = HawkEmerald,
    onPrimary = StadiumVoid,
    primaryContainer = HawkEmeraldContainer,
    onPrimaryContainer = HawkEmerald,
    secondary = TelemetryCyan,
    onSecondary = StadiumVoid,
    secondaryContainer = TelemetryCyanContainer,
    onSecondaryContainer = TelemetryCyan,
    tertiary = UmpireAmber,
    onTertiary = StadiumVoid,
    tertiaryContainer = UmpireAmberContainer,
    onTertiaryContainer = UmpireAmber,
    error = AlertCrimson,
    onError = ChalkWhite,
    errorContainer = AlertCrimsonContainer,
    onErrorContainer = AlertCrimson,
    background = StadiumVoid,
    onBackground = ChalkWhite,
    surface = StadiumSurface,
    onSurface = ChalkWhite,
    surfaceVariant = StadiumSurfaceElevated,
    onSurfaceVariant = ChalkMuted,
    surfaceContainerLowest = StadiumVoid,
    surfaceContainerLow = StadiumPitchDeep,
    surfaceContainer = StadiumSurface,
    surfaceContainerHigh = StadiumSurfaceElevated,
    surfaceContainerHighest = StadiumSurfaceHigh,
    outline = StadiumOutline,
    outlineVariant = StadiumOutlineSoft
)

val LbwShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun LbwHawkTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = LbwDarkColorScheme,
        typography = LbwTypography,
        shapes = LbwShapes,
        content = content
    )
}
