package com.rynance.app.domain.model

import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** ISO-8601 parsing and human formatting of timestamps, dates and countdowns. */
object TimeFormat {
    private val DATE_TIME = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", Locale.ENGLISH)
    private val DATE = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)
    private val SHORT_DATE = DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH)
    private val MONTH_TITLE = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)

    fun parseInstant(iso: String?): Instant? {
        if (iso.isNullOrBlank()) return null
        return runCatching { Instant.parse(iso) }.getOrNull()
            ?: runCatching { OffsetDateTime.parse(iso).toInstant() }.getOrNull()
    }

    fun parseDate(isoDate: String?): LocalDate? =
        isoDate?.let { runCatching { LocalDate.parse(it.take(10)) }.getOrNull() }

    fun dateTime(iso: String?, zone: ZoneId = ZoneId.systemDefault()): String =
        parseInstant(iso)?.atZone(zone)?.format(DATE_TIME) ?: "—"

    fun date(iso: String?, zone: ZoneId = ZoneId.systemDefault()): String =
        parseInstant(iso)?.atZone(zone)?.format(DATE)
            ?: parseDate(iso)?.format(DATE)
            ?: "—"

    fun shortDate(iso: String?, zone: ZoneId = ZoneId.systemDefault()): String =
        parseInstant(iso)?.atZone(zone)?.format(SHORT_DATE) ?: "—"

    fun localDate(date: LocalDate): String = date.format(DATE)

    fun monthTitle(month: YearMonth): String = month.format(MONTH_TITLE)

    /** `YYYY-MM` as used by `GET /insights?month=` */
    fun monthParam(month: YearMonth): String = month.toString()

    /**
     * Countdown for an unlock request:
     *  - `<= 0`        -> "Available now"
     *  - `>= 1 day`    -> "2d 04h 13m"
     *  - otherwise     -> "04:13:22"
     */
    fun countdown(remainingMillis: Long): String {
        if (remainingMillis <= 0L) return "Available now"
        val totalSeconds = (remainingMillis + 999) / 1000 // round up so we never show 00:00:00 early
        val days = totalSeconds / 86_400
        val hours = (totalSeconds % 86_400) / 3_600
        val minutes = (totalSeconds % 3_600) / 60
        val seconds = totalSeconds % 60
        return if (days > 0) {
            "${days}d ${two(hours)}h ${two(minutes)}m"
        } else {
            "${two(hours)}:${two(minutes)}:${two(seconds)}"
        }
    }

    fun millisUntil(iso: String?, nowMillis: Long): Long =
        parseInstant(iso)?.toEpochMilli()?.minus(nowMillis) ?: 0L

    private fun two(v: Long): String = v.toString().padStart(2, '0')
}
