package com.rynance.app.domain.model

/** Bands for the 0..100 impulse score. */
enum class ImpulseLevel(val label: String, val advice: String) {
    CALM("Calm", "Steady hands. Keep the streak."),
    WATCHFUL("Watchful", "A few urges. Pause before checkout."),
    RESTLESS("Restless", "Impulses rising. Sleep on purchases over ₺500."),
    IMPULSIVE("Impulsive", "Storm warning. Close the shopping apps today.");

    companion object {
        fun from(score: Int): ImpulseLevel = when (score.coerceIn(0, 100)) {
            in 0..24 -> CALM
            in 25..49 -> WATCHFUL
            in 50..74 -> RESTLESS
            else -> IMPULSIVE
        }
    }
}

object SafeSpend {
    /**
     * "Low" when today's safe spend is below half of an even daily share of the month's
     * allowance budget (or zero / negative). With no budget yet, nothing is low.
     */
    fun isLow(dailySafeSpendMinor: Long, allowanceBudgetMinor: Long, daysInMonth: Int = 30): Boolean {
        if (allowanceBudgetMinor <= 0L) return false
        if (dailySafeSpendMinor <= 0L) return true
        val evenDaily = allowanceBudgetMinor / daysInMonth.coerceAtLeast(1)
        return dailySafeSpendMinor * 2 < evenDaily
    }
}
