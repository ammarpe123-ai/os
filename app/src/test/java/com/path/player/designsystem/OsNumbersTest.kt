package com.path.player.designsystem

import org.junit.Assert.assertEquals
import org.junit.Test

class OsNumbersTest {

    @Test
    fun `ascii digits become persian digits`() {
        assertEquals("۰۱۲۳۴۵۶۷۸۹", OsNumbers.toPersian("0123456789"))
        assertEquals("نسخهٔ ۴", OsNumbers.toPersian("نسخهٔ 4"))
        assertEquals("", OsNumbers.toPersian(""))
    }

    @Test
    fun `counts and percentages use persian digits`() {
        assertEquals("۰", OsNumbers.count(0))
        assertEquals("۱۲۳۴", OsNumbers.count(1234))
        assertEquals("۹۰۰۰۰۰۰۰۰۰", OsNumbers.count(9_000_000_000L))
        assertEquals("۷۵٪", OsNumbers.percent(75))
        assertEquals("۵۰٪", OsNumbers.percent(0.5f))
        assertEquals("۲ از ۵", OsNumbers.step(2, 5))
    }

    @Test
    fun `file sizes use persian digits and persian unit words`() {
        assertEquals("۵۱۲ بایت", OsNumbers.size(512))
        assertEquals("۱٫۰ کیلوبایت", OsNumbers.size(1024))
        assertEquals("۱٫۵ مگابایت", OsNumbers.size((1.5 * 1024 * 1024).toLong()))
        assertEquals("۲٫۰ گیگابایت", OsNumbers.size(2L * 1024 * 1024 * 1024))
    }

    @Test
    fun `negative values are clamped instead of rendering a minus sign`() {
        assertEquals("۰", OsNumbers.count(-3))
        assertEquals("۰ بایت", OsNumbers.size(-100))
    }
}
