package dev.velatv.app.data

import dev.velatv.app.model.Channel
import dev.velatv.app.model.EpgProgramme

/**
 * In-memory index of XMLTV programmes keyed by channel id (`tvg-id` / Xtream `epg_channel_id`).
 * Applies each channel's `tvg-shift` offset when looking programmes up.
 */
class EpgIndex(programmes: List<EpgProgramme> = emptyList()) {

    private val byChannel: Map<String, List<EpgProgramme>> = programmes
        .groupBy { it.channelId }
        .mapValues { (_, list) -> list.sortedBy { it.startUtcMillis } }

    val isEmpty: Boolean get() = byChannel.isEmpty()

    fun hasEpg(channel: Channel): Boolean =
        !channel.tvgId.isNullOrBlank() && byChannel.containsKey(channel.tvgId)

    fun programmesFor(
        channel: Channel,
        fromMillis: Long = System.currentTimeMillis(),
        limit: Int = 24,
    ): List<EpgProgramme> {
        val key = channel.tvgId?.takeIf { it.isNotBlank() } ?: return emptyList()
        val list = byChannel[key] ?: return emptyList()
        val shift = shiftMillis(channel)
        return list.asSequence()
            .map { it.shifted(shift) }
            .filter { it.endUtcMillis > fromMillis }
            .take(limit)
            .toList()
    }

    fun nowPlaying(channel: Channel, atMillis: Long = System.currentTimeMillis()): EpgProgramme? {
        val key = channel.tvgId?.takeIf { it.isNotBlank() } ?: return null
        val list = byChannel[key] ?: return null
        val shift = shiftMillis(channel)
        return list.firstOrNull {
            it.startUtcMillis + shift <= atMillis && atMillis < it.endUtcMillis + shift
        }?.shifted(shift)
    }

    fun nextUp(channel: Channel, atMillis: Long = System.currentTimeMillis()): EpgProgramme? =
        programmesFor(channel, atMillis, limit = 3).firstOrNull { it.startUtcMillis > atMillis }

    private fun shiftMillis(channel: Channel): Long = channel.epgShiftHours * 60L * 60L * 1000L

    private fun EpgProgramme.shifted(shift: Long): EpgProgramme =
        if (shift == 0L) this
        else copy(startUtcMillis = startUtcMillis + shift, endUtcMillis = endUtcMillis + shift)
}
