package dev.velatv.app.data

import android.content.Context
import dev.velatv.app.model.Playlist
import dev.velatv.app.model.PlaylistKind
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persists playlists (M3U URLs, Xtream servers, usernames and passwords, guide URLs).
 * The JSON payload is sealed with [KeystoreCipher] before it is written to SharedPreferences.
 */
class PlaylistStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("vela_playlists", Context.MODE_PRIVATE)

    fun load(): List<Playlist> {
        val stored = prefs.all[KEY_PLAYLISTS] as? String ?: return emptyList()
        val raw = KeystoreCipher.open(stored) ?: migrateLegacy(stored) ?: return emptyList()
        return try {
            JSONArray(raw).objects().mapNotNull { obj ->
                val id = obj.optString("id")
                val name = obj.optString("name")
                if (id.isBlank()) return@mapNotNull null
                Playlist(
                    id = id,
                    name = name.ifBlank { "Playlist" },
                    kind = runCatching { PlaylistKind.valueOf(obj.optString("kind")) }
                        .getOrDefault(PlaylistKind.M3U),
                    url = obj.optString("url").takeIf { it.isNotBlank() },
                    server = obj.optString("server").takeIf { it.isNotBlank() },
                    username = obj.optString("username").takeIf { it.isNotBlank() },
                    password = obj.optString("password").takeIf { it.isNotBlank() },
                    epgUrl = obj.optString("epgUrl").takeIf { it.isNotBlank() },
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun save(playlists: List<Playlist>) {
        val array = JSONArray()
        playlists.forEach { p ->
            array.put(
                JSONObject()
                    .put("id", p.id)
                    .put("name", p.name)
                    .put("kind", p.kind.name)
                    .put("url", p.url.orEmpty())
                    .put("server", p.server.orEmpty())
                    .put("username", p.username.orEmpty())
                    .put("password", p.password.orEmpty())
                    .put("epgUrl", p.epgUrl.orEmpty()),
            )
        }
        prefs.edit().putString(KEY_PLAYLISTS, KeystoreCipher.seal(array.toString())).apply()
    }

    /**
     * Versions before 1.0.0 stored the playlist JSON in plain text. Seal and overwrite it on the
     * first read so upgraded installs do not lose their playlists or keep plaintext credentials.
     */
    private fun migrateLegacy(stored: String): String? {
        if (!stored.trimStart().startsWith("[")) return null
        val valid = runCatching { JSONArray(stored) }.getOrNull() ?: return null
        prefs.edit().putString(KEY_PLAYLISTS, KeystoreCipher.seal(valid.toString())).apply()
        return valid.toString()
    }

    private companion object {
        const val KEY_PLAYLISTS = "playlists"
    }
}
