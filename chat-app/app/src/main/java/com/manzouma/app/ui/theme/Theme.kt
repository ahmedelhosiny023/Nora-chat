package com.manzouma.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ManzumaLightScheme = lightColorScheme(
    primary = GlowSoftViolet,
    onPrimary = Color.White,
    secondary = GlowIndigo,
    onSecondary = Color.White,
    tertiary = StatusInProgress,
    background = ObsidianBase,
    onBackground = TextPrimary,
    surface = ObsidianSolidPanel,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = TextSecondary,
    outline = ObsidianBorder
)

val ManzumaShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun ManzumaTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ManzumaLightScheme,
        typography = ManzumaTypography,
        shapes = ManzumaShapes,
        content = content
    )
}
