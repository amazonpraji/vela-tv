package dev.velatv.app.data

import android.content.Context
import dev.velatv.app.model.EpgProgramme
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Parsed EPG stored on disk together with the time it was fetched. */
data class CachedEpg(
    val programmes: List<EpgProgramme>,
    val fetchedAt: Long,
) {
    fun ageMillis(now: Long = System.currentTimeMillis()): Long = (now - fetchedAt).coerceAtLeast(0L)
}

/**
 * Disk cache for parsed XMLTV programmes, one compact JSON file per playlist.
 * The file's modification time doubles as the fetch timestamp.
 */
class EpgCache(context: Context) {

    private val dir = File(context.applicationContext.filesDir, "epg").apply { mkdirs() }

    fun read(playlistId: String): CachedEpg? {
        val file = fileFor(playlistId)
        if (!file.isFile) return null
        return try {
            val array = JSONArray(file.readText())
            val programmes = ArrayList<EpgProgramme>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val channelId = obj.optString("c")
                val start = obj.optLong("s", -1L)
                val end = obj.optLong("e", -1L)
                if (channelId.isEmpty() || start < 0L || end <= start) continue
                programmes += EpgProgramme(
                    channelId = channelId,
                    title = obj.optString("t").ifEmpty { "Untitled" },
                    startUtcMillis = start,
                    endUtcMillis = end,
                    description = obj.optString("d").takeIf { it.isNotEmpty() },
                )
            }
            CachedEpg(programmes, file.lastModified())
        } catch (_: Throwable) {
            null
        }
    }

    fun write(playlistId: String, programmes: List<EpgProgramme>): Boolean = try {
        val array = JSONArray()
        programmes.forEach { p ->
            array.put(
                JSONObject()
                    .put("c", p.channelId)
                    .put("t", p.title)
                    .put("s", p.startUtcMillis)
                    .put("e", p.endUtcMillis)
                    .put("d", p.description.orEmpty()),
            )
        }
        val payload = array.toString()
        val target = fileFor(playlistId)
        val tmp = File(dir, target.name + ".tmp")
        tmp.writeText(payload)
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) {
            target.writeText(payload)
            tmp.delete()
        }
        true
    } catch (_: Throwable) {
        false
    }

    fun clear(playlistId: String) {
        fileFor(playlistId).delete()
    }

    /** Removes cache files whose playlist no longer exists. */
    fun prune(keepIds: Set<String>) {
        val keep = keepIds.map { safeName(it) + ".json" }.toSet()
        dir.listFiles()?.forEach { file ->
            if (file.name !in keep) file.delete()
        }
    }

    private fun fileFor(playlistId: String) = File(dir, "${safeName(playlistId)}.json")

    private fun safeName(playlistId: String) =
        playlistId.replace(Regex("[^A-Za-z0-9._-]"), "_")

    companion object {
        /** How long a cached guide is served before a background refresh is attempted. */
        const val MAX_AGE_MS: Long = 12L * 60L * 60L * 1000L
    }
}
