package com.rynance.app.domain.model

import kotlin.math.abs

/**
 * Money helpers. All amounts are integer minor units (kuruş): 22500.00 TRY == 2_250_000.
 * Formatting uses Turkish conventions: `₺22.500,00` (dot thousands, comma decimals).
 */
object Money {
    const val SYMBOL = "₺"

    /**
     * @param withSymbol prefix with ₺
     * @param signed prefix positive values with "+" (negative values always get "-")
     * @param withDecimals show the ",00" kuruş part
     */
    fun format(
        minor: Long,
        withSymbol: Boolean = true,
        signed: Boolean = false,
        withDecimals: Boolean = true,
    ): String {
        val negative = minor < 0
        val absolute = if (minor == Long.MIN_VALUE) Long.MAX_VALUE else abs(minor)
        val major = absolute / 100
        val kurus = (absolute % 100).toInt()
        val body = if (withDecimals) {
            groupThousands(major) + "," + kurus.toString().padStart(2, '0')
        } else {
            groupThousands(major)
        }
        val sign = when {
            negative -> "-"
            signed && minor > 0 -> "+"
            else -> ""
        }
        return sign + (if (withSymbol) SYMBOL else "") + body
    }

    /** Whole-lira formatting for compact UI (`₺22.500`). Truncates kuruş. */
    fun formatWhole(minor: Long): String = format(minor, withDecimals = false)

    internal fun groupThousands(value: Long): String {
        val digits = value.toString()
        val sb = StringBuilder(digits.length + digits.length / 3)
        digits.forEachIndexed { i, c ->
            if (i > 0 && (digits.length - i) % 3 == 0) sb.append('.')
            sb.append(c)
        }
        return sb.toString()
    }

    /** Value suitable to pre-fill an amount text field: `22500` or `22500,50`. */
    fun toInput(minor: Long): String {
        val absolute = abs(minor)
        val major = absolute / 100
        val kurus = (absolute % 100).toInt()
        val sign = if (minor < 0) "-" else ""
        return if (kurus == 0) "$sign$major" else "$sign$major," + kurus.toString().padStart(2, '0')
    }

    private val GROUPED_DOTS = Regex("^\\d{1,3}(\\.\\d{3})+$")
    private val GROUPED_COMMAS = Regex("^\\d{1,3}(,\\d{3})+$")
    private val PLAIN_DECIMAL = Regex("^\\d+(\\.\\d{1,2})?$")

    /**
     * Parses user input into minor units. Accepts `22500`, `22.500`, `22.500,50`, `22500,5`,
     * `22500.50`, `₺ 1.250`, `1,250.75`. Returns null for invalid, negative or >2-decimal input.
     */
    fun parse(input: String): Long? {
        var s = input.trim()
            .replace(SYMBOL, "")
            .replace("TRY", "", ignoreCase = true)
            .replace("TL", "", ignoreCase = true)
            .filterNot { it.isWhitespace() || it == ' ' }
        if (s.isEmpty() || s.startsWith("-")) return null
        val hasDot = s.contains('.')
        val hasComma = s.contains(',')
        s = when {
            hasDot && hasComma ->
                if (s.lastIndexOf(',') > s.lastIndexOf('.')) {
                    s.replace(".", "").replace(',', '.') // 1.234,56
                } else {
                    s.replace(",", "") // 1,234.56
                }
            hasComma ->
                if (GROUPED_COMMAS.matches(s) && s.count { it == ',' } > 1) {
                    s.replace(",", "")
                } else if (s.count { it == ',' } == 1) {
                    s.replace(',', '.')
                } else {
                    return null
                }
            hasDot ->
                if (GROUPED_DOTS.matches(s)) {
                    s.replace(".", "") // Turkish thousands: 22.500
                } else if (s.count { it == '.' } == 1) {
                    s
                } else {
                    return null
                }
            else -> s
        }
        if (!PLAIN_DECIMAL.matches(s)) return null
        val parts = s.split('.')
        val major = parts[0].toLongOrNull() ?: return null
        if (major > Long.MAX_VALUE / 100 - 1) return null
        val kurus = parts.getOrNull(1)?.padEnd(2, '0')?.toIntOrNull() ?: 0
        return major * 100 + kurus
    }

    /** Percentage of [part] in [whole] clamped to 0..1 (0 when whole <= 0). */
    fun fraction(part: Long, whole: Long): Float =
        if (whole <= 0L) 0f else (part.toDouble() / whole.toDouble()).coerceIn(0.0, 1.0).toFloat()
}

/** Percent formatting with Turkish decimal comma: `+3,25%`, `48,2%`. */
object Percent {
    fun format(value: Double, decimals: Int = 1, signed: Boolean = false): String {
        val safe = if (value.isNaN() || value.isInfinite()) 0.0 else value
        val scaled = Math.round(kotlin.math.abs(safe) * pow10(decimals))
        val whole = scaled / pow10(decimals).toLong()
        val frac = scaled % pow10(decimals).toLong()
        val body = if (decimals > 0) "$whole," + frac.toString().padStart(decimals, '0') else "$whole"
        val sign = when {
            safe < 0 && scaled != 0L -> "-"
            signed && safe > 0 && scaled != 0L -> "+"
            else -> ""
        }
        return "$sign$body%"
    }

    private fun pow10(n: Int): Double {
        var r = 1.0
        repeat(n) { r *= 10.0 }
        return r
    }
}
