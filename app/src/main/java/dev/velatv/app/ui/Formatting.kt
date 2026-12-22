package dev.velatv.app.ui

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val clockFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

internal fun formatClock(millis: Long): String = clockFormat.format(Date(millis))

internal fun formatRange(startMillis: Long, endMillis: Long): String =
    "${formatClock(startMillis)}–${formatClock(endMillis)}"

/** Human readable "time since fetch", e.g. "just now", "12m ago", "3h ago", "2d ago". */
internal fun formatAge(ageMillis: Long): String {
    val minutes = (ageMillis / 60_000L).coerceAtLeast(0L)
    return when {
        minutes < 1L -> "just now"
        minutes < 60L -> "${minutes}m ago"
        minutes < 24L * 60L -> "${minutes / 60L}h ago"
        else -> "${minutes / (24L * 60L)}d ago"
    }
}

/** Compact programme length, e.g. "45m", "1h", "1h 30m". */
internal fun formatDuration(startMillis: Long, endMillis: Long): String {
    val minutes = ((endMillis - startMillis) / 60_000L).coerceAtLeast(0L)
    val hours = minutes / 60L
    val rest = minutes % 60L
    return when {
        hours == 0L -> "${rest}m"
        rest == 0L -> "${hours}h"
        else -> "${hours}h ${rest}m"
    }
}
