package dev.velatv.app.data

import android.content.Context
import org.json.JSONArray

/** How video is fitted inside the player surface. */
enum class VideoScaleMode(val label: String) {
    FIT("Fit"),
    ZOOM("Zoom"),
    STRETCH("Stretch");

    fun next(): VideoScaleMode = entries[(ordinal + 1) % entries.size]
}

/**
 * Local favorites and recently watched channels.
 * Channels are identified by their stream URL, which is stable across playlist reloads.
 *
 * Stream URLs can embed Xtream usernames and passwords, so favourites and recents are sealed
 * with [KeystoreCipher] before being stored. The aspect-ratio preference is not sensitive and
 * stays readable in SharedPreferences.
 */
class UserDataStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("vela_user_data", Context.MODE_PRIVATE)

    fun favorites(): Set<String> {
        val stored = prefs.all[KEY_FAVORITES] ?: return emptySet()
        if (stored is Set<*>) {
            // Older versions stored favourites as a plain StringSet: seal and migrate them.
            val legacy = stored.mapNotNull { it as? String }.filter { it.isNotBlank() }
            writeList(KEY_FAVORITES, legacy)
            return legacy.toSet()
        }
        return readList(KEY_FAVORITES).toSet()
    }

    fun toggleFavorite(key: String): Set<String> {
        val updated = favorites().toMutableSet()
        if (!updated.add(key)) updated.remove(key)
        writeList(KEY_FAVORITES, updated.toList())
        return updated
    }

    fun recents(): List<String> = readList(KEY_RECENTS)

    fun recordRecent(key: String) {
        val updated = (listOf(key) + recents().filterNot { it == key }).take(MAX_RECENTS)
        writeList(KEY_RECENTS, updated)
    }

    /** Player aspect-ratio mode (Fit / Zoom / Stretch), remembered across sessions. */
    fun videoScaleMode(): VideoScaleMode =
        prefs.getString(KEY_SCALE_MODE, null)
            ?.let { saved -> VideoScaleMode.entries.firstOrNull { it.name == saved } }
            ?: VideoScaleMode.FIT

    fun setVideoScaleMode(mode: VideoScaleMode) {
        prefs.edit().putString(KEY_SCALE_MODE, mode.name).apply()
    }

    private fun readList(key: String): List<String> {
        val stored = prefs.all[key] as? String ?: return emptyList()
        val json = KeystoreCipher.open(stored)
        if (json != null) return parseList(json)
        // Plain JSON array written by an older version: seal it now.
        if (!stored.trimStart().startsWith("[")) return emptyList()
        val legacy = parseList(stored)
        writeList(key, legacy)
        return legacy
    }

    private fun writeList(key: String, values: List<String>) {
        prefs.edit().putString(key, KeystoreCipher.seal(JSONArray(values).toString())).apply()
    }

    private fun parseList(json: String): List<String> = try {
        val array = JSONArray(json)
        (0 until array.length()).mapNotNull { index ->
            array.optString(index).takeIf { it.isNotBlank() }
        }
    } catch (_: Exception) {
        emptyList()
    }

    private companion object {
        const val KEY_FAVORITES = "favorites"
        const val KEY_RECENTS = "recents"
        const val KEY_SCALE_MODE = "video_scale_mode"
        const val MAX_RECENTS = 50
    }
}
