package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val Vault24GBColorScheme = darkColorScheme(
    primary = CobaltBlue,
    onPrimary = TextPrimary,
    primaryContainer = DeepRoyalBlue,
    onPrimaryContainer = ElectricCyan,
    secondary = ElectricCyan,
    onSecondary = ObsidianBlack,
    secondaryContainer = ElevatedNavy,
    onSecondaryContainer = TextPrimary,
    tertiary = BrightCobalt,
    onTertiary = TextPrimary,
    background = ObsidianBlack,
    onBackground = TextPrimary,
    surface = MidnightNavy,
    onSurface = TextPrimary,
    surfaceVariant = DeepSlateNavy,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBlack,
    surfaceContainerLow = MidnightNavy,
    surfaceContainer = DeepSlateNavy,
    surfaceContainerHigh = ElevatedNavy,
    outline = BorderNavy,
    outlineVariant = BorderNavy.copy(alpha = 0.6f),
    error = CrimsonAlert,
    onError = TextPrimary
)

val Vault24GBShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun Vault24GBTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = Vault24GBColorScheme,
        typography = Typography,
        shapes = Vault24GBShapes,
        content = content
    )
}
