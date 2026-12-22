package dev.velatv.app.data

import android.util.Base64
import dev.velatv.app.model.Category
import dev.velatv.app.model.Channel
import dev.velatv.app.model.EpgProgramme
import dev.velatv.app.model.Playlist
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Client for the widely deployed Xtream Codes player_api.php endpoints.
 */
class XtreamClient(private val http: OkHttpClient = defaultHttpClient()) {

    fun fetchLiveCategories(playlist: Playlist): List<Category> {
        val array = JSONArray(get(apiUrl(playlist, "action=get_live_categories")))
        return array.objects().mapNotNull { obj ->
            val id = obj.optString("category_id")
            if (id.isBlank()) null
            else Category(id, obj.optString("category_name").ifBlank { "Category $id" })
        }
    }

    fun fetchLiveChannels(playlist: Playlist): List<Channel> {
        val categories = fetchLiveCategories(playlist).associate { it.id to it.name }
        val array = JSONArray(get(apiUrl(playlist, "action=get_live_streams")))
        return array.objects().mapNotNull { obj ->
            val streamId = obj.optString("stream_id")
            if (streamId.isBlank()) return@mapNotNull null
            Channel(
                id = "xtream-$streamId",
                name = obj.optString("name").ifBlank { "Channel $streamId" },
                streamUrl = streamUrl(playlist, streamId),
                logoUrl = obj.optString("stream_icon").takeIf { it.isNotBlank() },
                category = categories[obj.optString("category_id")] ?: "Uncategorized",
                tvgId = obj.optString("epg_channel_id").takeIf { it.isNotBlank() },
            )
        }
    }

    fun streamUrl(playlist: Playlist, streamId: String, extension: String = "ts"): String {
        val base = buildBase(playlist.server.orEmpty())
        return "$base/live/${enc(playlist.username)}/${enc(playlist.password)}/$streamId.$extension"
    }

    fun fetchShortEpg(playlist: Playlist, streamId: String): List<EpgProgramme> {
        val body = get(apiUrl(playlist, "action=get_short_epg&stream_id=$streamId&limit=12"))
        val listings = JSONObject(body).optJSONArray("epg_listings") ?: return emptyList()
        return listings.objects().mapNotNull { obj ->
            val start = parseXtreamTime(obj.optString("start"))
            val end = parseXtreamTime(obj.optString("end"))
            if (start <= 0L || end <= 0L) return@mapNotNull null
            EpgProgramme(
                channelId = streamId,
                title = decodeBase64OrPlain(obj.optString("title")).ifBlank { "Untitled" },
                startUtcMillis = start,
                endUtcMillis = end,
                description = decodeBase64OrPlain(obj.optString("description")).takeIf { it.isNotBlank() },
            )
        }
    }

    fun buildBase(server: String): String {
        val trimmed = server.trim().trimEnd('/')
        return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) trimmed
        else "http://$trimmed"
    }

    /** Standard Xtream XMLTV endpoint for the account. */
    fun xmltvUrl(playlist: Playlist): String {
        val base = buildBase(playlist.server.orEmpty())
        return "$base/xmltv.php?username=${enc(playlist.username)}&password=${enc(playlist.password)}"
    }

    private fun apiUrl(playlist: Playlist, query: String): String {
        val base = buildBase(playlist.server.orEmpty())
        return "$base/player_api.php?username=${enc(playlist.username)}" +
            "&password=${enc(playlist.password)}&$query"
    }

    private fun get(url: String): String {
        val request = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code}")
            return response.body.string()
        }
    }

    private fun enc(value: String?): String =
        URLEncoder.encode(value.orEmpty(), "UTF-8").replace("+", "%20")

    private fun decodeBase64OrPlain(value: String): String {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return ""
        return try {
            val bytes = Base64.decode(trimmed, Base64.DEFAULT)
            val decoded = String(bytes, Charsets.UTF_8)
            if (decoded.isNotBlank() && decoded.all { it.isLetterOrDigit() || it.isWhitespace() || it in ".,:;!?()[]&'\"-+/%$#@_*" }) {
                decoded.trim()
            } else trimmed
        } catch (_: Exception) {
            trimmed
        }
    }

    private fun parseXtreamTime(raw: String): Long {
        if (raw.isBlank()) return 0L
        val format = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        format.timeZone = TimeZone.getTimeZone("UTC")
        return try {
            format.parse(raw.trim())?.time ?: 0L
        } catch (_: Exception) {
            0L
        }
    }
}
