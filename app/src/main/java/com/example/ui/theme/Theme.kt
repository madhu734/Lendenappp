package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val PremiumDarkColorScheme = darkColorScheme(
    primary = GoldPrimary,
    secondary = EmeraldSuccess,
    tertiary = VelvetDeficit,
    background = SpaceObsidian,
    surface = CharcoalSurface,
    onPrimary = SpaceObsidian,
    onSecondary = CloudWhite,
    onTertiary = CloudWhite,
    onBackground = CloudWhite,
    onSurface = CloudWhite,
    surfaceVariant = CharcoalSurfaceLight,
    onSurfaceVariant = SkyGray,
    outline = BorderDark
)

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit
) {
    // Force a rich, premium luxury dark layout to match user viewport requirement
    MaterialTheme(
        colorScheme = PremiumDarkColorScheme,
        typography = Typography,
        content = content
    )
}
