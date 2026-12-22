package dev.velatv.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.velatv.app.model.Playlist
import dev.velatv.app.model.PlaylistKind
import java.util.UUID

@Composable
fun AddPlaylistScreen(onSave: (Playlist) -> Unit, onCancel: () -> Unit) {
    var kind by remember { mutableStateOf(PlaylistKind.M3U) }
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var server by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var epgUrl by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            // Edge-to-edge: keep the form clear of the system bars and above the keyboard.
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
    ) {
        Text(
            text = "Add playlist",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(16.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FilterChip(
                selected = kind == PlaylistKind.M3U,
                onClick = { kind = PlaylistKind.M3U; validationError = null },
                label = { Text("M3U / M3U8 URL") },
            )
            FilterChip(
                selected = kind == PlaylistKind.XTREAM,
                onClick = { kind = PlaylistKind.XTREAM; validationError = null },
                label = { Text("Xtream Codes") },
            )
        }
        Spacer(Modifier.height(16.dp))

        Column(
            modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Display name (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            if (kind == PlaylistKind.M3U) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Playlist URL (http:// or https://)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                OutlinedTextField(
                    value = server,
                    onValueChange = { server = it },
                    label = { Text("Server (host:port or full URL)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Username") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            OutlinedTextField(
                value = epgUrl,
                onValueChange = { epgUrl = it },
                label = { Text("XMLTV EPG URL (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(Modifier.height(16.dp))

        validationError?.let { message ->
            Text(text = message, color = MaterialTheme.colorScheme.error)
            Spacer(Modifier.height(8.dp))
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(onClick = {
                val trimmedName = name.trim()
                val error = when (kind) {
                    PlaylistKind.M3U ->
                        if (url.isBlank()) "Enter a playlist URL." else null

                    PlaylistKind.XTREAM ->
                        if (server.isBlank()) "Enter the server address." else null
                }
                if (error != null) {
                    validationError = error
                    return@Button
                }
                val fallbackName = when (kind) {
                    PlaylistKind.M3U -> url.trim().substringAfterLast('/').substringBefore('?')
                        .ifBlank { "M3U playlist" }

                    PlaylistKind.XTREAM -> server.trim().removePrefix("http://").removePrefix("https://")
                        .trimEnd('/').ifBlank { "Xtream" }
                }
                onSave(
                    Playlist(
                        id = UUID.randomUUID().toString(),
                        name = trimmedName.ifBlank { fallbackName },
                        kind = kind,
                        url = url.trim().takeIf { it.isNotBlank() },
                        server = server.trim().takeIf { it.isNotBlank() },
                        username = username.trim().takeIf { it.isNotBlank() },
                        password = password.takeIf { it.isNotBlank() },
                        epgUrl = epgUrl.trim().takeIf { it.isNotBlank() },
                    ),
                )
            }) { Text("Save playlist") }

            TextButton(onClick = onCancel) { Text("Cancel") }
        }
    }
}
