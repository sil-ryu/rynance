package com.rynance.app.ui.components

import androidx.compose.ui.graphics.Color
import com.rynance.app.data.remote.dto.Category
import com.rynance.app.data.remote.dto.UnlockReason
import com.rynance.app.data.remote.dto.UnlockStatus
import com.rynance.app.ui.theme.Amber
import com.rynance.app.ui.theme.Brass
import com.rynance.app.ui.theme.ChartPalette
import com.rynance.app.ui.theme.Jade
import com.rynance.app.ui.theme.MutedInk
import com.rynance.app.ui.theme.NeonCyan
import com.rynance.app.ui.theme.NeonMagenta

/** "FOOD_DELIVERY" -> "Food delivery" */
fun Category.label(): String =
    name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }

fun Category.color(): Color = when (this) {
    Category.INCOME -> Jade
    Category.TRANSFER -> MutedInk
    Category.SHOPPING -> NeonMagenta
    Category.FOOD_DELIVERY -> Amber
    Category.GAMING -> ChartPalette[4]
    Category.DINING -> ChartPalette[8]
    Category.GROCERIES -> ChartPalette[5]
    Category.TRANSPORT -> NeonCyan
    Category.BILLS -> ChartPalette[7]
    Category.RENT -> Brass
    Category.HEALTH -> ChartPalette[9]
    Category.ENTERTAINMENT -> ChartPalette[3].copy(alpha = 0.8f)
    Category.SUBSCRIPTIONS -> ChartPalette[4].copy(alpha = 0.75f)
    Category.TRAVEL -> ChartPalette[1].copy(alpha = 0.75f)
    Category.EDUCATION -> ChartPalette[0].copy(alpha = 0.75f)
    Category.OTHER -> ChartPalette[9].copy(alpha = 0.6f)
}

fun Category.glyph(): String = when (this) {
    Category.INCOME -> "↧"
    Category.GROCERIES -> "❦"
    Category.FOOD_DELIVERY -> "➶"
    Category.DINING -> "♨"
    Category.SHOPPING -> "◈"
    Category.TRANSPORT -> "➤"
    Category.BILLS -> "≣"
    Category.RENT -> "⌂"
    Category.HEALTH -> "✚"
    Category.ENTERTAINMENT -> "✦"
    Category.GAMING -> "◉"
    Category.SUBSCRIPTIONS -> "↻"
    Category.TRAVEL -> "✈"
    Category.TRANSFER -> "⇄"
    Category.EDUCATION -> "✎"
    Category.OTHER -> "◇"
}

fun UnlockReason.label(): String = when (this) {
    UnlockReason.EMERGENCY -> "Emergency"
    UnlockReason.NEW_YEAR -> "New Year"
    UnlockReason.TRIP -> "Trip"
}

fun UnlockReason.color(): Color = when (this) {
    UnlockReason.EMERGENCY -> NeonMagenta
    UnlockReason.NEW_YEAR -> Brass
    UnlockReason.TRIP -> NeonCyan
}

fun UnlockStatus.color(): Color = when (this) {
    UnlockStatus.PENDING -> Amber
    UnlockStatus.RELEASED -> Jade
    UnlockStatus.CANCELLED -> MutedInk
}
