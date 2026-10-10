package com.rynance.app.domain.model

/**
 * Mirrors the API rule: changes that WEAKEN protection are deferred 7 days.
 * Lower savingsPct / investPct / emergencyCooldownHours / tripNoticeDays, or higher tripMaxPct.
 */
object SettingsRules {
    const val DEFER_DAYS = 7

    fun isWeakening(field: String, from: Int, to: Int): Boolean = when (field) {
        "savingsPct", "investPct", "emergencyCooldownHours", "tripNoticeDays" -> to < from
        "tripMaxPct" -> to > from
        else -> false
    }

    fun label(field: String): String = when (field) {
        "name" -> "Name"
        "occupation" -> "Occupation"
        "monthlyIncomeMinor" -> "Monthly income"
        "savingsPct" -> "Vault (savings) %"
        "investPct" -> "Invest %"
        "investShortPct" -> "Short-sleeve share %"
        "paydayDay" -> "Payday"
        "emergencyCooldownHours" -> "Emergency cooldown (h)"
        "tripNoticeDays" -> "Trip notice (days)"
        "tripMaxPct" -> "Trip max % of vault"
        else -> field
    }

    /** Why a weakening change waits, phrased for the user. */
    fun deferralReason(field: String): String = when (field) {
        "savingsPct" -> "Lowering what goes to the vault weakens your savings lock."
        "investPct" -> "Lowering auto-invest weakens your long-term plan."
        "emergencyCooldownHours" -> "A shorter emergency cooldown makes impulse withdrawals easier."
        "tripNoticeDays" -> "Shorter trip notice makes spontaneous trips easier."
        "tripMaxPct" -> "A larger trip allowance lets more of the vault leave at once."
        else -> "This change loosens a protection."
    }
}
