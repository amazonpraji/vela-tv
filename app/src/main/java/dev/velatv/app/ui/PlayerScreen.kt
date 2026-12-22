package dev.velatv.app.ui

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import dev.velatv.app.MainActivity
import dev.velatv.app.data.EpgIndex
import dev.velatv.app.data.VideoScaleMode
import dev.velatv.app.model.Channel

/** Below this width the player overlays use the compact (phone) arrangement. */
private val COMPACT_WIDTH = 720.dp

private data class PlaybackFailure(val message: String)

@Composable
fun PlayerScreen(
    channel: Channel,
    channels: List<Channel>,
    epg: EpgIndex,
    scaleMode: VideoScaleMode,
    onChangeScaleMode: (VideoScaleMode) -> Unit,
    onSelectChannel: (Channel) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? MainActivity

    // A fresh player per stream so switching channels always starts clean.
    val player = remember(channel.streamUrl) { ExoPlayer.Builder(context).build() }
    var failure by remember(channel.streamUrl) { mutableStateOf<PlaybackFailure?>(null) }
    var buffering by remember(channel.streamUrl) { mutableStateOf(true) }
    var showChannels by remember { mutableStateOf(false) }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_READY -> {
                        buffering = false
                        failure = null
                    }

                    Player.STATE_BUFFERING -> buffering = true
                    Player.STATE_ENDED -> buffering = false
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                buffering = false
                failure = PlaybackFailure(
                    PlaybackErrors.message(
                        errorCode = error.errorCode,
                        httpStatus = PlaybackErrors.httpStatusOf(error),
                        codeName = error.errorCodeName,
                    ),
                )
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(player, channel.streamUrl) {
        player.setMediaItem(MediaItem.fromUri(channel.streamUrl))
        player.prepare()
        player.playWhenReady = true
    }

    val now = remember(channel, epg) { epg.nowPlaying(channel) }
    val next = remember(channel, epg) { epg.nextUp(channel) }
    val currentIndex = channels.indexOfFirst { it.streamUrl == channel.streamUrl }

    fun zap(step: Int) {
        if (channels.isEmpty()) return
        val targetIndex = if (currentIndex < 0) {
            0
        } else {
            (currentIndex + step + channels.size) % channels.size
        }
        val target = channels[targetIndex]
        if (target.streamUrl != channel.streamUrl) onSelectChannel(target)
    }

    // Hardware channel keys (TV remotes) and media next/previous zap without opening the list.
    val latestChannels by rememberUpdatedState(channels)
    val latestStreamUrl by rememberUpdatedState(channel.streamUrl)
    val latestOnSelectChannel by rememberUpdatedState(onSelectChannel)
    DisposableEffect(activity) {
        activity?.playerKeyHandler = handler@{ event ->
            if (event.action != KeyEvent.ACTION_DOWN || event.repeatCount != 0) return@handler false
            val step = when (event.keyCode) {
                KeyEvent.KEYCODE_CHANNEL_UP, KeyEvent.KEYCODE_MEDIA_NEXT -> 1
                KeyEvent.KEYCODE_CHANNEL_DOWN, KeyEvent.KEYCODE_MEDIA_PREVIOUS -> -1
                else -> 0
            }
            if (step == 0) return@handler false
            val list = latestChannels
            if (list.size < 2) return@handler true
            val index = list.indexOfFirst { it.streamUrl == latestStreamUrl }
            val target = if (index < 0) list.first() else list[(index + step + list.size) % list.size]
            if (target.streamUrl != latestStreamUrl) latestOnSelectChannel(target)
            true
        }
        onDispose { activity?.playerKeyHandler = null }
    }

    BackHandler {
        if (showChannels) showChannels = false else onBack()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = true
                    keepScreenOn = true
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                }
            },
            update = { view ->
                view.player = player
                view.resizeMode = when (scaleMode) {
                    VideoScaleMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                    VideoScaleMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    VideoScaleMode.STRETCH -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        // Top overlay: channel + programme info and the player actions.
        BoxWithConstraints(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.78f),
                            Color.Black.copy(alpha = 0.38f),
                            Color.Transparent,
                        ),
                    ),
                )
                // The video fills the screen behind the system bars; the overlay text and
                // buttons stay below the status bar / cutout.
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                )
                .padding(start = 20.dp, end = 12.dp, top = 10.dp, bottom = 24.dp),
        ) {
            val compact = maxWidth < COMPACT_WIDTH
            Column {
                Row(verticalAlignment = Alignment.Top) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(top = 4.dp),
                    ) {
                        Text(
                            text = channel.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        when {
                            buffering && failure == null -> Text(
                                text = "Connecting…",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.75f),
                                maxLines = 1,
                            )

                            now != null -> {
                                Text(
                                    text = "Now: ${now.title}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.88f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                next?.let {
                                    Text(
                                        text = "Next ${formatClock(it.startUtcMillis)}: ${it.title}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.62f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            next != null -> Text(
                                text = "Next ${formatClock(next.startUtcMillis)}: ${next.title}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.75f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )

                            else -> Text(
                                text = channel.category,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.75f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (!compact) {
                        PlayerControls(
                            scaleMode = scaleMode,
                            canZap = channels.size > 1,
                            onZap = ::zap,
                            onChangeScaleMode = { onChangeScaleMode(scaleMode.next()) },
                            onOpenChannels = { showChannels = true },
                        )
                    }
                }
                if (compact) {
                    PlayerControls(
                        scaleMode = scaleMode,
                        canZap = channels.size > 1,
                        onZap = ::zap,
                        onChangeScaleMode = { onChangeScaleMode(scaleMode.next()) },
                        onOpenChannels = { showChannels = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        arrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                    )
                }
            }
        }

        if (buffering && failure == null) {
            CircularProgressIndicator(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(42.dp),
                color = Color.White,
                strokeWidth = 3.dp,
            )
        }

        val error = failure
        if (error != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF1C1B20),
                    shadowElevation = 12.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 440.dp)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "Playback failed",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = channel.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = error.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.72f),
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(18.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(
                                onClick = {
                                    failure = null
                                    buffering = true
                                    player.prepare()
                                    player.playWhenReady = true
                                },
                            ) { Text("Retry") }
                            OutlinedButton(
                                onClick = { showChannels = true },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.4f)),
                            ) { Text("Channels") }
                        }
                    }
                }
            }
        }

        if (showChannels) {
            ChannelListOverlay(
                channels = channels,
                currentStreamUrl = channel.streamUrl,
                epg = epg,
                onSelect = { selected ->
                    showChannels = false
                    if (selected.streamUrl != channel.streamUrl) onSelectChannel(selected)
                },
                onDismiss = { showChannels = false },
            )
        }
    }
}

@Composable
private fun PlayerControls(
    scaleMode: VideoScaleMode,
    canZap: Boolean,
    onZap: (Int) -> Unit,
    onChangeScaleMode: () -> Unit,
    onOpenChannels: () -> Unit,
    modifier: Modifier = Modifier,
    arrangement: Arrangement.Horizontal = Arrangement.spacedBy(6.dp),
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = arrangement,
    ) {
        PlayerChip("◀", enabled = canZap, onClick = { onZap(-1) })
        PlayerChip("▶", enabled = canZap, onClick = { onZap(1) })
        PlayerChip(scaleMode.label, onClick = onChangeScaleMode)
        PlayerChip("Channels", emphasized = true, onClick = onOpenChannels)
    }
}

@Composable
private fun PlayerChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    emphasized: Boolean = false,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        elevation = null,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (emphasized) {
                MaterialTheme.colorScheme.primary
            } else {
                Color.White.copy(alpha = 0.16f)
            },
            contentColor = if (emphasized) MaterialTheme.colorScheme.onPrimary else Color.White,
            disabledContainerColor = Color.White.copy(alpha = 0.06f),
            disabledContentColor = Color.White.copy(alpha = 0.35f),
        ),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
        )
    }
}

@Composable
private fun ChannelListOverlay(
    channels: List<Channel>,
    currentStreamUrl: String,
    epg: EpgIndex,
    onSelect: (Channel) -> Unit,
    onDismiss: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxWidth < COMPACT_WIDTH
        val scrimInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.6f))
                .clickable(
                    interactionSource = scrimInteraction,
                    indication = null,
                    onClick = onDismiss,
                ),
        )
        val panelModifier = if (compact) {
            Modifier
                .align(Alignment.Center)
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.82f)
                .windowInsetsPadding(WindowInsets.safeDrawing)
        } else {
            Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(380.dp)
                .windowInsetsPadding(WindowInsets.safeDrawing)
        }
        Surface(
            modifier = panelModifier,
            shape = if (compact) {
                RoundedCornerShape(16.dp)
            } else {
                RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp)
            },
            color = Color(0xFF121829),
            shadowElevation = 12.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Channels",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = channels.size.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.6f),
                    )
                }
                Spacer(Modifier.height(6.dp))
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(channels, key = { it.id }) { item ->
                        val playing = item.streamUrl == currentStreamUrl
                        val itemNow = remember(item, epg) { epg.nowPlaying(item) }
                        ChannelListRow(
                            channel = item,
                            nowTitle = itemNow?.title,
                            playing = playing,
                            onClick = { onSelect(item) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChannelListRow(
    channel: Channel,
    nowTitle: String?,
    playing: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = if (playing) MaterialTheme.colorScheme.primary.copy(alpha = 0.3f) else Color.Transparent,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (playing) FontWeight.SemiBold else FontWeight.Normal,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = nowTitle?.let { "Now: $it" } ?: channel.category,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.65f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (playing) {
                Text(
                    text = "Playing",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }
    }
}
