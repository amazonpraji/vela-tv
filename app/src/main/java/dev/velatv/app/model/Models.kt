package dev.velatv.app.model

enum class PlaylistKind { M3U, XTREAM }

data class Playlist(
    val id: String,
    val name: String,
    val kind: PlaylistKind,
    val url: String? = null,
    val server: String? = null,
    val username: String? = null,
    val password: String? = null,
    val epgUrl: String? = null,
)

data class Category(
    val id: String,
    val name: String,
)

data class Channel(
    val id: String,
    val name: String,
    val streamUrl: String,
    val logoUrl: String? = null,
    val category: String = "Uncategorized",
    val tvgId: String? = null,
    val epgShiftHours: Int = 0,
)

data class EpgProgramme(
    val channelId: String,
    val title: String,
    val startUtcMillis: Long,
    val endUtcMillis: Long,
    val description: String? = null,
)
