package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val YatraLightColors = lightColorScheme(
    primary = SaffronPrimary,
    onPrimary = OnSaffron,
    primaryContainer = SaffronContainerLight,
    onPrimaryContainer = OnSaffronContainerLight,
    secondary = PeacockSecondary,
    onSecondary = OnPeacock,
    secondaryContainer = PeacockContainerLight,
    onSecondaryContainer = OnPeacockContainerLight,
    tertiary = MarigoldTertiary,
    onTertiary = Color.White,
    tertiaryContainer = MarigoldContainerLight,
    onTertiaryContainer = OnMarigoldContainerLight,
    background = SandstoneBackground,
    onBackground = InkOnLight,
    surface = SandstoneSurface,
    onSurface = InkOnLight,
    surfaceVariant = SandstoneSurfaceVariant,
    onSurfaceVariant = InkMutedLight,
    outline = OutlineLight,
    error = ErrorCrimson,
    onError = Color.White
)

private val YatraDarkColors = darkColorScheme(
    primary = SaffronDark,
    onPrimary = Color(0xFF3E1200),
    primaryContainer = SaffronContainerDark,
    onPrimaryContainer = OnSaffronContainerDark,
    secondary = PeacockDark,
    onSecondary = Color(0xFF002F2E),
    secondaryContainer = PeacockContainerDark,
    onSecondaryContainer = OnPeacockContainerDark,
    tertiary = MarigoldDark,
    onTertiary = Color(0xFF3E2600),
    tertiaryContainer = MarigoldContainerDark,
    onTertiaryContainer = OnMarigoldContainerDark,
    background = ObsidianBackground,
    onBackground = InkOnDark,
    surface = ObsidianSurface,
    onSurface = InkOnDark,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = InkMutedDark,
    outline = OutlineDark,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

val YatraShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun YatraTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) YatraDarkColors else YatraLightColors
    MaterialTheme(
        colorScheme = colorScheme,
        typography = YatraTypography,
        shapes = YatraShapes,
        content = content
    )
}
