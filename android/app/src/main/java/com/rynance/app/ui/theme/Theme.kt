package com.rynance.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val RynanceColors = darkColorScheme(
    primary = Jade,
    onPrimary = Obsidian,
    primaryContainer = JadeDeep,
    onPrimaryContainer = Parchment,
    secondary = NeonCyan,
    onSecondary = Obsidian,
    secondaryContainer = CyanDeep,
    onSecondaryContainer = Parchment,
    tertiary = NeonMagenta,
    onTertiary = Obsidian,
    tertiaryContainer = MagentaDeep,
    onTertiaryContainer = Parchment,
    background = Obsidian,
    onBackground = Parchment,
    surface = Slate,
    onSurface = Parchment,
    surfaceVariant = SlateRaised,
    onSurfaceVariant = MutedInk,
    surfaceTint = Jade,
    inverseSurface = Parchment,
    inverseOnSurface = Obsidian,
    inversePrimary = JadeDeep,
    error = Crimson,
    onError = Obsidian,
    errorContainer = CrimsonDeep,
    onErrorContainer = Parchment,
    outline = Brass,
    outlineVariant = BrassDim,
    scrim = Obsidian,
    surfaceBright = SlateHigh,
    surfaceDim = Obsidian,
    surfaceContainerLowest = Obsidian,
    surfaceContainerLow = Slate,
    surfaceContainer = Slate,
    surfaceContainerHigh = SlateRaised,
    surfaceContainerHighest = SlateHigh,
)

/** Rynance is dark-only by design. */
@Composable
fun RynanceTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RynanceColors,
        typography = RynanceTypography,
        shapes = RynanceShapes,
        content = content,
    )
}
