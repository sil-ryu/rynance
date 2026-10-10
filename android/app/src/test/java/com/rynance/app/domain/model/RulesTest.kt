package com.rynance.app.domain.model

import com.rynance.app.data.remote.dto.UnlockReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AllocationMathTest {

    @Test
    fun `split matches the API example`() {
        val s = AllocationMath.split(2_250_000, savingsPct = 50, investPct = 20, investShortPct = 30)
        assertEquals(1_125_000L, s.vaultMinor)
        assertEquals(135_000L, s.investShortMinor)
        assertEquals(315_000L, s.investLongMinor)
        assertEquals(675_000L, s.allowanceMinor)
        assertEquals(2_250_000L, s.totalMinor)
    }

    @Test
    fun `rounding remainder goes to allowance`() {
        val s = AllocationMath.split(1_001, 50, 20, 30)
        assertEquals(500L, s.vaultMinor)
        assertEquals(60L, s.investShortMinor)
        assertEquals(140L, s.investLongMinor)
        assertEquals(301L, s.allowanceMinor)
        assertEquals(1_001L, s.totalMinor)
    }

    @Test
    fun `protected share is capped at 90 percent`() {
        assertTrue(AllocationMath.isValid(50, 40, 30))
        assertFalse(AllocationMath.isValid(50, 41, 30))
        assertEquals(70, AllocationMath.clampSavings(80, investPct = 20))
        assertEquals(20, AllocationMath.clampInvest(30, savingsPct = 70))
        assertEquals(30, AllocationMath.allowancePct(50, 20))
    }
}

class SettingsRulesTest {

    @Test
    fun `weakening changes are detected`() {
        assertTrue(SettingsRules.isWeakening("savingsPct", 50, 40))
        assertFalse(SettingsRules.isWeakening("savingsPct", 50, 60))
        assertTrue(SettingsRules.isWeakening("investPct", 20, 10))
        assertTrue(SettingsRules.isWeakening("emergencyCooldownHours", 12, 6))
        assertTrue(SettingsRules.isWeakening("tripNoticeDays", 7, 3))
        assertTrue(SettingsRules.isWeakening("tripMaxPct", 30, 40))
        assertFalse(SettingsRules.isWeakening("tripMaxPct", 30, 20))
        assertFalse(SettingsRules.isWeakening("paydayDay", 1, 15))
        assertFalse(SettingsRules.isWeakening("investShortPct", 30, 10))
    }
}

class IbanTest {

    @Test
    fun `validates Turkish IBANs with checksum`() {
        assertTrue(Iban.isValidTr("TR330006100519786457841326"))
        assertTrue(Iban.isValidTr("tr33 0006 1005 1978 6457 8413 26"))
        assertFalse(Iban.isValidTr("TR330006100519786457841327"))
        assertFalse(Iban.isValidTr("TR33000610051978645784132"))
        assertFalse(Iban.isValidTr("DE89370400440532013000"))
    }

    @Test
    fun `explains what is wrong`() {
        assertEquals("Turkish IBANs start with TR", Iban.validationMessage("DE89370400440532013000"))
        assertEquals("Enter your IBAN", Iban.validationMessage(" "))
        assertNull(Iban.validationMessage("TR330006100519786457841326"))
    }

    @Test
    fun `groups in fours`() {
        assertEquals("TR33 0006 1005 1978 6457 8413 26", Iban.grouped("TR330006100519786457841326"))
    }
}

class UnlockRulesTest {
    private val today = LocalDate.of(2026, 10, 9)

    private fun validate(
        reason: UnlockReason? = UnlockReason.EMERGENCY,
        amount: Long? = 100_000,
        note: String = "Car broke down on the highway",
        trip: LocalDate? = null,
        newYearOpen: Boolean = false,
        pending: Boolean = false,
    ) = UnlockRules.validate(
        reason = reason,
        amountMinor = amount,
        note = note,
        tripStartDate = trip,
        today = today,
        vaultBalanceMinor = 1_000_000,
        tripNoticeDays = 7,
        tripMaxPct = 30,
        newYearOpenNow = newYearOpen,
        hasPendingRequest = pending,
    )

    @Test
    fun `valid emergency passes`() = assertTrue(validate().isEmpty())

    @Test
    fun `note must be at least ten characters`() = assertEquals(1, validate(note = "short").size)

    @Test
    fun `amount must be positive and within balance`() {
        assertEquals(1, validate(amount = 0).size)
        assertEquals(1, validate(amount = null).size)
        assertEquals(1, validate(amount = 1_000_001).size)
    }

    @Test
    fun `trip needs notice and is capped`() {
        assertEquals(1, validate(reason = UnlockReason.TRIP, amount = 300_000, trip = today.plusDays(3)).size)
        assertTrue(validate(reason = UnlockReason.TRIP, amount = 300_000, trip = today.plusDays(7)).isEmpty())
        assertEquals(1, validate(reason = UnlockReason.TRIP, amount = 300_001, trip = today.plusDays(7)).size)
        assertEquals(1, validate(reason = UnlockReason.TRIP, amount = 300_000, trip = null).size)
        assertEquals(LocalDate.of(2026, 11, 18), UnlockRules.tripFundsAvailableOn(LocalDate.of(2026, 11, 20)))
    }

    @Test
    fun `new year only inside the window`() {
        assertEquals(1, validate(reason = UnlockReason.NEW_YEAR, newYearOpen = false).size)
        assertTrue(validate(reason = UnlockReason.NEW_YEAR, newYearOpen = true).isEmpty())
    }

    @Test
    fun `only one pending request`() = assertEquals(1, validate(pending = true).size)
}

class SignalsTest {

    @Test
    fun `impulse bands`() {
        assertEquals(ImpulseLevel.CALM, ImpulseLevel.from(-3))
        assertEquals(ImpulseLevel.CALM, ImpulseLevel.from(24))
        assertEquals(ImpulseLevel.WATCHFUL, ImpulseLevel.from(25))
        assertEquals(ImpulseLevel.RESTLESS, ImpulseLevel.from(50))
        assertEquals(ImpulseLevel.IMPULSIVE, ImpulseLevel.from(75))
        assertEquals(ImpulseLevel.IMPULSIVE, ImpulseLevel.from(150))
    }

    @Test
    fun `safe spend is low below half the even daily share`() {
        // 675.000 kuruş budget / 30 days = 22.500 per day; half = 11.250
        assertTrue(SafeSpend.isLow(dailySafeSpendMinor = 10_000, allowanceBudgetMinor = 675_000))
        assertFalse(SafeSpend.isLow(dailySafeSpendMinor = 12_000, allowanceBudgetMinor = 675_000))
        assertTrue(SafeSpend.isLow(dailySafeSpendMinor = 0, allowanceBudgetMinor = 675_000))
        assertFalse(SafeSpend.isLow(dailySafeSpendMinor = 0, allowanceBudgetMinor = 0))
    }
}

class BaseUrlTest {

    @Test
    fun `normalizes user typed addresses`() {
        assertEquals("http://192.168.1.20:3000/api/v1/", BaseUrl.normalize("192.168.1.20:3000"))
        assertEquals("http://10.0.2.2:3000/api/v1/", BaseUrl.normalize("http://10.0.2.2:3000/api/v1"))
        assertEquals("http://10.0.2.2:3000/api/v1/", BaseUrl.normalize(" http://10.0.2.2:3000/api/v1/ "))
        assertEquals("https://x.example.com/api/v1/", BaseUrl.normalize("https://x.example.com/"))
        assertNull(BaseUrl.normalize(""))
        assertNull(BaseUrl.normalize("   "))
        assertNull(BaseUrl.normalize(null))
    }
}
