package dev.velatv.app.data

import dev.velatv.app.model.Channel
import kotlin.math.roundToInt

/**
 * Minimal, spec-tolerant M3U/M3U8 playlist parser.
 * Handles #EXTINF attributes (tvg-id, tvg-name, tvg-logo, group-title, tvg-shift),
 * #EXTGRP lines, comments and blank lines.
 */
object M3uParser {

    private val attrRegex = Regex("""([A-Za-z0-9_-]+)="([^"]*)"""")

    fun parse(content: String): List<Channel> {
        val result = mutableListOf<Channel>()
        var pending: Pending? = null
        var pendingGroup: String? = null
        var index = 0

        for (raw in content.lineSequence()) {
            val line = raw.trim().trimStart('\uFEFF')
            if (line.isEmpty()) continue

            when {
                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    val attrs = attrRegex.findAll(line).associate {
                        it.groupValues[1].lowercase() to it.groupValues[2]
                    }
                    val displayName = line.substringAfter(',', "").trim()
                        .ifEmpty { attrs["tvg-name"].orEmpty() }
                        .ifEmpty { "Channel ${index + 1}" }
                    pending = Pending(
                        name = displayName,
                        tvgId = attrs["tvg-id"],
                        logo = attrs["tvg-logo"],
                        group = attrs["group-title"],
                        shiftHours = attrs["tvg-shift"]?.toDoubleOrNull()?.roundToInt() ?: 0,
                    )
                    pendingGroup = null
                }

                line.startsWith("#EXTGRP", ignoreCase = true) -> {
                    pendingGroup = line.substringAfter(':', "").trim().ifEmpty { null }
                }

                line.startsWith("#") -> Unit

                else -> {
                    val info = pending
                    val category = info?.group?.takeIf { it.isNotBlank() }
                        ?: pendingGroup
                        ?: "Uncategorized"
                    result += Channel(
                        id = "m3u-$index",
                        name = info?.name ?: "Channel ${index + 1}",
                        streamUrl = line,
                        logoUrl = info?.logo?.takeIf { it.isNotBlank() },
                        category = category,
                        tvgId = info?.tvgId?.takeIf { it.isNotBlank() },
                        epgShiftHours = info?.shiftHours ?: 0,
                    )
                    index++
                    pending = null
                    pendingGroup = null
                }
            }
        }
        return result
    }

    private data class Pending(
        val name: String,
        val tvgId: String?,
        val logo: String?,
        val group: String?,
        val shiftHours: Int,
    )
}
