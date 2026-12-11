package com.example.core.time

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class DhakaTimeTest {

    @Test
    fun `today and currentMonth follow Asia Dhaka offset`() {
        // 2026-04-09T20:00:00Z is already 2026-04-10T02:00:00+06:00 in Dhaka
        val clock = Clock.fixed(Instant.parse("2026-04-09T20:00:00Z"), ZoneOffset.UTC)
        assertEquals("2026-04-10", DhakaTime.today(clock))
        assertEquals("2026-04", DhakaTime.currentMonth(clock))
    }

    @Test
    fun `weekRangeOf runs Saturday through Friday`() {
        // 2026-04-12 is Sunday -> Saturday 2026-04-11 to Friday 2026-04-17
        val sundayRange = DhakaTime.weekRangeOf("2026-04-12")
        assertEquals("2026-04-11", sundayRange.from)
        assertEquals("2026-04-17", sundayRange.to)

        // 2026-04-11 is Saturday -> Saturday 2026-04-11 to Friday 2026-04-17
        val saturdayRange = DhakaTime.weekRangeOf("2026-04-11")
        assertEquals("2026-04-11", saturdayRange.from)
        assertEquals("2026-04-17", saturdayRange.to)
    }

    @Test
    fun `monthRangeOf and date validators enforce strict calendar validity`() {
        val febLeap = DhakaTime.monthRangeOf("2024-02")
        assertEquals("2024-02-01", febLeap.from)
        assertEquals("2024-02-29", febLeap.to)

        assertTrue(DhakaTime.isValidIsoDate("2026-04-10"))
        assertFalse(DhakaTime.isValidIsoDate("2026-02-30"))
        assertTrue(DhakaTime.isValidMonthKey("2026-04"))
        assertFalse(DhakaTime.isValidMonthKey("2026-13"))
    }
}
