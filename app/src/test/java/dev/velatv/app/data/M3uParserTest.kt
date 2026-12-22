package dev.velatv.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class M3uParserTest {

    @Test
    fun `parses extinf attributes and groups channels`() {
        val playlist = """
            #EXTM3U
            #EXTINF:-1 tvg-id="bbc1.uk" tvg-name="BBC One" tvg-logo="http://logo/bbc1.png" group-title="UK",BBC One HD
            http://example.com/live/bbc1.ts
            #EXTINF:-1 group-title="News",CNN
            http://example.com/live/cnn.ts
        """.trimIndent()

        val channels = M3uParser.parse(playlist)

        assertEquals(2, channels.size)
        with(channels[0]) {
            assertEquals("BBC One HD", name)
            assertEquals("http://example.com/live/bbc1.ts", streamUrl)
            assertEquals("UK", category)
            assertEquals("bbc1.uk", tvgId)
            assertEquals("http://logo/bbc1.png", logoUrl)
        }
        assertEquals("News", channels[1].category)
        assertNull(channels[1].tvgId)
    }

    @Test
    fun `uses extgrp when group-title is missing`() {
        val playlist = """
            #EXTINF:-1,Sports One
            #EXTGRP:Sports
            http://example.com/live/sports.ts
        """.trimIndent()

        val channels = M3uParser.parse(playlist)

        assertEquals(1, channels.size)
        assertEquals("Sports", channels[0].category)
        assertEquals("Sports One", channels[0].name)
    }

    @Test
    fun `applies default category and parses tvg-shift`() {
        val playlist = """
            #EXTVLCOPT:http-user-agent=test
            #EXTINF:-1 tvg-shift="+2",Shifted Channel
            http://example.com/live/shifted.ts
        """.trimIndent()

        val channels = M3uParser.parse(playlist)

        assertEquals(1, channels.size)
        assertEquals("Uncategorized", channels[0].category)
        assertEquals(2, channels[0].epgShiftHours)
    }

    @Test
    fun `ignores comments and blank lines`() {
        val channels = M3uParser.parse("#EXTM3U\n\n# a comment\n\n")

        assertTrue(channels.isEmpty())
    }
}
