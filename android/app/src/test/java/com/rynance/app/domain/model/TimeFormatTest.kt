package com.rynance.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneOffset

class TimeFormatTest {

    @Test
    fun `countdown reports available when due`() {
        assertEquals("Available now", TimeFormat.countdown(0))
        assertEquals("Available now", TimeFormat.countdown(-5_000))
    }

    @Test
    fun `countdown under a day uses clock format`() {
        assertEquals("01:02:03", TimeFormat.countdown(3_723_000))
        assertEquals("00:00:01", TimeFormat.countdown(1)) // rounds up, never shows 00:00:00 early
        assertEquals("00:01:00", TimeFormat.countdown(59_999))
        assertEquals("23:59:59", TimeFormat.countdown(86_399_000))
    }

    @Test
    fun `countdown over a day shows days hours minutes`() {
        assertEquals("1d 00h 00m", TimeFormat.countdown(86_400_000))
        assertEquals("1d 01h 01m", TimeFormat.countdown(90_061_000))
        assertEquals("7d 12h 00m", TimeFormat.countdown(7L * 86_400_000 + 12L * 3_600_000))
    }

    @Test
    fun `millisUntil measures against now`() {
        val now = Instant.parse("2026-10-09T17:00:00Z").toEpochMilli()
        assertEquals(3_600_000L, TimeFormat.millisUntil("2026-10-09T18:00:00.000Z", now))
        assertEquals(-3_600_000L, TimeFormat.millisUntil("2026-10-09T16:00:00.000Z", now))
        assertEquals(0L, TimeFormat.millisUntil(null, now))
    }

    @Test
    fun `parses ISO instants with millis and offsets`() {
        assertEquals(
            Instant.parse("2026-10-09T18:00:00Z"),
            TimeFormat.parseInstant("2026-10-09T18:00:00.000Z"),
        )
        assertEquals(
            Instant.parse("2026-10-09T15:00:00Z"),
            TimeFormat.parseInstant("2026-10-09T18:00:00+03:00"),
        )
        assertNull(TimeFormat.parseInstant("garbage"))
        assertNull(TimeFormat.parseInstant(""))
        assertNotNull(TimeFormat.parseDate("2026-11-20"))
    }

    @Test
    fun `formats dates`() {
        assertEquals("09 Oct 2026, 18:00", TimeFormat.dateTime("2026-10-09T18:00:00.000Z", ZoneOffset.UTC))
        assertEquals("20 Nov 2026", TimeFormat.date("2026-11-20"))
        assertEquals("—", TimeFormat.dateTime(null))
        assertEquals("2026-10", TimeFormat.monthParam(YearMonth.of(2026, 10)))
        assertEquals("October 2026", TimeFormat.monthTitle(YearMonth.of(2026, 10)))
    }
}
