package dev.velatv.app.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalNetworkTest {

    @Test
    fun privateIpv4RangesAreLocal() {
        listOf(
            "10.0.2.2",
            "172.16.0.1",
            "172.31.255.254",
            "192.168.1.20",
            "169.254.10.3",
            "100.64.0.7",
        ).forEach { assertTrue("$it should be local", LocalNetwork.isLocalHost(it)) }
    }

    @Test
    fun publicIpv4AndLoopbackAreNotLocal() {
        listOf(
            "8.8.8.8",
            "172.15.0.1",
            "172.32.0.1",
            "192.169.0.1",
            "1.1.1.1",
            "127.0.0.1",
            "localhost",
            "300.1.1.1",
        ).forEach { assertFalse("$it should not be local", LocalNetwork.isLocalHost(it)) }
    }

    @Test
    fun mdnsAndSingleLabelHostnamesAreLocal() {
        listOf("nas.local", "tv.local.", "box.lan", "media.home.arpa", "homeserver").forEach {
            assertTrue("$it should be local", LocalNetwork.isLocalHost(it))
        }
        listOf("example.com", "guide.example.org").forEach {
            assertFalse("$it should not be local", LocalNetwork.isLocalHost(it))
        }
    }

    @Test
    fun ipv6UniqueLocalAndLinkLocalAreLocal() {
        listOf("fd00::1", "fc12::abcd", "fe80::1", "febf::1", "::ffff:192.168.0.5").forEach {
            assertTrue("$it should be local", LocalNetwork.isLocalHost(it))
        }
        listOf("::1", "2001:4860:4860::8888").forEach {
            assertFalse("$it should not be local", LocalNetwork.isLocalHost(it))
        }
    }

    @Test
    fun urlsAreClassifiedByHost() {
        assertTrue(LocalNetwork.isLocalUrl("http://192.168.1.50:8080/playlist.m3u"))
        assertTrue(LocalNetwork.isLocalUrl("http://nas.local/epg.xml"))
        assertFalse(LocalNetwork.isLocalUrl("https://iptv.example.com/live.m3u8"))
        assertFalse(LocalNetwork.isLocalUrl("not a url"))
        assertFalse(LocalNetwork.isLocalUrl(null))
        assertFalse(LocalNetwork.isLocalUrl(""))
    }
}
