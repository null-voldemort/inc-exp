package com.example.core.money

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {

    @Test
    fun `toPaisa parses integers decimals commas taka sign spaces and Bengali digits`() {
        assertEquals(150000L, Money.toPaisa("1,500"))
        assertEquals(150050L, Money.toPaisa("৳ 1,500.5"))
        assertEquals(150025L, Money.toPaisa("1500.25"))
        assertEquals(123456L, Money.toPaisa("৳১,২৩৪.৫৬"))
        assertEquals(0L, Money.toPaisa("0"))
        assertEquals(Money.MAX_PAISA, Money.toPaisa("100000000"))
    }

    @Test
    fun `toPaisa rejects negative blank invalid precision and overflow`() {
        assertNull(Money.toPaisa(null))
        assertNull(Money.toPaisa(""))
        assertNull(Money.toPaisa("   "))
        assertNull(Money.toPaisa("-100"))
        assertNull(Money.toPaisa("10.123"))
        assertNull(Money.toPaisa("abc"))
        assertNull(Money.toPaisa("100000000.01"))
    }

    @Test
    fun `fromPaisa and formatBDT preserve exact integer arithmetic`() {
        assertEquals("0.00", Money.fromPaisa(0L))
        assertEquals("125.05", Money.fromPaisa(12505L))
        assertEquals("-45.90", Money.fromPaisa(-4590L))
        assertEquals("৳1,250.50", Money.formatBDT(125050L))
        assertEquals("+৳1,250.50", Money.formatBDT(125050L, showSign = true))
        assertEquals("-৳1,250.50", Money.formatBDT(-125050L, showSign = true))
        assertEquals("৳1.50L", Money.formatBDT(15_000_000L, compact = true))
        assertEquals("৳3.20L", Money.formatBDT(32_000_000L, compact = true))
        assertEquals("৳99.99L", Money.formatBDT(999_999_999L, compact = true))
        assertEquals("৳1.00Cr", Money.formatBDT(1_000_000_000L, compact = true))
        assertEquals("৳1.50Cr", Money.formatBDT(1_500_000_000L, compact = true))
        assertEquals("-৳3.20L", Money.formatBDT(-32_000_000L, compact = true))
    }
}
