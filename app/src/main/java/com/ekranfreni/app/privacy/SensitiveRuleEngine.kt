package com.ekranfreni.app.privacy

import java.math.BigInteger
import java.util.Locale

enum class SensitiveType(val label: String) {
    PHONE("Telefon"),
    EMAIL("E-posta"),
    TCKN("T.C. Kimlik No"),
    IBAN("IBAN"),
    CREDIT_CARD("Kart Numarası"),
    IP_ADDRESS("IP Adresi"),
    FULL_NAME("Ad Soyad"),
    ADDRESS("Adres")
}

data class RawSensitiveMatch(
    val type: SensitiveType,
    val rawValue: String,
    val range: IntRange
)

data class LabeledMatch(
    val type: SensitiveType,
    val lineIndex: Int,
    val charRange: IntRange
)

object SensitiveRuleEngine {

    private val trLocale = Locale.forLanguageTag("tr-TR")

    private val emailRegex = Regex("""[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}""")
    private val phoneRegex = Regex(
        """(?<!\d)(?:\+90[\s-]?|0[\s-]?)?\(?5\d{2}\)?[\s-]?\d{3}[\s-]?\d{2}[\s-]?\d{2}(?!\d)"""
    )
    private val ibanRegex = Regex("""TR\d{2}(?:\s?\d{4}){5}\s?\d{2}""", RegexOption.IGNORE_CASE)
    private val tcknRegex = Regex("""\b[1-9]\d{10}\b""")
    private val cardRegex = Regex("""\b(?:\d[ -]?){13,19}\b""")
    private val ipRegex = Regex(
        """\b(?:(?:25[0-5]|2[0-4]\d|[01]?\d\d?)\.){3}(?:25[0-5]|2[0-4]\d|[01]?\d\d?)\b"""
    )

    private val nameLabels = setOf(
        "ad soyad", "adı soyadı", "adınız soyadınız",
        "alıcı", "alıcı adı", "gönderen", "müşteri",
        "hesap sahibi", "kart sahibi"
    )

    private val addressLabels = setOf(
        "adres", "açık adres", "teslimat adresi",
        "fatura adresi", "ikametgah", "ikamet adresi"
    )

    private val addressContinuationCues = listOf(
        "mah", "sok", "sk.", "cad", "cd.", "blv", "bulvar",
        "no:", "no ", "kat", "daire", "d:", "apt", "/"
    )

    private val addressStructuralCues = listOf(
        "mah", "sok", "sk.", "cad", "cd.", "blv", "bulvar",
        "kat", "daire", "apt", "blok", "site", "/"
    )

    fun findMatches(text: String): List<RawSensitiveMatch> {
        val matches = mutableListOf<RawSensitiveMatch>()

        fun isContainedInExisting(range: IntRange): Boolean =
            matches.any { existing ->
                range.first >= existing.range.first && range.last <= existing.range.last
            }

        fun collect(regex: Regex, type: SensitiveType, validator: (String) -> Boolean = { true }) {
            regex.findAll(text).forEach { result ->
                if (!isContainedInExisting(result.range) && validator(result.value)) {
                    matches += RawSensitiveMatch(type, result.value, result.range)
                }
            }
        }

        collect(emailRegex, SensitiveType.EMAIL)
        collect(ibanRegex, SensitiveType.IBAN, ::isValidTurkishIban)
        collect(tcknRegex, SensitiveType.TCKN, ::isValidTckn)
        collect(cardRegex, SensitiveType.CREDIT_CARD, ::isValidLuhn)
        collect(phoneRegex, SensitiveType.PHONE)
        collect(ipRegex, SensitiveType.IP_ADDRESS)

        return matches
    }

    fun findLabeledMatches(lines: List<String>): List<LabeledMatch> {
        val results = mutableListOf<LabeledMatch>()
        var i = 0

        while (i < lines.size) {
            val rawLine = lines[i]
            val colonIdx = rawLine.indexOf(':')

            if (colonIdx > 0) {
                val label = normalizeLabel(rawLine.substring(0, colonIdx))
                val type = matchLabelType(label)

                if (type != null) {
                    val valueStart = rawLine.indexOfFirstAfter(colonIdx + 1)
                    if (valueStart != -1) {
                        results += LabeledMatch(type, i, valueStart until rawLine.length)
                        if (type == SensitiveType.ADDRESS) {
                            i += collectAddressContinuation(lines, i + 1, results)
                        }
                    } else if (i + 1 < lines.size && lines[i + 1].isNotBlank() && !isNewFieldHeader(lines[i + 1])) {
                        results += LabeledMatch(type, i + 1, lines[i + 1].indices)
                        if (type == SensitiveType.ADDRESS) {
                            i += collectAddressContinuation(lines, i + 2, results)
                        }
                        i++
                    }
                }
            } else {
                val type = matchLabel(rawLine)
                if (type != null && i + 1 < lines.size && lines[i + 1].isNotBlank() && !isNewFieldHeader(lines[i + 1])) {
                    results += LabeledMatch(type, i + 1, lines[i + 1].indices)
                    if (type == SensitiveType.ADDRESS) {
                        i += collectAddressContinuation(lines, i + 2, results)
                    }
                    i++
                }
            }
            i++
        }
        return results
    }

    fun matchLabel(raw: String): SensitiveType? = matchLabelType(normalizeLabel(raw))

    fun isNewFieldHeader(line: String): Boolean {
        val trimmed = line.trim()
        if (matchLabel(trimmed) != null) return true
        val colonIdx = trimmed.indexOf(':')
        if (colonIdx in 2..28) {
            val prefix = trimmed.substring(0, colonIdx).trim()
            if (matchLabel(prefix) != null) return true
            val lowerPrefix = prefix.lowercase(trLocale)
            if (lowerPrefix == "no" || lowerPrefix == "d" || lowerPrefix == "daire" || lowerPrefix == "kat") {
                return false
            }
            if (prefix.any { it.isDigit() } || addressStructuralCues.any { it in lowerPrefix }) {
                return false
            }
            val wordCount = prefix.split(Regex("""\s+""")).count { it.isNotEmpty() }
            if (wordCount in 1..4) return true
        }
        return false
    }

    fun isAddressContinuation(line: String): Boolean {
        val candidate = line.trim()
        if (candidate.length < 3 || isNewFieldHeader(candidate)) return false
        val lower = candidate.lowercase(trLocale)
        return addressContinuationCues.any { it in lower }
    }

    private fun collectAddressContinuation(
        lines: List<String>,
        startIndex: Int,
        out: MutableList<LabeledMatch>
    ): Int {
        var consumed = 0
        for (offset in 0..1) {
            val idx = startIndex + offset
            if (idx >= lines.size) break
            if (isAddressContinuation(lines[idx])) {
                out += LabeledMatch(SensitiveType.ADDRESS, idx, lines[idx].indices)
                consumed++
            } else {
                break
            }
        }
        return consumed
    }

    private fun matchLabelType(normalized: String): SensitiveType? = when (normalized) {
        in nameLabels -> SensitiveType.FULL_NAME
        in addressLabels -> SensitiveType.ADDRESS
        else -> null
    }

    private fun normalizeLabel(raw: String): String =
        raw.trim().trimEnd(':', '-', ' ').lowercase(trLocale)

    private fun String.indexOfFirstAfter(start: Int): Int {
        for (idx in start until length) {
            if (!this[idx].isWhitespace()) return idx
        }
        return -1
    }

    fun isValidTckn(raw: String): Boolean {
        val digits = raw.filter(Char::isDigit)
        if (digits.length != 11 || digits[0] == '0') return false
        val d = digits.map { it - '0' }
        val oddSum = d[0] + d[2] + d[4] + d[6] + d[8]
        val evenSum = d[1] + d[3] + d[5] + d[7]
        val tenth = ((oddSum * 7) - evenSum).mod(10)
        val eleventh = (0..9).sumOf { d[it] } % 10
        return d[9] == tenth && d[10] == eleventh
    }

    fun isValidTurkishIban(raw: String): Boolean {
        val clean = raw.replace(Regex("""\s"""), "").uppercase(Locale.ROOT)
        if (clean.length != 26 || !clean.startsWith("TR")) return false
        val rearranged = clean.drop(4) + clean.take(4)
        val numeric = buildString {
            for (ch in rearranged) {
                append(if (ch.isLetter()) (ch.code - 'A'.code + 10).toString() else ch)
            }
        }
        return BigInteger(numeric).mod(BigInteger.valueOf(97)) == BigInteger.ONE
    }

    fun isValidLuhn(raw: String): Boolean {
        val digits = raw.filter(Char::isDigit)
        if (digits.length !in 13..19) return false
        if (digits.all { it == digits[0] }) return false
        var sum = 0
        var alternate = false
        for (i in digits.length - 1 downTo 0) {
            var n = digits[i] - '0'
            if (alternate) {
                n *= 2
                if (n > 9) n -= 9
            }
            sum += n
            alternate = !alternate
        }
        return sum % 10 == 0
    }
}
