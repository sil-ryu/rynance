package com.rynance.app.ui.codex

import com.rynance.app.data.remote.dto.SettingsDto
import com.rynance.app.data.remote.dto.UserDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsDraftTest {
    private val user = UserDto(id = "u_1", email = "a@b.c", name = "Ahmed", occupation = "R&D")
    private val settings = SettingsDto(
        monthlyIncomeMinor = 2_250_000,
        currency = "TRY",
        savingsPct = 50,
        investPct = 20,
        allowancePct = 30,
        investShortPct = 30,
        paydayDay = 1,
        emergencyCooldownHours = 12,
        tripNoticeDays = 7,
        tripMaxPct = 30,
    )

    @Test
    fun `unchanged draft produces an empty patch`() {
        val draft = SettingsDraft.from(user, settings)
        assertTrue(draft.toPatch(user, settings).isEmpty)
        assertTrue(draft.weakenedFields(settings).isEmpty())
        assertNull(draft.validationError)
        assertEquals(30, draft.allowancePct)
    }

    @Test
    fun `only changed fields are sent`() {
        val draft = SettingsDraft.from(user, settings).copy(savingsPct = 40, incomeText = "25.000")
        val patch = draft.toPatch(user, settings)
        assertEquals(40, patch.savingsPct)
        assertEquals(2_500_000L, patch.monthlyIncomeMinor)
        assertNull(patch.investPct)
        assertNull(patch.name)
        assertEquals(listOf("savingsPct"), draft.weakenedFields(settings))
    }

    @Test
    fun `tightening is not deferred`() {
        val draft = SettingsDraft.from(user, settings).copy(savingsPct = 60, tripMaxPct = 20, emergencyCooldownHours = 24)
        assertTrue(draft.weakenedFields(settings).isEmpty())
    }

    @Test
    fun `loosening several protections is flagged`() {
        val draft = SettingsDraft.from(user, settings).copy(tripMaxPct = 50, tripNoticeDays = 2)
        assertEquals(listOf("tripNoticeDays", "tripMaxPct"), draft.weakenedFields(settings))
    }

    @Test
    fun `validation guards the allowance floor and income`() {
        assertNotNull(SettingsDraft.from(user, settings).copy(savingsPct = 60, investPct = 40).validationError)
        assertNotNull(SettingsDraft.from(user, settings).copy(incomeText = "abc").validationError)
        assertNotNull(SettingsDraft.from(user, settings).copy(name = " ").validationError)
    }
}
