package dev.velatv.app.data

import dev.velatv.app.model.Channel
import dev.velatv.app.model.EpgProgramme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EpgIndexTest {

    private val hour = 60L * 60L * 1000L
    private val base = 1_000_000_000_000L

    private fun channel(tvgId: String?, shift: Int = 0) = Channel(
        id = "c1",
        name = "Channel",
        streamUrl = "http://example.com/stream",
        tvgId = tvgId,
        epgShiftHours = shift,
    )

    private val programmes = listOf(
        EpgProgramme("bbc1", "Morning News", base, base + hour),
        EpgProgramme("bbc1", "Breakfast", base + hour, base + 2 * hour),
        EpgProgramme("bbc1", "Lunch", base + 3 * hour, base + 4 * hour),
        EpgProgramme("other", "Other Show", base, base + hour),
    )

    @Test
    fun `now playing picks programme covering current time`() {
        val index = EpgIndex(programmes)

        assertEquals("Breakfast", index.nowPlaying(channel("bbc1"), base + hour + 60_000L)?.title)
        assertNull(index.nowPlaying(channel("bbc1"), base + 2 * hour + 60_000L))
    }

    @Test
    fun `next up returns the following programme`() {
        val index = EpgIndex(programmes)

        assertEquals("Breakfast", index.nextUp(channel("bbc1"), base + 60_000L)?.title)
        assertEquals("Lunch", index.nextUp(channel("bbc1"), base + hour + 60_000L)?.title)
    }

    @Test
    fun `programmes for excludes finished shows and applies shift`() {
        val index = EpgIndex(programmes)

        val upcoming = index.programmesFor(channel("bbc1"), base + hour, limit = 10)
        assertEquals(listOf("Breakfast", "Lunch"), upcoming.map { it.title })

        val shifted = index.programmesFor(channel("bbc1", shift = 2), base + hour, limit = 10)
        assertEquals(listOf("Morning News", "Breakfast", "Lunch"), shifted.map { it.title })
        assertEquals(base + 2 * hour, shifted.first().startUtcMillis)
    }

    @Test
    fun `channels without tvg id or unknown ids have no epg`() {
        val index = EpgIndex(programmes)

        assertTrue(index.programmesFor(channel(null), base, limit = 5).isEmpty())
        assertNull(index.nowPlaying(channel("missing"), base))
        assertTrue(index.programmesFor(channel("missing"), base, limit = 5).isEmpty())
    }

    @Test
    fun `empty index reports empty`() {
        assertTrue(EpgIndex().isEmpty)
        assertTrue(EpgIndex(programmes).isEmpty.not())
    }
}
