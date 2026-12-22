package dev.velatv.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.velatv.app.data.EpgIndex
import dev.velatv.app.model.Channel
import dev.velatv.app.model.EpgProgramme
import dev.velatv.app.model.Playlist

enum class ChannelFilter { ALL, FAVORITES, RECENT }

/** Below this width the home screen switches to the compact (phone portrait) layout. */
private val COMPACT_WIDTH = 720.dp

@Composable
fun HomeScreen(
    playlists: List<Playlist>,
    activePlaylist: Playlist?,
    channels: List<Channel>,
    epg: EpgIndex,
    loading: Boolean,
    error: String?,
    favorites: Set<String>,
    recents: List<String>,
    localNetworkBlocked: Boolean,
    localNetworkPermanentlyDenied: Boolean,
    onGrantLocalNetwork: () -> Unit,
    onSelectPlaylist: (Playlist) -> Unit,
    onAddPlaylist: () -> Unit,
    onOpenGuide: () -> Unit,
    onOpenLegal: () -> Unit,
    onSelectChannel: (Channel) -> Unit,
    onToggleFavorite: (Channel) -> Unit,
) {
    var selectedCategory by remember(activePlaylist?.id) { mutableStateOf<String?>(null) }
    var filter by remember(activePlaylist?.id) { mutableStateOf(ChannelFilter.ALL) }
    var query by remember(activePlaylist?.id) { mutableStateOf("") }

    val scoped = remember(channels, filter, favorites, recents) {
        when (filter) {
            ChannelFilter.ALL -> channels
            ChannelFilter.FAVORITES -> channels.filter { it.streamUrl in favorites }
            ChannelFilter.RECENT -> recents.mapNotNull { key -> channels.firstOrNull { it.streamUrl == key } }
        }
    }
    val searched = remember(scoped, query) {
        val q = query.trim()
        if (q.isEmpty()) scoped
        else scoped.filter {
            it.name.contains(q, ignoreCase = true) || it.category.contains(q, ignoreCase = true)
        }
    }
    val categories = remember(searched) { searched.map { it.category }.distinct().sorted() }
    val visibleChannels = remember(searched, selectedCategory) {
        if (selectedCategory == null) searched else searched.filter { it.category == selectedCategory }
    }

    LaunchedEffect(categories) {
        if (selectedCategory != null && selectedCategory !in categories) selectedCategory = null
    }

    val hasChannels = activePlaylist != null && !loading && error == null && channels.isNotEmpty()
    val emptyMessage = when {
        query.isNotBlank() -> "No channels match \"$query\"."
        filter == ChannelFilter.FAVORITES -> "Mark channels with ★ to see them here."
        filter == ChannelFilter.RECENT -> "Channels you watch will appear here."
        else -> "No channels in this selection."
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            // Keep the top bar, grid and bottom content clear of the status bar, navigation bar,
            // display cutout and the on-screen keyboard (the app draws edge-to-edge).
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding(),
    ) {
        val compact = maxWidth < COMPACT_WIDTH

        Column(Modifier.fillMaxSize()) {
            if (compact) {
                CompactTopBar(
                    playlists = playlists,
                    activePlaylist = activePlaylist,
                    showGuide = channels.isNotEmpty(),
                    onSelectPlaylist = onSelectPlaylist,
                    onAddPlaylist = onAddPlaylist,
                    onOpenGuide = onOpenGuide,
                    onOpenLegal = onOpenLegal,
                )
                if (hasChannels) {
                    CompactFilters(
                        query = query,
                        onQueryChange = { query = it },
                        filter = filter,
                        onFilterChange = { filter = it },
                        categories = categories,
                        selectedCategory = selectedCategory,
                        onSelectCategory = { selectedCategory = it },
                        categoryCounts = { category -> searched.count { it.category == category } },
                        totalCount = searched.size,
                        visibleCount = visibleChannels.size,
                    )
                }
            } else {
                WideTopBar(
                    playlists = playlists,
                    activePlaylist = activePlaylist,
                    showGuide = channels.isNotEmpty(),
                    onSelectPlaylist = onSelectPlaylist,
                    onAddPlaylist = onAddPlaylist,
                    onOpenGuide = onOpenGuide,
                    onOpenLegal = onOpenLegal,
                )
                if (hasChannels) {
                    WideFilters(
                        query = query,
                        onQueryChange = { query = it },
                        filter = filter,
                        onFilterChange = { filter = it },
                        visibleCount = visibleChannels.size,
                    )
                }
            }

            when {
                activePlaylist == null -> EmptyState(
                    title = "No playlist yet",
                    subtitle = "Add an M3U URL or an Xtream Codes account to get started.",
                )

                localNetworkBlocked -> EmptyState(
                    title = "Local network access needed",
                    subtitle = if (localNetworkPermanentlyDenied) {
                        "Local network access is turned off for Vela TV in Android Settings. " +
                            "Open Settings > Apps > Vela TV > Permissions and allow local network " +
                            "access so Vela TV can reach this playlist, guide or its streams."
                    } else {
                        "This playlist, guide or its streams are on your local network. " +
                            "Allow access so Vela TV can reach them, or decline and keep using " +
                            "remote sources."
                    },
                    actionLabel = if (localNetworkPermanentlyDenied) "Open settings" else "Allow access",
                    onAction = onGrantLocalNetwork,
                )

                loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }

                error != null -> EmptyState(title = "Could not load playlist", subtitle = error)

                channels.isEmpty() -> EmptyState(
                    title = "Playlist is empty",
                    subtitle = "No channels were found in this playlist.",
                )

                compact -> if (visibleChannels.isEmpty()) {
                    Box(Modifier.fillMaxWidth().weight(1f)) {
                        EmptyState(title = "Nothing to show", subtitle = emptyMessage)
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 150.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f),
                        contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        gridItems(visibleChannels, key = { it.id }) { channel ->
                            ChannelCard(
                                channel = channel,
                                epg = epg,
                                favorite = channel.streamUrl in favorites,
                                compact = true,
                                onClick = { onSelectChannel(channel) },
                                onToggleFavorite = { onToggleFavorite(channel) },
                            )
                        }
                    }
                }

                else -> Row(Modifier.fillMaxSize()) {
                    LazyColumn(
                        modifier = Modifier
                            .width(260.dp)
                            .fillMaxHeight()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                    ) {
                        item {
                            CategoryRow(
                                label = "All channels",
                                count = searched.size,
                                selected = selectedCategory == null,
                                onClick = { selectedCategory = null },
                            )
                        }
                        items(categories) { category ->
                            CategoryRow(
                                label = category,
                                count = searched.count { it.category == category },
                                selected = selectedCategory == category,
                                onClick = { selectedCategory = category },
                            )
                        }
                    }

                    if (visibleChannels.isEmpty()) {
                        Box(Modifier.weight(1f).fillMaxHeight()) {
                            EmptyState(title = "Nothing to show", subtitle = emptyMessage)
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 240.dp),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentPadding = PaddingValues(start = 8.dp, end = 24.dp, bottom = 24.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            gridItems(visibleChannels, key = { it.id }) { channel ->
                                ChannelCard(
                                    channel = channel,
                                    epg = epg,
                                    favorite = channel.streamUrl in favorites,
                                    compact = false,
                                    onClick = { onSelectChannel(channel) },
                                    onToggleFavorite = { onToggleFavorite(channel) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WideTopBar(
    playlists: List<Playlist>,
    activePlaylist: Playlist?,
    showGuide: Boolean,
    onSelectPlaylist: (Playlist) -> Unit,
    onAddPlaylist: () -> Unit,
    onOpenGuide: () -> Unit,
    onOpenLegal: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Vela TV",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(24.dp))
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            playlists.forEach { playlist ->
                val active = playlist.id == activePlaylist?.id
                TextButton(onClick = { onSelectPlaylist(playlist) }) {
                    Text(
                        text = playlist.name,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        color = if (active) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (showGuide) {
            Button(onClick = onOpenGuide) { Text("Guide") }
            Spacer(Modifier.width(8.dp))
        }
        TextButton(onClick = onOpenLegal) { Text("Legal") }
        Spacer(Modifier.width(4.dp))
        Button(onClick = onAddPlaylist) { Text("Add playlist") }
    }
}

@Composable
private fun CompactTopBar(
    playlists: List<Playlist>,
    activePlaylist: Playlist?,
    showGuide: Boolean,
    onSelectPlaylist: (Playlist) -> Unit,
    onAddPlaylist: () -> Unit,
    onOpenGuide: () -> Unit,
    onOpenLegal: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Vela TV",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.weight(1f))
        if (showGuide) {
            TextButton(onClick = onOpenGuide) { Text("Guide") }
        }
        TextButton(onClick = onOpenLegal) { Text("Legal") }
        Button(
            onClick = onAddPlaylist,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        ) { Text("Add playlist") }
    }
    if (playlists.size > 1) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(playlists, key = { it.id }) { playlist ->
                FilterChip(
                    selected = playlist.id == activePlaylist?.id,
                    onClick = { onSelectPlaylist(playlist) },
                    label = {
                        Text(
                            text = playlist.name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun WideFilters(
    query: String,
    onQueryChange: (String) -> Unit,
    filter: ChannelFilter,
    onFilterChange: (ChannelFilter) -> Unit,
    visibleCount: Int,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text("Search channels") },
            singleLine = true,
            modifier = Modifier.width(320.dp),
        )
        FilterChip(
            selected = filter == ChannelFilter.ALL,
            onClick = { onFilterChange(ChannelFilter.ALL) },
            label = { Text("All") },
        )
        FilterChip(
            selected = filter == ChannelFilter.FAVORITES,
            onClick = { onFilterChange(ChannelFilter.FAVORITES) },
            label = { Text("★ Favorites") },
        )
        FilterChip(
            selected = filter == ChannelFilter.RECENT,
            onClick = { onFilterChange(ChannelFilter.RECENT) },
            label = { Text("Recent") },
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = "$visibleCount channels",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CompactFilters(
    query: String,
    onQueryChange: (String) -> Unit,
    filter: ChannelFilter,
    onFilterChange: (ChannelFilter) -> Unit,
    categories: List<String>,
    selectedCategory: String?,
    onSelectCategory: (String?) -> Unit,
    categoryCounts: (String) -> Int,
    totalCount: Int,
    visibleCount: Int,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text("Search channels") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            item {
                FilterChip(
                    selected = filter == ChannelFilter.ALL,
                    onClick = { onFilterChange(ChannelFilter.ALL) },
                    label = { Text("All") },
                )
            }
            item {
                FilterChip(
                    selected = filter == ChannelFilter.FAVORITES,
                    onClick = { onFilterChange(ChannelFilter.FAVORITES) },
                    label = { Text("★ Favorites") },
                )
            }
            item {
                FilterChip(
                    selected = filter == ChannelFilter.RECENT,
                    onClick = { onFilterChange(ChannelFilter.RECENT) },
                    label = { Text("Recent") },
                )
            }
            item {
                Text(
                    text = "$visibleCount / $totalCount",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, end = 8.dp),
                )
            }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                CategoryChip(
                    label = "All channels",
                    count = totalCount,
                    selected = selectedCategory == null,
                    onClick = { onSelectCategory(null) },
                )
            }
            items(categories) { category ->
                CategoryChip(
                    label = category,
                    count = categoryCounts(category),
                    selected = selectedCategory == category,
                    onClick = { onSelectCategory(category) },
                )
            }
        }
    }
}

@Composable
private fun CategoryChip(label: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = "$label ($count)",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
    )
}

@Composable
private fun CategoryRow(label: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else Color.Transparent)
            .border(
                width = 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ChannelCard(
    channel: Channel,
    epg: EpgIndex,
    favorite: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    val now = remember(channel, epg) { epg.nowPlaying(channel) }
    val next = remember(channel, epg) { epg.nextUp(channel) }

    if (compact) {
        CompactChannelCard(
            channel = channel,
            now = now,
            next = next,
            favorite = favorite,
            onClick = onClick,
            onToggleFavorite = onToggleFavorite,
        )
        return
    }

    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(100.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ChannelLogo(channel = channel, size = 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = channel.name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                when {
                    now != null -> {
                        Text(
                            text = "Now: ${now.title}",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                        Text(
                            text = formatRange(now.startUtcMillis, now.endUtcMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    next != null -> Text(
                        text = "Next ${formatClock(next.startUtcMillis)}: ${next.title}",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    else -> Text(
                        text = channel.category,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(onClick = onToggleFavorite) {
                Text(
                    text = if (favorite) "★" else "☆",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (favorite) FAVORITE_GOLD else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CompactChannelCard(
    channel: Channel,
    now: EpgProgramme?,
    next: EpgProgramme?,
    favorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(110.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ChannelLogo(channel = channel, size = 30.dp)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = channel.name,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(Modifier.height(4.dp))
            when {
                now != null -> {
                    Text(
                        text = "Now: ${now.title}",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    Text(
                        text = formatRange(now.startUtcMillis, now.endUtcMillis),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                next != null -> Text(
                    text = "Next ${formatClock(next.startUtcMillis)}: ${next.title}",
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                else -> Text(
                    text = channel.category,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = channel.category,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                )
                Text(
                    text = if (favorite) "★" else "☆",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (favorite) FAVORITE_GOLD else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onToggleFavorite)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
    }
}

private val FAVORITE_GOLD = Color(0xFFFBBF24)

@Composable
internal fun ChannelLogo(channel: Channel, size: Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = channel.name.trim().take(1).uppercase().ifEmpty { "?" },
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        if (!channel.logoUrl.isNullOrBlank()) {
            AsyncImage(
                model = channel.logoUrl,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape),
            )
        }
    }
}

@Composable
internal fun EmptyState(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Box(Modifier.fillMaxSize().padding(horizontal = 24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(16.dp))
                Button(onClick = onAction) { Text(actionLabel) }
            }
        }
    }
}
