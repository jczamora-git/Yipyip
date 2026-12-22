package com.jeizi.youprem.core.design

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FormattersTest {

    @Test
    fun formatDurationSeconds_formatsMinutesAndHours() {
        assertEquals("0:00", Formatters.formatDurationSeconds(0))
        assertEquals("0:00", Formatters.formatDurationSeconds(-5))
        assertEquals("0:42", Formatters.formatDurationSeconds(42))
        assertEquals("3:05", Formatters.formatDurationSeconds(185))
        assertEquals("1:02:03", Formatters.formatDurationSeconds(3723))
    }

    @Test
    fun formatDurationMillis_truncatesToWholeSeconds() {
        assertEquals("0:00", Formatters.formatDurationMillis(-100))
        assertEquals("1:30", Formatters.formatDurationMillis(90_900))
    }

    @Test
    fun formatViewCount_handlesRangesAndUnknown() {
        assertNull(Formatters.formatViewCount(-1))
        assertEquals("0 views", Formatters.formatViewCount(0))
        assertEquals("1 view", Formatters.formatViewCount(1))
        assertEquals("999 views", Formatters.formatViewCount(999))
        assertEquals("1.5K views", Formatters.formatViewCount(1_500))
        assertEquals("2.3M views", Formatters.formatViewCount(2_340_000))
        assertEquals("1.2B views", Formatters.formatViewCount(1_200_000_000))
    }
}
