package dev.velatv.app.data

import dev.velatv.app.model.Channel
import dev.velatv.app.model.EpgProgramme
import dev.velatv.app.model.Playlist
import dev.velatv.app.model.PlaylistKind
import okhttp3.OkHttpClient
import okhttp3.Request

class CatalogRepository(
    private val http: OkHttpClient = defaultHttpClient(),
    private val xtream: XtreamClient = XtreamClient(http),
) {

    fun loadChannels(playlist: Playlist): List<Channel> = when (playlist.kind) {
        PlaylistKind.M3U -> {
            val url = playlist.url?.takeIf { it.isNotBlank() }
                ?: error("Playlist URL is missing")
            M3uParser.parse(fetchText(url))
        }

        PlaylistKind.XTREAM -> xtream.fetchLiveChannels(playlist)
    }

    fun loadXmltvEpg(playlist: Playlist): List<EpgProgramme> {
        val url = epgUrlFor(playlist) ?: return emptyList()
        val request = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code} loading EPG")
            return XmltvParser.parse(response.body.byteStream())
        }
    }

    /**
     * Explicit XMLTV URL when the user supplied one, otherwise Xtream's standard
     * `/xmltv.php` endpoint derived from the account credentials.
     */
    fun epgUrlFor(playlist: Playlist): String? {
        playlist.epgUrl?.takeIf { it.isNotBlank() }?.let { return it }
        if (playlist.kind == PlaylistKind.XTREAM && !playlist.server.isNullOrBlank()) {
            return xtream.xmltvUrl(playlist)
        }
        return null
    }

    private fun fetchText(url: String): String {
        val request = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code} loading playlist")
            return response.body.string()
        }
    }
}
