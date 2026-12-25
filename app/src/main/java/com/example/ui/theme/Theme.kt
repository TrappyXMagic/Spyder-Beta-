package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TrafficSpyderDarkColorScheme = darkColorScheme(
    primary = SpyderCyan,
    onPrimary = SpyderOnBright,
    primaryContainer = SpyderCyanBg,
    onPrimaryContainer = SpyderTextWhite,
    secondary = MonocleGold,
    onSecondary = SpyderOnBright,
    secondaryContainer = SpyderCyanBg,
    onSecondaryContainer = SpyderTextWhite,
    tertiary = SpyderEmerald,
    onTertiary = SpyderOnBright,
    background = SpyderBgCharcoal,
    onBackground = SpyderTextWhite,
    surface = SpyderSurfaceDark,
    onSurface = SpyderTextWhite,
    surfaceVariant = SpyderSurfaceContainer,
    onSurfaceVariant = SpyderTextSecondary,
    surfaceContainerLowest = SpyderBgCharcoal,
    surfaceContainerLow = SpyderSurfaceDark,
    surfaceContainer = SpyderSurfaceContainer,
    surfaceContainerHigh = SpyderSurfaceElevated,
    outline = SpyderSurfaceOutline,
    outlineVariant = SpiderWebLine,
    error = SpyderCrimson,
    onError = SpyderOnCrimson
)

private val TrafficSpyderShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun TrafficSpyderTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = TrafficSpyderDarkColorScheme,
        typography = TrafficSpyderTypography,
        shapes = TrafficSpyderShapes,
        content = content
    )
}
