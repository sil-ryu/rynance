package com.rynance.app.ui.theme

import androidx.compose.ui.graphics.Color

// Zen × Cyberpunk × Medieval — dark only.

// Grounds
val Obsidian = Color(0xFF0B0D10)
val Slate = Color(0xFF12161B)          // surface
val SlateRaised = Color(0xFF1A2027)    // surfaceVariant
val SlateHigh = Color(0xFF222A33)

// Medieval brass
val Brass = Color(0xFFC9A44C)
val BrassDim = Color(0x59C9A44C)       // ~35% hairlines
val BrassFaint = Color(0x26C9A44C)     // ~15% fills

// Zen jade (primary)
val Jade = Color(0xFF4FD1A5)
val JadeDeep = Color(0xFF1F5E4B)

// Cyber neon cyan (secondary)
val NeonCyan = Color(0xFF36C5F0)
val CyanDeep = Color(0xFF14465A)

// Neon magenta (tertiary — alerts / impulse, use sparingly)
val NeonMagenta = Color(0xFFE0457B)
val MagentaDeep = Color(0xFF5A1A31)

// Status
val Crimson = Color(0xFFE5484D)
val CrimsonDeep = Color(0xFF5C1D20)
val Amber = Color(0xFFE6A23C)

// Ink
val Parchment = Color(0xFFE8E1CF)
val MutedInk = Color(0xFF8A8F98)
val FaintInk = Color(0xFF5B616B)

/** Colors for the four buckets, used consistently across screens. */
object BucketColors {
    val Vault = Jade
    val InvestShort = NeonCyan
    val InvestLong = Brass
    val Allowance = Parchment
}

/** Harmonious series palette for charts (category breakdown). */
val ChartPalette = listOf(
    Jade,
    NeonCyan,
    Brass,
    NeonMagenta,
    Color(0xFF8E7CF0), // violet rune
    Color(0xFF6FAF5F), // moss
    Amber,
    Color(0xFF4F8CD1), // steel blue
    Color(0xFFB57A5A), // copper
    Color(0xFF9BB8B0), // sage mist
)
