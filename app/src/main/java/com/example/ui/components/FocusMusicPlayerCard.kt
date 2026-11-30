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
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.NowPlayingInfo
import com.example.data.RepeatMode
import com.example.data.SpotifyDistractionGuardMode
import com.example.data.SpotifyPlaylistItem
import com.example.data.SpotifySearchResults
import com.example.ui.theme.JetBrainsMonoFontFamily

/**
 * Upgraded distraction-free Music Player Deck used in both the Lock Vault and the Overlay Lock.
 * Supports Shuffle, Repeat (Off / All / Track), live seekable progress scrubber, +/-10s quick seek,
 * volume control, and a calm monochrome Spotify Focus Jukebox with a per-session anti-distraction budget.
 */
@Composable
fun FocusMusicPlayerContent(
    nowPlaying: NowPlayingInfo,
    mediaVolume: Float,
    spotifyConnected: Boolean,
    spotifyPlaylists: List<SpotifyPlaylistItem>,
    spotifyGuardMode: SpotifyDistractionGuardMode,
    spotifySearchResults: SpotifySearchResults,
    isSpotifySearching: Boolean,
    jukeboxPicksRemaining: Int,
    jukeboxCooldownSec: Int,
    isLockedMode: Boolean,
    allowInlineSearchInput: Boolean = true,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onUpdateVolume: (Float) -> Unit,
    onSearchSpotify: (String) -> Unit,
    onPlaySpotifyUri: (uri: String, label: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showJukebox by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }

    val durationMs = nowPlaying.durationMillis.coerceAtLeast(0L)
    val liveFraction = if (durationMs > 0L) {
        (nowPlaying.positionMillis.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    LaunchedEffect(liveFraction, isScrubbing) {
        if (!isScrubbing) {
            scrubFraction = liveFraction
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Track Header + Source / Spotify Device Badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (nowPlaying.isPlaying) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.MusicNote,
                        contentDescription = null,
                        tint = if (nowPlaying.isPlaying) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = nowPlaying.title.ifBlank { "Focus Music Player" },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("music_track_title")
                    )
                    val subtitle = buildString {
                        append(nowPlaying.artist.ifBlank { "Controls Spotify, YouTube Music & system audio" })
                        if (nowPlaying.album.isNotBlank() && nowPlaying.album != nowPlaying.title) {
                            append(" • ")
                            append(nowPlaying.album)
                        }
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            val badgeText = when {
                spotifyConnected && nowPlaying.deviceName.isNotBlank() -> "SPOTIFY • ${nowPlaying.deviceName.take(10)}"
                spotifyConnected -> "SPOTIFY"
                nowPlaying.sourceApp.isNotBlank() -> nowPlaying.sourceApp
                else -> ""
            }
            if (badgeText.isNotBlank()) {
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (spotifyConnected) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.tertiaryContainer
                    }
                ) {
                    Text(
                        text = badgeText.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (spotifyConnected) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.tertiary
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Track Progress Scrubber & Timestamps (when track duration is known)
        if (durationMs > 0L) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Slider(
                    value = scrubFraction,
                    onValueChange = { value ->
                        isScrubbing = true
                        scrubFraction = value.coerceIn(0f, 1f)
                    },
                    onValueChangeFinished = {
                        val targetMs = (scrubFraction * durationMs).toLong()
                        isScrubbing = false
                        onSeekTo(targetMs)
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .testTag("music_seek_slider")
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val shownPosition = if (isScrubbing) (scrubFraction * durationMs).toLong() else nowPlaying.positionMillis
                    Text(
                        text = formatTrackTime(shownPosition),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatTrackTime(durationMs),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Full Transport Bar: Shuffle | Prev | Play/Pause | Next | Repeat
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onToggleShuffle,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (nowPlaying.shuffleEnabled) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            Color.Transparent
                        }
                    )
                    .testTag("music_shuffle_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Shuffle,
                    contentDescription = if (nowPlaying.shuffleEnabled) "Shuffle On" else "Shuffle Off",
                    tint = if (nowPlaying.shuffleEnabled) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(21.dp)
                )
            }

            IconButton(
                onClick = onSkipPrevious,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .testTag("music_prev_button")
            ) {
                Icon(
                    imageVector = Icons.Default.SkipPrevious,
                    contentDescription = "Previous track",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(24.dp)
                )
            }

            IconButton(
                onClick = onTogglePlayPause,
                modifier = Modifier
                    .size(60.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .testTag("music_play_pause_button")
            ) {
                Icon(
                    imageVector = if (nowPlaying.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (nowPlaying.isPlaying) "Pause" else "Play",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(30.dp)
                )
            }

            IconButton(
                onClick = onSkipNext,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .testTag("music_next_button")
            ) {
                Icon(
                    imageVector = Icons.Default.SkipNext,
                    contentDescription = "Next track",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(24.dp)
                )
            }

            IconButton(
                onClick = onCycleRepeat,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (nowPlaying.repeatMode != RepeatMode.OFF) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            Color.Transparent
                        }
                    )
                    .testTag("music_repeat_button")
            ) {
                Icon(
                    imageVector = if (nowPlaying.repeatMode == RepeatMode.TRACK) {
                        Icons.Default.RepeatOne
                    } else {
                        Icons.Default.Repeat
                    },
                    contentDescription = nowPlaying.repeatMode.label,
                    tint = if (nowPlaying.repeatMode != RepeatMode.OFF) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(21.dp)
                )
            }
        }

        // Secondary Quick-Seek (-10s / +10s) + Mode Status Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = { onSeekBy(-10_000L) },
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier
                    .height(36.dp)
                    .testTag("music_rewind_10_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Replay10,
                        contentDescription = "Rewind 10 seconds",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "-10s",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = buildString {
                    append(if (nowPlaying.shuffleEnabled) "SHUFFLE ON" else "SHUFFLE OFF")
                    append(" • ")
                    append(
                        when (nowPlaying.repeatMode) {
                            RepeatMode.OFF -> "REPEAT OFF"
                            RepeatMode.CONTEXT -> "REPEAT ALL"
                            RepeatMode.TRACK -> "REPEAT ONE"
                        }
                    )
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                onClick = { onSeekBy(10_000L) },
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier
                    .height(36.dp)
                    .testTag("music_forward_10_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "+10s",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Icon(
                        imageVector = Icons.Default.Forward10,
                        contentDescription = "Forward 10 seconds",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Volume Control Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                contentDescription = "Music volume",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Slider(
                value = mediaVolume,
                onValueChange = onUpdateVolume,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("music_volume_slider")
            )
        }

        // Distraction-Free Spotify Focus Jukebox Toggle
        if (spotifyConnected) {
            val canPickNow = !isLockedMode || (jukeboxPicksRemaining > 0 && jukeboxCooldownSec == 0)
            Surface(
                onClick = { showJukebox = !showJukebox },
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.background.copy(alpha = 0.8f),
                border = BorderStroke(
                    1.dp,
                    if (showJukebox) {
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
                    } else {
                        MaterialTheme.colorScheme.outline
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("spotify_jukebox_toggle")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "Spotify Focus Jukebox",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = when {
                                    !isLockedMode -> "Monochrome playlists & search"
                                    jukeboxCooldownSec > 0 -> "Focus settle cooldown (${jukeboxCooldownSec}s)"
                                    jukeboxPicksRemaining <= 0 -> "Session pick budget used (0/3 left)"
                                    spotifyGuardMode == SpotifyDistractionGuardMode.PLAYLISTS_ONLY ->
                                        "Playlists only • $jukeboxPicksRemaining picks left"
                                    else ->
                                        "No-distraction text UI • $jukeboxPicksRemaining picks left"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(
                        imageVector = if (showJukebox) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = if (showJukebox) "Collapse Spotify jukebox" else "Open Spotify jukebox",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            AnimatedVisibility(
                visible = showJukebox,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("spotify_jukebox_drawer")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (isLockedMode && jukeboxPicksRemaining <= 0) {
                            Text(
                                text = "Focus Guard: All 3 session music picks used so you stay locked in. Shuffle, repeat, and skip remain available.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else if (isLockedMode && jukeboxCooldownSec > 0) {
                            Text(
                                text = "Settling into your music (${jukeboxCooldownSec}s cooldown before next pick)...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        } else {
                            // Guided Search Input (Only when GUIDED_SEARCH and allowed)
                            val showSearchBox = allowInlineSearchInput &&
                                (!isLockedMode || spotifyGuardMode == SpotifyDistractionGuardMode.GUIDED_SEARCH)

                            if (showSearchBox) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it.take(60) },
                                        placeholder = { Text("Search any Spotify song or playlist...") },
                                        singleLine = true,
                                        trailingIcon = {
                                            if (searchQuery.isNotEmpty()) {
                                                IconButton(onClick = {
                                                    searchQuery = ""
                                                    onSearchSpotify("")
                                                }) {
                                                    Icon(
                                                        imageVector = Icons.Default.Close,
                                                        contentDescription = "Clear search",
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        },
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                        keyboardActions = KeyboardActions(
                                            onSearch = { onSearchSpotify(searchQuery) }
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("spotify_jukebox_search_input")
                                    )
                                    Surface(
                                        onClick = { onSearchSpotify(searchQuery) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("spotify_jukebox_search_button")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            if (isSpotifySearching) {
                                                CircularProgressIndicator(
                                                    strokeWidth = 2.dp,
                                                    color = MaterialTheme.colorScheme.secondary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Default.Search,
                                                    contentDescription = "Search Spotify",
                                                    tint = MaterialTheme.colorScheme.secondary
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Monochrome Search Results (no clickbait thumbnails)
                            val hasSearchResults = spotifySearchResults.tracks.isNotEmpty() ||
                                spotifySearchResults.playlists.isNotEmpty()
                            if (searchQuery.isNotBlank() && hasSearchResults) {
                                Text(
                                    text = "SEARCH RESULTS (TAP TO PLAY & AUTO-HIDE)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                spotifySearchResults.tracks.take(4).forEach { track ->
                                    MonochromeJukeboxRow(
                                        title = track.title,
                                        subtitle = "${track.artist} • ${formatTrackTime(track.durationMillis)}",
                                        isPinned = false,
                                        enabled = canPickNow,
                                        onClick = {
                                            onPlaySpotifyUri(track.uri, track.title)
                                            if (isLockedMode) showJukebox = false
                                        }
                                    )
                                }
                                spotifySearchResults.playlists.take(4).forEach { pl ->
                                    MonochromeJukeboxRow(
                                        title = pl.name,
                                        subtitle = pl.subtitleText(prefix = "Playlist"),
                                        isPinned = pl.isPinned,
                                        enabled = canPickNow,
                                        onClick = {
                                            onPlaySpotifyUri(pl.uri, pl.name)
                                            if (isLockedMode) showJukebox = false
                                        }
                                    )
                                }
                            }

                            // User's Pinned & Saved Study Playlists (All loaded playlists)
                            if (spotifyPlaylists.isNotEmpty()) {
                                var localPlaylistFilter by remember { mutableStateOf("") }
                                val filteredPlaylists = remember(spotifyPlaylists, localPlaylistFilter) {
                                    val q = localPlaylistFilter.trim().lowercase()
                                    if (q.isEmpty()) {
                                        spotifyPlaylists
                                    } else {
                                        spotifyPlaylists.filter {
                                            it.name.lowercase().contains(q) || it.ownerName.lowercase().contains(q)
                                        }
                                    }
                                }

                                Text(
                                    text = "YOUR STUDY PLAYLISTS (${spotifyPlaylists.size})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                if (allowInlineSearchInput && spotifyPlaylists.size > 6) {
                                    OutlinedTextField(
                                        value = localPlaylistFilter,
                                        onValueChange = { localPlaylistFilter = it.take(50) },
                                        placeholder = { Text("Filter your playlists...") },
                                        singleLine = true,
                                        trailingIcon = {
                                            if (localPlaylistFilter.isNotEmpty()) {
                                                IconButton(onClick = { localPlaylistFilter = "" }) {
                                                    Icon(
                                                        imageVector = Icons.Default.Close,
                                                        contentDescription = "Clear playlist filter",
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("spotify_jukebox_playlist_filter")
                                    )
                                }

                                if (filteredPlaylists.isEmpty()) {
                                    Text(
                                        text = "No playlists match \"$localPlaylistFilter\".",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else if (filteredPlaylists.size <= 5) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("spotify_jukebox_playlist_list")
                                    ) {
                                        filteredPlaylists.forEach { playlist ->
                                            MonochromeJukeboxRow(
                                                title = playlist.name,
                                                subtitle = playlist.subtitleText(),
                                                isPinned = playlist.isPinned,
                                                enabled = canPickNow,
                                                onClick = {
                                                    onPlaySpotifyUri(playlist.uri, playlist.name)
                                                    if (isLockedMode) showJukebox = false
                                                }
                                            )
                                        }
                                    }
                                } else {
                                    LazyColumn(
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(260.dp)
                                            .testTag("spotify_jukebox_playlist_list")
                                    ) {
                                        items(items = filteredPlaylists, key = { it.id }) { playlist ->
                                            MonochromeJukeboxRow(
                                                title = playlist.name,
                                                subtitle = playlist.subtitleText(),
                                                isPinned = playlist.isPinned,
                                                enabled = canPickNow,
                                                onClick = {
                                                    onPlaySpotifyUri(playlist.uri, playlist.name)
                                                    if (isLockedMode) showJukebox = false
                                                }
                                            )
                                        }
                                    }
                                }
                            } else if (!hasSearchResults) {
                                Text(
                                    text = "No playlists loaded yet. Search a track above or refresh your Spotify library in Shield & Calls.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
private fun MonochromeJukeboxRow(
    title: String,
    subtitle: String,
    isPinned: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (isPinned) Icons.Default.PushPin else Icons.Default.LibraryMusic,
                contentDescription = null,
                tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = "Play $title",
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

internal fun formatTrackTime(millis: Long): String {
    val totalSec = (millis / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%d:%02d".format(mins, secs)
}
