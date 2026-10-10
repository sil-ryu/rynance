package com.rynance.app.ui.codex

import com.rynance.app.data.remote.dto.SettingsDto
import com.rynance.app.data.remote.dto.SettingsPatchRequest
import com.rynance.app.data.remote.dto.UserDto
import com.rynance.app.domain.model.AllocationMath
import com.rynance.app.domain.model.Money
import com.rynance.app.domain.model.SettingsRules

/** Editable copy of profile + settings. Pure logic so it can be unit tested. */
data class SettingsDraft(
    val name: String,
    val occupation: String,
    val incomeText: String,
    val savingsPct: Int,
    val investPct: Int,
    val investShortPct: Int,
    val paydayDay: Int,
    val emergencyCooldownHours: Int,
    val tripNoticeDays: Int,
    val tripMaxPct: Int,
) {
    val incomeMinor: Long? get() = Money.parse(incomeText)
    val allowancePct: Int get() = AllocationMath.allowancePct(savingsPct, investPct)

    val validationError: String?
        get() = when {
            name.isBlank() -> "Name can't be empty."
            incomeMinor == null -> "Enter a valid monthly income."
            savingsPct + investPct > AllocationMath.MAX_PROTECTED_PCT ->
                "Vault + invest can't exceed ${AllocationMath.MAX_PROTECTED_PCT}% (allowance must stay ≥ 10%)."
            paydayDay !in 1..28 -> "Payday must be between 1 and 28."
            emergencyCooldownHours < 0 || tripNoticeDays < 0 -> "Values can't be negative."
            tripMaxPct !in 0..100 -> "Trip maximum must be 0–100%."
            else -> null
        }

    /** Only changed fields are sent (PATCH accepts any subset). */
    fun toPatch(user: UserDto, settings: SettingsDto): SettingsPatchRequest {
        val income = incomeMinor
        return SettingsPatchRequest(
            name = name.trim().takeIf { it != user.name },
            occupation = occupation.trim().takeIf { it != (user.occupation ?: "") },
            monthlyIncomeMinor = income?.takeIf { it != settings.monthlyIncomeMinor },
            savingsPct = savingsPct.takeIf { it != settings.savingsPct },
            investPct = investPct.takeIf { it != settings.investPct },
            investShortPct = investShortPct.takeIf { it != settings.investShortPct },
            paydayDay = paydayDay.takeIf { it != settings.paydayDay },
            emergencyCooldownHours = emergencyCooldownHours.takeIf { it != settings.emergencyCooldownHours },
            tripNoticeDays = tripNoticeDays.takeIf { it != settings.tripNoticeDays },
            tripMaxPct = tripMaxPct.takeIf { it != settings.tripMaxPct },
        )
    }

    /** Fields in this draft that loosen a protection (the server will defer them 7 days). */
    fun weakenedFields(settings: SettingsDto): List<String> = buildList {
        if (SettingsRules.isWeakening("savingsPct", settings.savingsPct, savingsPct)) add("savingsPct")
        if (SettingsRules.isWeakening("investPct", settings.investPct, investPct)) add("investPct")
        if (SettingsRules.isWeakening("emergencyCooldownHours", settings.emergencyCooldownHours, emergencyCooldownHours)) {
            add("emergencyCooldownHours")
        }
        if (SettingsRules.isWeakening("tripNoticeDays", settings.tripNoticeDays, tripNoticeDays)) add("tripNoticeDays")
        if (SettingsRules.isWeakening("tripMaxPct", settings.tripMaxPct, tripMaxPct)) add("tripMaxPct")
    }

    fun splitMatchesSaved(settings: SettingsDto): Boolean =
        savingsPct == settings.savingsPct && investPct == settings.investPct && investShortPct == settings.investShortPct

    companion object {
        fun from(user: UserDto, settings: SettingsDto) = SettingsDraft(
            name = user.name,
            occupation = user.occupation ?: "",
            incomeText = Money.toInput(settings.monthlyIncomeMinor),
            savingsPct = settings.savingsPct,
            investPct = settings.investPct,
            investShortPct = settings.investShortPct,
            paydayDay = settings.paydayDay,
            emergencyCooldownHours = settings.emergencyCooldownHours,
            tripNoticeDays = settings.tripNoticeDays,
            tripMaxPct = settings.tripMaxPct,
        )
    }
}
