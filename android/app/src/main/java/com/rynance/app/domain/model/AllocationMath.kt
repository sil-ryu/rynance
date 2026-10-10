package com.rynance.app.domain.model

/** A split of one income payment into the four buckets. */
data class AllocationSplit(
    val vaultMinor: Long,
    val investShortMinor: Long,
    val investLongMinor: Long,
    val allowanceMinor: Long,
) {
    val investMinor: Long get() = investShortMinor + investLongMinor
    val totalMinor: Long get() = vaultMinor + investMinor + allowanceMinor
}

/**
 * Local mirror of the server's allocation rule, used for the instant slider preview in Codex.
 * The server (`POST /allocations/preview`) stays authoritative for the saved split.
 */
object AllocationMath {
    /** savingsPct + investPct may not exceed this (allowance >= 10%). */
    const val MAX_PROTECTED_PCT = 90

    fun split(incomeMinor: Long, savingsPct: Int, investPct: Int, investShortPct: Int): AllocationSplit {
        val income = incomeMinor.coerceAtLeast(0L)
        val vault = income * savingsPct / 100
        val invest = income * investPct / 100
        val investShort = invest * investShortPct / 100
        return AllocationSplit(
            vaultMinor = vault,
            investShortMinor = investShort,
            investLongMinor = invest - investShort,
            allowanceMinor = income - vault - invest,
        )
    }

    fun allowancePct(savingsPct: Int, investPct: Int): Int = 100 - savingsPct - investPct

    fun isValid(savingsPct: Int, investPct: Int, investShortPct: Int): Boolean =
        savingsPct in 0..100 && investPct in 0..100 && investShortPct in 0..100 &&
            savingsPct + investPct <= MAX_PROTECTED_PCT

    /** Clamp a new savings value so that savings + invest stays within the protected maximum. */
    fun clampSavings(newSavings: Int, investPct: Int): Int =
        newSavings.coerceIn(0, MAX_PROTECTED_PCT - investPct.coerceIn(0, MAX_PROTECTED_PCT))

    fun clampInvest(newInvest: Int, savingsPct: Int): Int =
        newInvest.coerceIn(0, MAX_PROTECTED_PCT - savingsPct.coerceIn(0, MAX_PROTECTED_PCT))
}
