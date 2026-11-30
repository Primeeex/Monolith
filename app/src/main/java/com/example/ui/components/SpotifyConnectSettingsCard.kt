package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SpotifyAccountState
import com.example.data.SpotifyDistractionGuardMode
import com.example.data.SpotifyPlaylistItem
import com.example.system.SpotifyAuthAndApiClient
import com.example.ui.theme.JetBrainsMonoFontFamily

/**
 * Settings card inside Shield & Calls for entering a Spotify Developer Client ID (OAuth 2.0 PKCE),
 * following a built-in 2-minute setup tutorial, connecting a user's Spotify account,
 * configuring distraction-free lock rules, and pinning favorite study playlists.
 */
@Composable
fun SpotifyConnectSettingsCard(
    spotifyState: SpotifyAccountState,
    onSaveClientId: (String) -> Unit,
    onClearClientId: () -> Unit,
    onCopyRedirectUri: () -> Unit,
    onOpenSpotifyDashboard: () -> Unit,
    onConnectSpotify: () -> Unit,
    onDisconnectSpotify: () -> Unit,
    onRefreshPlaylists: () -> Unit,
    onSetGuardMode: (SpotifyDistractionGuardMode) -> Unit,
    onTogglePinPlaylist: (String) -> Unit,
    onPlayPlaylistPreview: (uri: String, title: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var draftClientId by remember { mutableStateOf(spotifyState.configuredClientId) }
    var showTutorial by remember { mutableStateOf(!spotifyState.isClientIdConfigured) }
    var showClientIdEditor by remember { mutableStateOf(!spotifyState.isConnected) }
    var playlistFilter by remember { mutableStateOf("") }

    LaunchedEffect(spotifyState.configuredClientId) {
        if (spotifyState.configuredClientId != draftClientId) {
            draftClientId = spotifyState.configuredClientId
        }
    }

    LaunchedEffect(spotifyState.isConnected) {
        if (spotifyState.isConnected) {
            showTutorial = false
            showClientIdEditor = false
        } else {
            showClientIdEditor = true
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (spotifyState.isConnected) {
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)
            } else {
                MaterialTheme.colorScheme.outline
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("spotify_settings_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                if (spotifyState.isConnected) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (spotifyState.isConnected) {
                                Icons.Default.CheckCircle
                            } else {
                                Icons.Default.MusicNote
                            },
                            contentDescription = null,
                            tint = if (spotifyState.isConnected) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "SPOTIFY FOCUS BRIDGE",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (spotifyState.isConnected) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                        Text(
                            text = if (spotifyState.isConnected) {
                                "Connected: ${spotifyState.displayName.ifBlank { "Spotify Account" }}"
                            } else {
                                "Play Spotify Inside Monolith"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (spotifyState.isConnected && spotifyState.productTier.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = spotifyState.productTier.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (spotifyState.isClientIdConfigured) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        }
                    ) {
                        Text(
                            text = if (spotifyState.isClientIdConfigured) "ID READY" else "SETUP",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (spotifyState.isClientIdConfigured) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Text(
                text = "Control shuffle, repeat, track scrubbing, and play any song or playlist from your Spotify account inside a calm, monochrome study jukebox — zero album-art rabbit holes or feeds.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            spotifyState.statusMessage?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            // Collapsible Step-by-Step Setup Tutorial
            Surface(
                onClick = { showTutorial = !showTutorial },
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(
                    1.dp,
                    if (showTutorial) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.outline
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("spotify_tutorial_toggle")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.HelpOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "How to get your free Spotify Client ID (2 min)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Icon(
                        imageVector = if (showTutorial) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = if (showTutorial) "Hide Spotify setup guide" else "Show Spotify setup guide",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            AnimatedVisibility(
                visible = showTutorial,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                SpotifySetupTutorialCard(
                    onCopyRedirectUri = onCopyRedirectUri,
                    onOpenSpotifyDashboard = onOpenSpotifyDashboard
                )
            }

            // Spotify Client ID Configuration Field
            if (spotifyState.isConnected && !showClientIdEditor) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val maskedId = spotifyState.configuredClientId.let { id ->
                        if (id.length > 8) "${id.take(6)}••••${id.takeLast(4)}" else id
                    }
                    Text(
                        text = "Client ID: $maskedId",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(
                        onClick = { showClientIdEditor = true },
                        modifier = Modifier.testTag("edit_spotify_client_id_button")
                    ) {
                        Text("Change ID", style = MaterialTheme.typography.labelMedium)
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Key,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "SPOTIFY CLIENT ID (PKCE • NO SECRET NEEDED)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (spotifyState.isUsingCustomClientId) {
                                IconButton(
                                    onClick = {
                                        draftClientId = ""
                                        onClearClientId()
                                    },
                                    modifier = Modifier
                                        .size(32.dp)
                                        .testTag("clear_spotify_client_id_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Clear saved Spotify Client ID",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = draftClientId,
                            onValueChange = { input ->
                                draftClientId = input.filterNot { it.isWhitespace() }.take(64)
                            },
                            placeholder = { Text("Paste 32-char Client ID from Spotify Dashboard") },
                            singleLine = true,
                            trailingIcon = {
                                if (draftClientId.isNotEmpty()) {
                                    IconButton(onClick = { draftClientId = "" }) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Clear input",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = { onSaveClientId(draftClientId) }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("spotify_client_id_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { onSaveClientId(draftClientId) },
                                enabled = draftClientId.isNotBlank() && draftClientId != spotifyState.configuredClientId,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("save_spotify_client_id_button")
                            ) {
                                Text(
                                    text = if (spotifyState.isClientIdConfigured && draftClientId == spotifyState.configuredClientId) {
                                        "Client ID Saved"
                                    } else {
                                        "Save Client ID"
                                    },
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }

                            if (spotifyState.isConnected) {
                                TextButton(onClick = { showClientIdEditor = false }) {
                                    Text("Done")
                                }
                            }
                        }
                    }
                }
            }

            if (!spotifyState.isConnected) {
                Button(
                    onClick = {
                        if (draftClientId.isNotBlank() && draftClientId != spotifyState.configuredClientId) {
                            onSaveClientId(draftClientId)
                        }
                        onConnectSpotify()
                    },
                    enabled = !spotifyState.isAuthorizing,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("connect_spotify_button")
                ) {
                    if (spotifyState.isAuthorizing) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Connecting Spotify...")
                    } else {
                        Icon(
                            imageVector = Icons.Default.MusicNote,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Connect Spotify Account",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            } else {
                // Distraction-Free Lock Rule Selector
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "DISTRACTION-FREE LOCK RULE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    SpotifyDistractionGuardMode.entries.forEach { mode ->
                        val selected = spotifyState.guardMode == mode
                        Surface(
                            onClick = { onSetGuardMode(mode) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                            } else {
                                MaterialTheme.colorScheme.background
                            },
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("spotify_guard_mode_${mode.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (selected) {
                                        Icons.Default.RadioButtonChecked
                                    } else {
                                        Icons.Default.RadioButtonUnchecked
                                    },
                                    contentDescription = null,
                                    tint = if (selected) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                Column {
                                    Text(
                                        text = mode.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = mode.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Pinned Study Playlists Preview
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "PIN STUDY PLAYLISTS (${spotifyState.playlists.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    IconButton(
                        onClick = onRefreshPlaylists,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("refresh_spotify_playlists_button")
                    ) {
                        if (spotifyState.isLoadingLibrary) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refresh Spotify playlists",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                if (spotifyState.playlists.isNotEmpty()) {
                    if (spotifyState.playlists.size > 6) {
                        OutlinedTextField(
                            value = playlistFilter,
                            onValueChange = { playlistFilter = it.take(50) },
                            placeholder = { Text("Filter ${spotifyState.playlists.size} playlists...") },
                            singleLine = true,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            trailingIcon = {
                                if (playlistFilter.isNotEmpty()) {
                                    IconButton(onClick = { playlistFilter = "" }) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Clear playlist filter",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("spotify_settings_playlist_filter")
                        )
                    }

                    val filteredPlaylists = remember(spotifyState.playlists, playlistFilter) {
                        val q = playlistFilter.trim().lowercase()
                        if (q.isEmpty()) {
                            spotifyState.playlists
                        } else {
                            spotifyState.playlists.filter {
                                it.name.lowercase().contains(q) || it.ownerName.lowercase().contains(q)
                            }
                        }
                    }

                    if (filteredPlaylists.isEmpty()) {
                        Text(
                            text = "No playlists match \"$playlistFilter\".",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (filteredPlaylists.size <= 5) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("spotify_settings_playlist_list")
                        ) {
                            filteredPlaylists.forEach { playlist ->
                                SettingsPlaylistRow(
                                    playlist = playlist,
                                    onTogglePinPlaylist = onTogglePinPlaylist,
                                    onPlayPlaylistPreview = onPlayPlaylistPreview
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(340.dp)
                                .testTag("spotify_settings_playlist_list")
                        ) {
                            items(items = filteredPlaylists, key = { it.id }) { playlist ->
                                SettingsPlaylistRow(
                                    playlist = playlist,
                                    onTogglePinPlaylist = onTogglePinPlaylist,
                                    onPlayPlaylistPreview = onPlayPlaylistPreview
                                )
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = onDisconnectSpotify,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("disconnect_spotify_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.LinkOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Disconnect Spotify Account",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsPlaylistRow(
    playlist: SpotifyPlaylistItem,
    onTogglePinPlaylist: (String) -> Unit,
    onPlayPlaylistPreview: (uri: String, title: String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(
            1.dp,
            if (playlist.isPinned) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outline
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(
                onClick = { onTogglePinPlaylist(playlist.id) },
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = if (playlist.isPinned) {
                        Icons.Default.PushPin
                    } else {
                        Icons.Outlined.PushPin
                    },
                    contentDescription = if (playlist.isPinned) "Unpin playlist" else "Pin playlist",
                    tint = if (playlist.isPinned) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = playlist.subtitleText(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = { onPlayPlaylistPreview(playlist.uri, playlist.name) },
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Play ${playlist.name}",
                    tint = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}

@Composable
private fun SpotifySetupTutorialCard(
    onCopyRedirectUri: () -> Unit,
    onOpenSpotifyDashboard: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("spotify_tutorial_content")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "QUICK 3-STEP SETUP",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )

            TutorialStepRow(
                stepNumber = "1",
                title = "Open Spotify Developer Dashboard",
                body = "Sign in with your regular Spotify account at developer.spotify.com/dashboard and tap Create app."
            )

            TutorialStepRow(
                stepNumber = "2",
                title = "Add Monolith's Redirect URI & Web API",
                body = "Name it \"Monolith\", check the \"Web API\" box, and paste the exact Redirect URI below:"
            )

            Surface(
                onClick = onCopyRedirectUri,
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("copy_spotify_redirect_uri_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = SpotifyAuthAndApiClient.REDIRECT_URI,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copy redirect URI",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "COPY",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }

            TutorialStepRow(
                stepNumber = "3",
                title = "Copy your Client ID & Paste Below",
                body = "Tap Save → Settings, copy the 32-character Client ID (never share or enter a Client Secret), paste it below, and tap Connect Spotify Account."
            )

            OutlinedButton(
                onClick = onOpenSpotifyDashboard,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .testTag("open_spotify_dashboard_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Open Spotify Developer Dashboard",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            Text(
                text = "Note: Spotify's Web API requires Spotify Premium for remote playback, shuffle, and repeat. Standard media controls work with any music app without setup.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TutorialStepRow(
    stepNumber: String,
    title: String,
    body: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stepNumber,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
