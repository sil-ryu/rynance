package com.rynance.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {

    @Test
    fun `formats minor units with Turkish grouping`() {
        assertEquals("₺22.500,00", Money.format(2_250_000))
        assertEquals("₺1.234.567,89", Money.format(123_456_789))
        assertEquals("₺999.999,00", Money.format(99_999_900))
        assertEquals("₺1.000,00", Money.format(100_000))
        assertEquals("₺999,00", Money.format(99_900))
    }

    @Test
    fun `formats small and zero amounts`() {
        assertEquals("₺0,00", Money.format(0))
        assertEquals("₺0,05", Money.format(5))
        assertEquals("₺0,50", Money.format(50))
    }

    @Test
    fun `formats negative and signed amounts`() {
        assertEquals("-₺129,99", Money.format(-12_999))
        assertEquals("+₺129,99", Money.format(12_999, signed = true))
        assertEquals("-₺129,99", Money.format(-12_999, signed = true))
        assertEquals("₺0,00", Money.format(0, signed = true))
    }

    @Test
    fun `formats without symbol or decimals`() {
        assertEquals("1,00", Money.format(100, withSymbol = false))
        assertEquals("₺22.500", Money.format(2_250_050, withDecimals = false))
        assertEquals("₺22.500", Money.formatWhole(2_250_099))
    }

    @Test
    fun `groups thousands`() {
        assertEquals("0", Money.groupThousands(0))
        assertEquals("999", Money.groupThousands(999))
        assertEquals("1.000", Money.groupThousands(1_000))
        assertEquals("1.000.000", Money.groupThousands(1_000_000))
    }

    @Test
    fun `parses plain and Turkish formatted input`() {
        assertEquals(2_250_000L, Money.parse("22500"))
        assertEquals(2_250_000L, Money.parse("22.500"))
        assertEquals(2_250_050L, Money.parse("22.500,50"))
        assertEquals(2_250_050L, Money.parse("22500,5"))
        assertEquals(2_250_050L, Money.parse("22500.50"))
        assertEquals(125_000L, Money.parse("₺ 1.250"))
        assertEquals(125_075L, Money.parse("1,250.75"))
        assertEquals(150L, Money.parse("1,5"))
        assertEquals(1L, Money.parse("0,01"))
        assertEquals(1_000_000L, Money.parse("10.000 TL"))
    }

    @Test
    fun `rejects invalid input`() {
        assertNull(Money.parse(""))
        assertNull(Money.parse("   "))
        assertNull(Money.parse("abc"))
        assertNull(Money.parse("-5"))
        assertNull(Money.parse("1.2.3"))
        assertNull(Money.parse("12,345")) // three decimals is ambiguous -> rejected
        assertNull(Money.parse("1,2,3,4"))
    }

    @Test
    fun `toInput round-trips through parse`() {
        assertEquals("22500", Money.toInput(2_250_000))
        assertEquals("22500,50", Money.toInput(2_250_050))
        assertEquals("0,05", Money.toInput(5))
        listOf(0L, 5L, 99L, 100L, 2_250_000L, 2_250_050L, 123_456_789L).forEach {
            assertEquals(it, Money.parse(Money.toInput(it)))
        }
    }

    @Test
    fun `fraction is clamped and safe`() {
        assertEquals(0.5f, Money.fraction(50, 100), 0.0001f)
        assertEquals(0f, Money.fraction(5, 0), 0.0001f)
        assertEquals(1f, Money.fraction(200, 100), 0.0001f)
        assertEquals(0f, Money.fraction(-10, 100), 0.0001f)
    }

    @Test
    fun `percent uses decimal comma`() {
        assertEquals("48,2%", Percent.format(48.2))
        assertEquals("+3,25%", Percent.format(3.25, decimals = 2, signed = true))
        assertEquals("-1,5%", Percent.format(-1.5))
        assertEquals("0,0%", Percent.format(0.0, signed = true))
        assertEquals("50%", Percent.format(50.0, decimals = 0))
        assertEquals("0,0%", Percent.format(Double.NaN))
    }
}
