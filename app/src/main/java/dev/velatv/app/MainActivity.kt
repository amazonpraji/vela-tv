package dev.velatv.app

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.velatv.app.data.CatalogRepository
import dev.velatv.app.data.EpgCache
import dev.velatv.app.data.EpgIndex
import dev.velatv.app.data.LocalNetwork
import dev.velatv.app.data.PlaylistStore
import dev.velatv.app.data.UserDataStore
import dev.velatv.app.data.VideoScaleMode
import dev.velatv.app.model.Channel
import dev.velatv.app.model.Playlist
import dev.velatv.app.ui.AddPlaylistScreen
import dev.velatv.app.ui.GuideScreen
import dev.velatv.app.ui.HomeScreen
import dev.velatv.app.ui.LegalScreen
import dev.velatv.app.ui.PlayerScreen
import dev.velatv.app.ui.theme.VelaTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    /** While the player is open it registers here to handle TV remote channel keys. */
    var playerKeyHandler: ((KeyEvent) -> Boolean)? = null

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        playerKeyHandler?.let { handler -> if (handler(event)) return true }
        return super.dispatchKeyEvent(event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Android 15+ always draws apps edge-to-edge. Opt in on older releases too so the layout
        // is identical everywhere: screens draw behind the system bars and pad their content with
        // WindowInsets.safeDrawing, and the always-dark theme keeps light system bar icons.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            VelaTheme {
                VelaApp()
            }
        }
    }
}

private sealed interface Screen {
    data object Home : Screen
    data class Player(val channel: Channel) : Screen
    data object AddPlaylist : Screen
    data object Guide : Screen
    data object Legal : Screen
}

@Composable
private fun VelaApp() {
    val context = LocalContext.current
    val store = remember { PlaylistStore(context) }
    val userStore = remember { UserDataStore(context) }
    val epgCache = remember { EpgCache(context) }
    val repository = remember { CatalogRepository() }

    var playlists by remember { mutableStateOf(store.load()) }
    var activePlaylist by remember { mutableStateOf(playlists.firstOrNull()) }
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    var channels by remember { mutableStateOf<List<Channel>>(emptyList()) }
    var epg by remember { mutableStateOf(EpgIndex()) }
    var epgUpdatedAt by remember { mutableStateOf<Long?>(null) }
    var epgRefreshing by remember { mutableStateOf(false) }
    var epgError by remember { mutableStateOf<String?>(null) }
    // Bumped by the Refresh button in the guide; resets whenever the active playlist changes.
    var epgRefreshKey by remember(activePlaylist?.id) { mutableStateOf(0) }
    var favorites by remember { mutableStateOf(userStore.favorites()) }
    var recents by remember { mutableStateOf(userStore.recents()) }
    var scaleMode by remember { mutableStateOf(userStore.videoScaleMode()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    // Local Network Protection (Android 17+): ACCESS_LOCAL_NETWORK is requested on demand, the
    // first time a playlist, guide or stream on the LAN is about to be used. The system prompt is
    // never shown cold: `showPermissionRationale` gates it behind an in-app permission explanation
    // whose "Not now" button lets the user keep using remote sources.
    var localNetworkGranted by remember { mutableStateOf(LocalNetwork.isGranted(context)) }
    var localNetworkPermanentlyDenied by remember { mutableStateOf(false) }
    var showPermissionRationale by remember { mutableStateOf(false) }
    var localNetworkPromptedFor by remember { mutableStateOf<String?>(null) }
    var pendingLocalChannel by remember { mutableStateOf<Channel?>(null) }

    // Pick up a grant (or revocation) that happened while the app was in the background,
    // for example after the user tapped "Open settings" and changed the permission there.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = LocalNetwork.isGranted(context)
                val wasGranted = localNetworkGranted
                localNetworkGranted = granted
                if (granted || wasGranted) {
                    // Granted in settings, or revoked there: the permission can be asked for again.
                    localNetworkPermanentlyDenied = false
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val openChannelNow: (Channel) -> Unit = { channel ->
        userStore.recordRecent(channel.streamUrl)
        recents = userStore.recents()
        screen = Screen.Player(channel)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        localNetworkGranted = granted
        val pending = pendingLocalChannel
        pendingLocalChannel = null
        if (granted) {
            localNetworkPermanentlyDenied = false
            pending?.let(openChannelNow)
        } else {
            // Once Android stops offering the prompt, only Settings can grant the permission.
            // The app never jumps to Settings by itself; Home offers an "Open settings" button.
            val canAskAgain = (context as? Activity)
                ?.shouldShowRequestPermissionRationale(LocalNetwork.PERMISSION) == true
            localNetworkPermanentlyDenied = !canAskAgain
            if (pending != null) {
                Toast.makeText(
                    context,
                    if (canAskAgain) {
                        "Local network access is needed to play this channel"
                    } else {
                        "Local network access is turned off for Vela TV. Enable it in Android Settings."
                    },
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    // Drop cached guides whose playlist has been removed.
    LaunchedEffect(playlists) {
        val ids = playlists.map { it.id }.toSet()
        withContext(Dispatchers.IO) { epgCache.prune(ids) }
    }

    // Ask once per playlist, as soon as a source that lives on the LAN becomes active.
    // The system prompt is preceded by the in-app permission explanation (rationale).
    LaunchedEffect(activePlaylist, localNetworkGranted) {
        val playlist = activePlaylist ?: return@LaunchedEffect
        if (!localNetworkGranted &&
            !localNetworkPermanentlyDenied &&
            localNetworkPromptedFor != playlist.id &&
            LocalNetwork.playlistNeedsPermission(playlist)
        ) {
            localNetworkPromptedFor = playlist.id
            showPermissionRationale = true
        }
    }

    LaunchedEffect(activePlaylist, localNetworkGranted) {
        val playlist = activePlaylist
        channels = emptyList()
        error = null
        if (playlist == null) return@LaunchedEffect
        // Wait for the permission answer; HomeScreen shows the "local network access needed" state.
        if (!localNetworkGranted && LocalNetwork.playlistNeedsPermission(playlist)) {
            loading = false
            return@LaunchedEffect
        }

        loading = true
        try {
            channels = withContext(Dispatchers.IO) { repository.loadChannels(playlist) }
        } catch (t: Throwable) {
            error = t.message ?: t.javaClass.simpleName
        } finally {
            loading = false
        }
    }

    // EPG: serve the disk cache while it is fresh, otherwise fetch and re-cache.
    // The Refresh button (epgRefreshKey > 0) always goes to the network.
    LaunchedEffect(activePlaylist, epgRefreshKey, localNetworkGranted) {
        val playlist = activePlaylist
        epg = EpgIndex()
        epgUpdatedAt = null
        epgError = null
        if (playlist == null) return@LaunchedEffect
        if (!localNetworkGranted && LocalNetwork.playlistNeedsPermission(playlist)) {
            epgError = "Local network access is needed to load the guide."
            return@LaunchedEffect
        }

        epgRefreshing = true
        try {
            val cached = withContext(Dispatchers.IO) { epgCache.read(playlist.id) }
            if (epgRefreshKey == 0 && cached != null && cached.ageMillis() < EpgCache.MAX_AGE_MS) {
                epg = EpgIndex(cached.programmes)
                epgUpdatedAt = cached.fetchedAt
                return@LaunchedEffect
            }

            val result = withContext(Dispatchers.IO) {
                runCatching { repository.loadXmltvEpg(playlist) }
            }
            val fetched = result.getOrNull()
            when {
                fetched != null && fetched.isNotEmpty() -> {
                    withContext(Dispatchers.IO) { epgCache.write(playlist.id, fetched) }
                    epg = EpgIndex(fetched)
                    epgUpdatedAt = System.currentTimeMillis()
                }

                cached != null -> {
                    // Network failed (or returned nothing): keep showing the stale guide if we have one.
                    epg = EpgIndex(cached.programmes)
                    epgUpdatedAt = cached.fetchedAt
                    if (fetched == null) {
                        epgError = "Could not refresh the guide — showing cached data."
                    }
                }

                fetched == null -> {
                    val reason = result.exceptionOrNull()?.message ?: "network error"
                    epgError = "Could not load the guide: $reason"
                }

                // fetched is an empty list and there is no cache: no EPG URL configured, stay quiet.
            }
        } finally {
            epgRefreshing = false
        }
    }

    val openChannel: (Channel) -> Unit = { channel ->
        if (localNetworkGranted || !LocalNetwork.isLocalUrl(channel.streamUrl)) {
            openChannelNow(channel)
        } else {
            // The playlist may be remote while its streams are on the LAN.
            if (localNetworkPermanentlyDenied) {
                Toast.makeText(
                    context,
                    "Enable local network access for Vela TV in Android Settings to play this channel",
                    Toast.LENGTH_LONG,
                ).show()
            } else {
                pendingLocalChannel = channel
                showPermissionRationale = true
            }
        }
    }

    val localNetworkBlocked = activePlaylist?.let {
        !localNetworkGranted && LocalNetwork.playlistNeedsPermission(it)
    } == true

    when (val current = screen) {
        is Screen.Home -> HomeScreen(
            playlists = playlists,
            activePlaylist = activePlaylist,
            channels = channels,
            epg = epg,
            loading = loading,
            error = error,
            favorites = favorites,
            recents = recents,
            localNetworkBlocked = localNetworkBlocked,
            localNetworkPermanentlyDenied = localNetworkPermanentlyDenied,
            onGrantLocalNetwork = {
                if (localNetworkPermanentlyDenied) {
                    openAppSettings(context)
                } else {
                    pendingLocalChannel = null
                    showPermissionRationale = true
                }
            },
            onSelectPlaylist = { activePlaylist = it },
            onAddPlaylist = { screen = Screen.AddPlaylist },
            onOpenGuide = { screen = Screen.Guide },
            onOpenLegal = { screen = Screen.Legal },
            onSelectChannel = openChannel,
            onToggleFavorite = { channel ->
                favorites = userStore.toggleFavorite(channel.streamUrl)
            },
        )

        is Screen.Player -> PlayerScreen(
            channel = current.channel,
            channels = channels,
            epg = epg,
            scaleMode = scaleMode,
            onChangeScaleMode = { mode ->
                scaleMode = mode
                userStore.setVideoScaleMode(mode)
            },
            onSelectChannel = openChannel,
            onBack = { screen = Screen.Home },
        )

        is Screen.Guide -> GuideScreen(
            playlistName = activePlaylist?.name,
            channels = channels,
            epg = epg,
            epgUpdatedAt = epgUpdatedAt,
            epgRefreshing = epgRefreshing,
            epgError = epgError,
            onRefreshEpg = {
                val playlist = activePlaylist
                if (playlist != null && !localNetworkGranted && LocalNetwork.playlistNeedsPermission(playlist)) {
                    pendingLocalChannel = null
                    if (localNetworkPermanentlyDenied) {
                        openAppSettings(context)
                    } else {
                        showPermissionRationale = true
                    }
                } else {
                    epgRefreshKey++
                }
            },
            onSelectChannel = openChannel,
            onBack = { screen = Screen.Home },
        )

        is Screen.Legal -> LegalScreen(onBack = { screen = Screen.Home })

        is Screen.AddPlaylist -> AddPlaylistScreen(
            onSave = { playlist ->
                val updated = playlists + playlist
                playlists = updated
                store.save(updated)
                activePlaylist = playlist
                screen = Screen.Home
            },
            onCancel = { screen = Screen.Home },
        )
    }

    if (showPermissionRationale) {
        LocalNetworkRationaleDialog(
            onContinue = {
                showPermissionRationale = false
                permissionLauncher.launch(LocalNetwork.PERMISSION)
            },
            onDismiss = {
                // "Not now": keep the blocked state (and the rest of the app) usable without
                // the permission; the user can ask again from the Allow access button.
                showPermissionRationale = false
                pendingLocalChannel = null
            },
        )
    }
}

/**
 * In-app permission explanation shown before Android's ACCESS_LOCAL_NETWORK prompt. The
 * `showPermissionRationale` state in VelaApp makes sure the system dialog is only launched after
 * the user has seen why local network access is needed and chosen Continue; Not now declines.
 */
@Composable
private fun LocalNetworkRationaleDialog(
    onContinue: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Allow local network access?") },
        text = {
            Text(
                "This playlist, guide or stream is on your local network (for example a NAS, " +
                    "router or TV server). Android asks for your permission before Vela TV can " +
                    "connect to devices on your own network.\n\n" +
                    "Vela TV only contacts the addresses you add. You can decline and keep using " +
                    "remote sources, and change this later in Android Settings.",
            )
        },
        confirmButton = {
            TextButton(onClick = onContinue) { Text("Continue") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Not now") }
        },
    )
}

/**
 * Opens Android's App info screen for Vela TV so the user can turn local network access back on.
 * Some builds (for example minimal TV images or automated-test images) ship without a Settings
 * app; instead of crashing on the missing intent, fall back to a short instruction.
 */
private fun openAppSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        showSettingsUnavailable(context)
    } catch (_: SecurityException) {
        showSettingsUnavailable(context)
    }
}

private fun showSettingsUnavailable(context: Context) {
    Toast.makeText(
        context,
        "Open Android Settings > Apps > Vela TV > Permissions to allow local network access",
        Toast.LENGTH_LONG,
    ).show()
}
