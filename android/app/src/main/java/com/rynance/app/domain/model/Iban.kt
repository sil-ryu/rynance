package com.rynance.app.domain.model

/** Turkish IBAN helpers (TR + 24 digits, ISO 13616 mod-97 checksum). */
object Iban {
    private val TR_FORMAT = Regex("^TR\\d{24}$")

    fun normalize(raw: String): String = raw.filterNot { it.isWhitespace() }.uppercase()

    fun isValidTr(raw: String): Boolean {
        val iban = normalize(raw)
        return TR_FORMAT.matches(iban) && mod97(iban) == 1
    }

    /** Human feedback for an IBAN field, or null when valid. */
    fun validationMessage(raw: String): String? {
        val iban = normalize(raw)
        return when {
            iban.isEmpty() -> "Enter your IBAN"
            !iban.startsWith("TR") -> "Turkish IBANs start with TR"
            iban.length != 26 -> "A TR IBAN has 26 characters (you have ${iban.length})"
            !TR_FORMAT.matches(iban) -> "Only digits may follow TR"
            mod97(iban) != 1 -> "Checksum doesn't match. Check for a typo."
            else -> null
        }
    }

    /** "TR330006100519786457841326" -> "TR33 0006 1005 1978 6457 8413 26" */
    fun grouped(raw: String): String = normalize(raw).chunked(4).joinToString(" ")

    internal fun mod97(iban: String): Int {
        if (iban.length < 5) return -1
        val rearranged = iban.substring(4) + iban.substring(0, 4)
        var remainder = 0
        for (c in rearranged) {
            remainder = when {
                c.isDigit() -> (remainder * 10 + (c - '0')) % 97
                c in 'A'..'Z' -> (remainder * 100 + (c - 'A' + 10)) % 97
                else -> return -1
            }
        }
        return remainder
    }
}
