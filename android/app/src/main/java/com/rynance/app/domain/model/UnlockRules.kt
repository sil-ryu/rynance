package com.rynance.app.domain.model

import com.rynance.app.data.remote.dto.UnlockReason
import java.time.LocalDate

/**
 * Client-side mirror of the vault rules in docs/API.md, for instant feedback.
 * The server remains authoritative and may still answer 422 RULE_VIOLATION.
 */
object UnlockRules {
    const val MIN_NOTE_LENGTH = 10

    fun tripMaxMinor(vaultBalanceMinor: Long, tripMaxPct: Int): Long =
        vaultBalanceMinor.coerceAtLeast(0L) * tripMaxPct / 100

    fun earliestTripDate(today: LocalDate, tripNoticeDays: Int): LocalDate =
        today.plusDays(tripNoticeDays.toLong())

    /** Trip funds become available 2 days before the trip starts. */
    fun tripFundsAvailableOn(tripStart: LocalDate): LocalDate = tripStart.minusDays(2)

    /** Returns human-readable problems; empty means the request may be sent. */
    fun validate(
        reason: UnlockReason?,
        amountMinor: Long?,
        note: String,
        tripStartDate: LocalDate?,
        today: LocalDate,
        vaultBalanceMinor: Long,
        tripNoticeDays: Int,
        tripMaxPct: Int,
        newYearOpenNow: Boolean,
        hasPendingRequest: Boolean,
    ): List<String> {
        val problems = mutableListOf<String>()
        if (hasPendingRequest) problems += "Only one pending request at a time. Cancel or release the current one first."
        if (reason == null) problems += "Choose a reason."
        when {
            amountMinor == null || amountMinor <= 0L -> problems += "Enter an amount greater than zero."
            amountMinor > vaultBalanceMinor -> problems += "Amount exceeds the vault balance (${Money.format(vaultBalanceMinor)})."
        }
        if (note.trim().length < MIN_NOTE_LENGTH) {
            problems += "Write at least $MIN_NOTE_LENGTH characters explaining why."
        }
        when (reason) {
            UnlockReason.NEW_YEAR -> if (!newYearOpenNow) {
                problems += "The New Year window is closed."
            }
            UnlockReason.TRIP -> {
                val earliest = earliestTripDate(today, tripNoticeDays)
                if (tripStartDate == null) {
                    problems += "Pick the trip start date."
                } else if (tripStartDate.isBefore(earliest)) {
                    problems += "Trips need $tripNoticeDays days' notice (earliest ${TimeFormat.localDate(earliest)})."
                }
                val max = tripMaxMinor(vaultBalanceMinor, tripMaxPct)
                if (amountMinor != null && amountMinor > max) {
                    problems += "A trip may release at most $tripMaxPct% of the vault (${Money.format(max)})."
                }
            }
            UnlockReason.EMERGENCY, null -> Unit
        }
        return problems
    }
}
