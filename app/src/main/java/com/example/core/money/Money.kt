package com.example.core.money

import java.text.NumberFormat
import java.util.Locale

object Money {
    const val MAX_PAISA: Long = 10_000_000_000L

    private val BENGALI_DIGITS = mapOf(
        '০' to '0',
        '১' to '1',
        '২' to '2',
        '৩' to '3',
        '৪' to '4',
        '৫' to '5',
        '৬' to '6',
        '৭' to '7',
        '৮' to '8',
        '৯' to '9',
    )

    private val AMOUNT_REGEX = Regex("^\\d+(\\.\\d{1,2})?$")

    /**
     * Exact integer paisa parsing matching `src/utils/money.ts` (`toPaisa`).
     * Strips `৳`, commas, spaces, converts Bengali digits `০-৯`, and rejects negatives or > 2 decimals.
     */
    fun toPaisa(raw: String?): Long? {
        if (raw == null) return null
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            when {
                ch == '৳' || ch == ',' || ch.isWhitespace() -> Unit
                ch in BENGALI_DIGITS -> sb.append(BENGALI_DIGITS[ch])
                else -> sb.append(ch)
            }
        }
        val cleaned = sb.toString()
        if (cleaned.isEmpty() || !AMOUNT_REGEX.matches(cleaned)) return null
        val parts = cleaned.split('.')
        val whole = parts[0].toLongOrNull() ?: return null
        val fracStr = parts.getOrNull(1).orEmpty().padEnd(2, '0')
        val frac = fracStr.toLongOrNull() ?: return null
        if (whole > Long.MAX_VALUE / 100L) return null
        val paisa = whole * 100L + frac
        if (paisa < 0L || paisa > MAX_PAISA) return null
        return paisa
    }

    /**
     * Exact integer paisa formatting without floating-point arithmetic (`fromPaisa`).
     */
    fun fromPaisa(paisa: Long): String {
        val neg = paisa < 0L
        val abs = if (paisa == Long.MIN_VALUE) Long.MAX_VALUE else kotlin.math.abs(paisa)
        val whole = abs / 100L
        val cents = (abs % 100L).toString().padStart(2, '0')
        return "${if (neg) "-" else ""}$whole.$cents"
    }

    fun formatBDT(paisa: Long, showSign: Boolean = false, compact: Boolean = false): String {
        val neg = paisa < 0L
        val abs = if (paisa == Long.MIN_VALUE) Long.MAX_VALUE else kotlin.math.abs(paisa)
        val sign = when {
            neg -> "-"
            showSign && paisa > 0L -> "+"
            else -> ""
        }
        if (compact && abs >= 1_000_000_000L) {
            // 1 crore BDT = 10,000,000 BDT = 1,000,000,000 paisa.
            val croreHundredths = abs / 10_000_000L
            val wholeCr = croreHundredths / 100L
            val fracCr = (croreHundredths % 100L).toString().padStart(2, '0')
            return "${sign}৳$wholeCr.${fracCr}Cr"
        }
        if (compact && abs >= 10_000_000L) {
            // 1 lakh BDT = 100,000 BDT = 10,000,000 paisa.
            val lakhHundredths = abs / 100_000L
            val wholeLakh = lakhHundredths / 100L
            val fracLakh = (lakhHundredths % 100L).toString().padStart(2, '0')
            return "${sign}৳$wholeLakh.${fracLakh}L"
        }
        val whole = abs / 100L
        val cents = (abs % 100L).toString().padStart(2, '0')
        val formattedWhole = NumberFormat.getIntegerInstance(Locale.US).format(whole)
        return "${sign}৳$formattedWhole.$cents"
    }

    fun formatDeltaBDT(deltaPaisa: Long): String {
        if (deltaPaisa == 0L) return "৳0.00"
        return formatBDT(deltaPaisa, showSign = true)
    }

    fun sanitizePositiveAmountInput(raw: String): String {
        val out = StringBuilder(raw.length)
        var seenDot = false
        var fracDigits = 0
        for (ch in raw) {
            val mapped = BENGALI_DIGITS[ch] ?: ch
            when {
                mapped == '-' || mapped == '−' || mapped == '–' || mapped == '—' -> Unit
                mapped.isDigit() -> {
                    if (seenDot) {
                        if (fracDigits < 2) {
                            out.append(mapped)
                            fracDigits++
                        }
                    } else {
                        out.append(mapped)
                    }
                }
                mapped == '.' && !seenDot -> {
                    seenDot = true
                    if (out.isEmpty()) out.append('0')
                    out.append('.')
                }
            }
        }
        return out.toString()
    }
}
