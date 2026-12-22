package dev.velatv.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class FormattingTest {

    private val minute = 60_000L
    private val hour = 60L * minute
    private val day = 24L * hour

    @Test
    fun `formatAge handles seconds minutes hours and days`() {
        assertEquals("just now", formatAge(0L))
        assertEquals("just now", formatAge(59_000L))
        assertEquals("1m ago", formatAge(minute))
        assertEquals("59m ago", formatAge(59L * minute + 59_000L))
        assertEquals("1h ago", formatAge(hour))
        assertEquals("12h ago", formatAge(12L * hour))
        assertEquals("1d ago", formatAge(day))
        assertEquals("3d ago", formatAge(3L * day + 5L * hour))
        assertEquals("just now", formatAge(-5_000L))
    }

    @Test
    fun `formatDuration renders minutes and hours compactly`() {
        assertEquals("45m", formatDuration(0L, 45L * minute))
        assertEquals("1h", formatDuration(0L, hour))
        assertEquals("1h 30m", formatDuration(0L, 90L * minute))
        assertEquals("0m", formatDuration(0L, 0L))
        assertEquals("0m", formatDuration(100L, 50L))
    }
}
