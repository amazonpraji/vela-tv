package dev.velatv.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.velatv.app.data.EpgIndex
import dev.velatv.app.model.Channel
import dev.velatv.app.model.EpgProgramme

/**
 * Simplified TV guide: one row per channel with the upcoming programmes laid out horizontally.
 * Tapping a programme (or long-pressing it) opens a detail dialog; tapping the channel plays it.
 */
@Composable
fun GuideScreen(
    playlistName: String?,
    channels: List<Channel>,
    epg: EpgIndex,
    epgUpdatedAt: Long?,
    epgRefreshing: Boolean,
    epgError: String?,
    onRefreshEpg: () -> Unit,
    onSelectChannel: (Channel) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val now = remember { System.currentTimeMillis() }
    var selected by remember { mutableStateOf<Pair<Channel, EpgProgramme>?>(null) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        val compact = maxWidth < 720.dp

        Column(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = if (compact) 16.dp else 24.dp,
                        vertical = if (compact) 8.dp else 12.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Guide",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    val subtitle = listOfNotNull(
                        playlistName?.takeIf { it.isNotBlank() },
                        epgUpdatedAt?.let { "Updated ${formatAge(now - it)}" },
                    ).joinToString(" · ")
                    if (subtitle.isNotEmpty()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (epgRefreshing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(10.dp))
                } else {
                    TextButton(onClick = onRefreshEpg) { Text("Refresh") }
                }
                TextButton(onClick = onBack) { Text("Back") }
            }

            if (!epgError.isNullOrBlank()) {
                Text(
                    text = epgError,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = if (compact) 16.dp else 24.dp, vertical = 4.dp),
                )
            }

            when {
                channels.isEmpty() -> EmptyState("No channels", "Load a playlist first.")

                epg.isEmpty -> EmptyState(
                    title = "No EPG available",
                    subtitle = "Add an XMLTV EPG URL when adding the playlist " +
                        "(Xtream accounts derive it automatically), then tap Refresh.",
                )

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = if (compact) 12.dp else 24.dp,
                        top = 8.dp,
                        end = if (compact) 12.dp else 24.dp,
                        bottom = 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
                ) {
                    items(channels, key = { it.id }) { channel ->
                        GuideRow(
                            channel = channel,
                            programmes = epg.programmesFor(channel, now, limit = 16),
                            now = now,
                            compact = compact,
                            onPlay = { onSelectChannel(channel) },
                            onOpenProgramme = { programme -> selected = channel to programme },
                        )
                    }
                }
            }
        }
    }

    selected?.let { (channel, programme) ->
        ProgrammeDialog(
            channel = channel,
            programme = programme,
            now = now,
            onWatch = {
                selected = null
                onSelectChannel(channel)
            },
            onDismiss = { selected = null },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GuideRow(
    channel: Channel,
    programmes: List<EpgProgramme>,
    now: Long,
    compact: Boolean,
    onPlay: () -> Unit,
    onOpenProgramme: (EpgProgramme) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 64.dp else 76.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .width(if (compact) 132.dp else 240.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onPlay)
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ChannelLogo(channel = channel, size = if (compact) 28.dp else 36.dp)
            Spacer(Modifier.width(if (compact) 8.dp else 10.dp))
            Text(
                text = channel.name,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(Modifier.width(if (compact) 6.dp else 12.dp))

        if (programmes.isEmpty()) {
            Text(
                text = "No programme information",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)) {
                items(programmes, key = { "${it.channelId}-${it.startUtcMillis}" }) { programme ->
                    val isNow = programme.startUtcMillis <= now && now < programme.endUtcMillis
                    Card(
                        modifier = Modifier
                            .width(programmeWidth(programme, compact))
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(10.dp))
                            .combinedClickable(
                                onClick = { onOpenProgramme(programme) },
                                onLongClick = { onOpenProgramme(programme) },
                            ),
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isNow) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                            else MaterialTheme.colorScheme.surface,
                        ),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = if (compact) 8.dp else 10.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = formatRange(programme.startUtcMillis, programme.endUtcMillis),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                color = if (isNow) MaterialTheme.colorScheme.secondary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = programme.title,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                style = if (compact) MaterialTheme.typography.bodySmall
                                else MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgrammeDialog(
    channel: Channel,
    programme: EpgProgramme,
    now: Long,
    onWatch: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isNow = programme.startUtcMillis <= now && now < programme.endUtcMillis
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = programme.title,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ChannelLogo(channel = channel, size = 28.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = channel.name,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = buildString {
                        append(formatRange(programme.startUtcMillis, programme.endUtcMillis))
                        append(" · ")
                        append(formatDuration(programme.startUtcMillis, programme.endUtcMillis))
                        if (isNow) append(" · On now")
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isNow) MaterialTheme.colorScheme.secondary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val description = programme.description?.trim().orEmpty()
                Text(
                    text = description.ifEmpty { "No description available for this programme." },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (description.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurface,
                )
            }
        },
        confirmButton = {
            Button(onClick = onWatch) { Text("Watch") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

/** Approximate block width from programme duration, clamped so short and long shows stay readable. */
private fun programmeWidth(programme: EpgProgramme, compact: Boolean): Dp {
    val minutes = ((programme.endUtcMillis - programme.startUtcMillis) / 60_000L).coerceAtLeast(15L)
    val width = if (compact) {
        (minutes.toFloat() * 1.8f).coerceIn(72f, 240f)
    } else {
        (minutes.toFloat() * 2.6f).coerceIn(96f, 420f)
    }
    return width.dp
}
