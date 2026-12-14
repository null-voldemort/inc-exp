package com.example.core.time

import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale

data class DateRangeResult(
    val from: String,
    val to: String,
    val label: String,
)

object DhakaTime {
    val DHAKA_ZONE: ZoneId = ZoneId.of("Asia/Dhaka")

    private val ISO_DATE_STRICT = DateTimeFormatter.ofPattern("uuuu-MM-dd", Locale.US)
        .withResolverStyle(ResolverStyle.STRICT)
    private val MONTH_KEY_STRICT = DateTimeFormatter.ofPattern("uuuu-MM", Locale.US)
        .withResolverStyle(ResolverStyle.STRICT)
    private val SHORT_DATE_FMT = DateTimeFormatter.ofPattern("dd MMM uuuu", Locale.UK)
    private val SHORT_MONTH_FMT = DateTimeFormatter.ofPattern("MMM uuuu", Locale.US)
    private val LONG_MONTH_FMT = DateTimeFormatter.ofPattern("MMMM uuuu", Locale.US)
    private val STAMP_FMT = DateTimeFormatter.ofPattern("dd MMM uuuu, hh:mm a", Locale.US)

    fun today(clock: Clock = Clock.system(DHAKA_ZONE)): String =
        LocalDate.now(clock.withZone(DHAKA_ZONE)).toString()

    fun currentMonth(clock: Clock = Clock.system(DHAKA_ZONE)): String =
        YearMonth.now(clock.withZone(DHAKA_ZONE)).toString()

    fun isValidIsoDate(value: String?): Boolean {
        if (value.isNullOrBlank() || value.length != 10) return false
        return try {
            LocalDate.parse(value, ISO_DATE_STRICT)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun isValidMonthKey(value: String?): Boolean {
        if (value.isNullOrBlank() || value.length != 7) return false
        return try {
            YearMonth.parse(value, MONTH_KEY_STRICT)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun addDays(isoDate: String, deltaDays: Long): String {
        val dt = LocalDate.parse(isoDate, ISO_DATE_STRICT)
        return dt.plusDays(deltaDays).toString()
    }

    /**
     * Week runs Saturday to Friday, matching `weekRangeOf` in `src/utils/ledger.ts`.
     */
    fun weekRangeOf(isoDate: String): DateRangeResult {
        val dt = LocalDate.parse(isoDate, ISO_DATE_STRICT)
        val daysSinceSat = when (dt.dayOfWeek) {
            DayOfWeek.SATURDAY -> 0L
            DayOfWeek.SUNDAY -> 1L
            DayOfWeek.MONDAY -> 2L
            DayOfWeek.TUESDAY -> 3L
            DayOfWeek.WEDNESDAY -> 4L
            DayOfWeek.THURSDAY -> 5L
            DayOfWeek.FRIDAY -> 6L
        }
        val from = dt.minusDays(daysSinceSat).toString()
        val to = dt.minusDays(daysSinceSat).plusDays(6).toString()
        return DateRangeResult(from, to, "${formatShortDate(from)} – ${formatShortDate(to)}")
    }

    fun monthRangeOf(monthKey: String): DateRangeResult {
        val ym = YearMonth.parse(monthKey, MONTH_KEY_STRICT)
        val from = ym.atDay(1).toString()
        val to = ym.atEndOfMonth().toString()
        return DateRangeResult(from, to, ym.format(LONG_MONTH_FMT))
    }

    fun yearRangeOf(year: Int): DateRangeResult {
        return DateRangeResult("$year-01-01", "$year-12-31", "Year $year")
    }

    fun shiftMonthKey(monthKey: String, deltaMonths: Long): String {
        val ym = YearMonth.parse(monthKey, MONTH_KEY_STRICT)
        return ym.plusMonths(deltaMonths).toString()
    }

    fun formatShortDate(isoDate: String): String {
        if (!isValidIsoDate(isoDate)) return isoDate
        return LocalDate.parse(isoDate, ISO_DATE_STRICT).format(SHORT_DATE_FMT)
    }

    fun formatMonthLabel(monthKey: String): String {
        if (!isValidMonthKey(monthKey)) return monthKey
        return YearMonth.parse(monthKey, MONTH_KEY_STRICT).format(SHORT_MONTH_FMT)
    }

    fun formatStamp(isoUtc: String): String {
        if (isoUtc.isBlank()) return ""
        return try {
            Instant.parse(isoUtc).atZone(DHAKA_ZONE).format(STAMP_FMT)
        } catch (_: Exception) {
            isoUtc
        }
    }
}
