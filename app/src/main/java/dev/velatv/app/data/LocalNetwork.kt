package dev.velatv.app.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import dev.velatv.app.model.Playlist
import dev.velatv.app.model.PlaylistKind
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Local Network Protection: from Android 17 (API 37) on, apps may only reach hosts on the
 * local network after the user grants the runtime permission ACCESS_LOCAL_NETWORK. Without
 * it, connections to LAN addresses silently time out.
 *
 * IPTV playlists, XMLTV guides and streams very often live on the local network (a NAS, a
 * router, an xteve/Threadfin box, ...), so Vela TV asks for the permission on demand,
 * right before a local URL is used, instead of at first launch.
 */
object LocalNetwork {
    const val PERMISSION = Manifest.permission.ACCESS_LOCAL_NETWORK

    /** True on Android 17+, where access to local network hosts is gated by a runtime permission. */
    val isEnforced: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN

    /** True when local network access is either not needed on this OS version or already granted. */
    fun isGranted(context: Context): Boolean =
        !isEnforced ||
            ContextCompat.checkSelfPermission(context, PERMISSION) == PackageManager.PERMISSION_GRANTED

    /** True when the playlist source or its guide URL points at a local-network host. */
    fun playlistNeedsPermission(playlist: Playlist): Boolean =
        isLocalUrl(playlist.url) ||
            isLocalUrl(playlist.epgUrl) ||
            (playlist.kind == PlaylistKind.XTREAM && isLocalUrl(playlist.server))

    /** Parses [url] and reports whether its host is on the local network. Non-URLs return false. */
    fun isLocalUrl(url: String?): Boolean {
        val host = url?.trim()?.toHttpUrlOrNull()?.host ?: return false
        return isLocalHost(host)
    }

    /**
     * Classification for hostnames and IP literals without touching DNS:
     * RFC1918 / link-local / CGNAT IPv4, ULA and link-local IPv6, `.local`-style names and
     * single-label hostnames (which are resolved via mDNS / search domains). Loopback
     * (127.0.0.0/8, ::1, localhost) is exempt because it never leaves the device.
     */
    internal fun isLocalHost(host: String): Boolean {
        val h = host.lowercase().trimEnd('.')
        if (h.isEmpty() || h == "localhost" || h.endsWith(".localhost")) return false
        if (LOCAL_SUFFIXES.any { h.endsWith(it) }) return true
        if (h.contains(':')) return isLocalIpv6(h)
        if (h.contains('.')) return parseIpv4(h)?.let(::isLocalIpv4) ?: false
        // A bare hostname (no dot) is resolved via mDNS / local search domains.
        return true
    }

    private fun parseIpv4(host: String): List<Int>? {
        val parts = host.split('.')
        if (parts.size != 4) return null
        return parts.map { part ->
            if (part.isEmpty() || part.length > 3 || !part.all { it in '0'..'9' }) return null
            if (part.length > 1 && part.startsWith('0')) return null
            part.toInt().takeIf { it in 0..255 } ?: return null
        }
    }

    private fun isLocalIpv4(o: List<Int>): Boolean {
        val a = o[0]
        val b = o[1]
        return a == 10 ||
            (a == 172 && b in 16..31) ||
            (a == 192 && b == 168) ||
            (a == 169 && b == 254) ||
            (a == 100 && b in 64..127)
    }

    private fun isLocalIpv6(host: String): Boolean {
        val addr = host.removePrefix("[").removeSuffix("]")
        if (addr == "::1" || addr == "::") return false
        if (addr.startsWith("::ffff:")) return isLocalHost(addr.removePrefix("::ffff:"))
        val first = addr.substringBefore(':')
        // fc00::/7 unique local addresses (fc.. / fd..) and fe80::/10 link-local (fe8. - feb.).
        return first.startsWith("fc") || first.startsWith("fd") ||
            first.startsWith("fe8") || first.startsWith("fe9") ||
            first.startsWith("fea") || first.startsWith("feb")
    }

    private val LOCAL_SUFFIXES = listOf(".local", ".lan", ".home.arpa", ".internal")
}
