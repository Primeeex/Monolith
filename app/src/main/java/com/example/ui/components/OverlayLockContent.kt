package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Forest
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.filled.Emergency
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Warning
import com.example.R
import com.example.data.ActiveLockSnapshot
import com.example.data.CallAllowPolicy
import com.example.data.NowPlayingInfo
import com.example.data.SoundscapeType
import com.example.data.SpotifyDistractionGuardMode
import com.example.data.SpotifyPlaylistItem
import com.example.data.SpotifySearchResults
import com.example.data.StrictnessMode
import com.example.data.StudyQuoteLibrary
import com.example.data.TrustedContactEntity
import com.example.system.StudyVaultRuntimeBus
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class OverlayUiState(
    val snapshot: ActiveLockSnapshot = ActiveLockSnapshot(),
    val remainingMillis: Long = 0L,
    val nowPlaying: NowPlayingInfo = NowPlayingInfo(),
    val mediaVolume: Float = 0.6f,
    val blockedCount: Int = 0,
    val ambientNoiseEnabled: Boolean = false,
    val activeSoundscape: SoundscapeType = SoundscapeType.RAIN,
    val ambientVolume: Float = 0.55f,
    val isMinimizedForCall: Boolean = false,
    val trustedContacts: List<TrustedContactEntity> = emptyList(),
    val callModeGraceRemainingSec: Int = 0,
    val callModeConfirmedActive: Boolean = false,
    val callModeCooldownSec: Int = 0,
    val guardAlertMessage: String? = null,
    val spotifyConnected: Boolean = false,
    val spotifyPlaylists: List<SpotifyPlaylistItem> = emptyList(),
    val spotifyGuardMode: SpotifyDistractionGuardMode = SpotifyDistractionGuardMode.GUIDED_SEARCH,
    val spotifySearchResults: SpotifySearchResults = SpotifySearchResults(),
    val isSpotifySearching: Boolean = false,
    val jukeboxPicksRemaining: Int = StudyVaultRuntimeBus.MAX_LOCKED_JUKEBOX_PICKS,
    val jukeboxCooldownSec: Int = 0
)

@Composable
fun OverlayLockScreenContent(
    state: OverlayUiState,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onChangeVolume: (Float) -> Unit,
    onSearchSpotify: (String) -> Unit,
    onPlaySpotifyUri: (uri: String, label: String) -> Unit,
    onToggleAmbientNoise: (Boolean) -> Unit,
    onSelectSoundscape: (SoundscapeType) -> Unit,
    onChangeAmbientVolume: (Float) -> Unit,
    onDialNumber: (String) -> Unit,
    onRestoreFullOverlay: () -> Unit,
    onRefreshQuote: () -> Unit,
    onVerifyPartnerPin: (String) -> Boolean,
    onConfirmEmergencyEndStudy: () -> Unit
) {
    if (state.isMinimizedForCall) {
        CompactCallModeBanner(
            remainingMillis = state.remainingMillis,
            callConfirmedActive = state.callModeConfirmedActive,
            graceRemainingSec = state.callModeGraceRemainingSec,
            onRestoreFullOverlay = onRestoreFullOverlay
        )
        return
    }

    var showCallDrawer by remember { mutableStateOf(false) }
    var showEmergencyDrawer by remember { mutableStateOf(false) }
    val isUnbypassable = state.snapshot.noEmergencyEnd ||
        state.snapshot.strictnessMode == StrictnessMode.IRONCLAD

    val batterySaver = state.snapshot.batterySaverEnabled
    val totalMillis = (state.snapshot.endEpochMillis - state.snapshot.startEpochMillis).coerceAtLeast(1L)
    val rawProgress = (1f - (state.remainingMillis.toFloat() / totalMillis.toFloat())).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = if (batterySaver) 0 else 500),
        label = "overlay_progress"
    )
    val displayProgress = if (batterySaver) rawProgress else animatedProgress
    val unlockTime = remember(state.snapshot.endEpochMillis) {
        if (state.snapshot.endEpochMillis > 0L) {
            SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(state.snapshot.endEpochMillis))
        } else {
            "--:--"
        }
    }

    val activeEnvironment = if (state.ambientNoiseEnabled) {
        state.activeSoundscape
    } else {
        SoundscapeType.OFF
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_vault_backdrop_1795977728080),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(if (activeEnvironment != SoundscapeType.OFF) 0.24f else 0.48f)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.background.copy(alpha = 0.46f),
                            MaterialTheme.colorScheme.background.copy(alpha = 0.70f),
                            MaterialTheme.colorScheme.background.copy(alpha = 0.92f)
                        )
                    )
                )
        )
        AmbientEnvironmentBackdrop(
            environment = activeEnvironment,
            intensity = 1.0f,
            batterySaverEnabled = batterySaver
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 580.dp)
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 44.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Overlay Shield Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isUnbypassable) {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.92f)
                    } else {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isUnbypassable) {
                            MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (isUnbypassable) Icons.Default.Shield else Icons.Default.Layers,
                            contentDescription = null,
                            tint = if (isUnbypassable) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = when {
                                state.snapshot.noEmergencyEnd -> "ZERO-ESCAPE LOCK"
                                state.snapshot.strictnessMode == StrictnessMode.IRONCLAD -> "IRONCLAD SEAL"
                                else -> "MONOLITH OVERLAY LOCK"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isUnbypassable) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (batterySaver) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.88f),
                            modifier = Modifier.testTag("overlay_battery_saver_badge")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.BatterySaver,
                                    contentDescription = "Battery Saver active",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "ECO",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.NotificationsOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (state.blockedCount > 0) "${state.blockedCount} BLOCKED" else "SHIELD ON",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Anti-Bypass Guard Alert Banner (e.g., auto-reseal after Call Mode exit)
            AnimatedVisibility(
                visible = state.guardAlertMessage != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("overlay_guard_alert_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = state.guardAlertMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            // Countdown Halo
            val primaryColor = MaterialTheme.colorScheme.primary
            val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
            Box(
                modifier = Modifier.size(228.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokePx = 7.dp.toPx()
                    val inset = strokePx / 2f + 4.dp.toPx()
                    val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                    val topLeft = Offset(inset, inset)
                    drawArc(
                        color = trackColor,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = primaryColor,
                        startAngle = -90f,
                        sweepAngle = (360f * displayProgress).coerceAtLeast(3f),
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = formatOverlayClock(state.remainingMillis),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 44.sp,
                        letterSpacing = (-1.4).sp,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.testTag("overlay_countdown_text")
                    )
                    Text(
                        text = if (batterySaver) {
                            "UNLOCKS $unlockTime • ECO 15S"
                        } else {
                            "UNLOCKS AT $unlockTime"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (batterySaver) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            if (state.snapshot.intention.isNotBlank()) {
                Text(
                    text = state.snapshot.intention,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Motivational Study Quote Anchor
            val overlayQuote = remember(
                state.snapshot.focusQuoteText,
                state.snapshot.focusQuoteAuthor,
                state.snapshot.focusQuoteTag
            ) {
                StudyQuoteLibrary.resolveForSession(
                    quoteText = state.snapshot.focusQuoteText,
                    quoteAuthor = state.snapshot.focusQuoteAuthor,
                    quoteTag = state.snapshot.focusQuoteTag
                )
            }
            FocusQuoteAnchorCard(
                quote = overlayQuote,
                onRefreshQuote = onRefreshQuote,
                compact = true
            )

            // Background Ambient Noise Player Card (White Noise / Rain / Forest — can be activated or off)
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.GraphicEq,
                                contentDescription = null,
                                tint = if (state.ambientNoiseEnabled) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "Ambient Noise Player",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (state.ambientNoiseEnabled && batterySaver) {
                                        "${state.activeSoundscape.title} • Eco pulse (11 kHz)"
                                    } else if (state.ambientNoiseEnabled) {
                                        "Playing ${state.activeSoundscape.title} in background"
                                    } else {
                                        "Inactive — tap switch to play"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Switch(
                            checked = state.ambientNoiseEnabled,
                            onCheckedChange = onToggleAmbientNoise,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                checkedTrackColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("overlay_ambient_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val soundOptions = listOf(
                            SoundscapeType.WHITE_NOISE to Icons.Default.Air,
                            SoundscapeType.RAIN to Icons.Default.WaterDrop,
                            SoundscapeType.FOREST to Icons.Default.Forest
                        )
                        soundOptions.forEach { (type, icon) ->
                            val isSelected = state.ambientNoiseEnabled && state.activeSoundscape == type
                            Surface(
                                onClick = { onSelectSoundscape(type) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("overlay_noise_${type.name.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = type.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    if (state.ambientNoiseEnabled) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Ambient noise volume",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Slider(
                                value = state.ambientVolume,
                                onValueChange = onChangeAmbientVolume,
                                valueRange = 0.08f..1f,
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.primary,
                                    activeTrackColor = MaterialTheme.colorScheme.primary,
                                    inactiveTrackColor = MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("overlay_ambient_volume_slider")
                            )
                        }
                    }
                }
            }

            // Upgraded Distraction-Free Music Player & Spotify Focus Jukebox Card
            if (state.snapshot.allowMusicDuringLock) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FocusMusicPlayerContent(
                        nowPlaying = state.nowPlaying,
                        mediaVolume = state.mediaVolume,
                        spotifyConnected = state.spotifyConnected,
                        spotifyPlaylists = state.spotifyPlaylists,
                        spotifyGuardMode = state.spotifyGuardMode,
                        spotifySearchResults = state.spotifySearchResults,
                        isSpotifySearching = state.isSpotifySearching,
                        jukeboxPicksRemaining = state.jukeboxPicksRemaining,
                        jukeboxCooldownSec = state.jukeboxCooldownSec,
                        isLockedMode = true,
                        allowInlineSearchInput = true,
                        onTogglePlayPause = onTogglePlayPause,
                        onSkipPrevious = onSkipPrevious,
                        onSkipNext = onSkipNext,
                        onSeekTo = onSeekTo,
                        onSeekBy = onSeekBy,
                        onToggleShuffle = onToggleShuffle,
                        onCycleRepeat = onCycleRepeat,
                        onUpdateVolume = onChangeVolume,
                        onSearchSpotify = onSearchSpotify,
                        onPlaySpotifyUri = onPlaySpotifyUri,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

            // Calls Access Drawer (Shown ONLY if user allowed calls during lock)
            if (state.snapshot.allowCallsDuringLock) {
                AnimatedVisibility(
                    visible = !showCallDrawer,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Button(
                        onClick = { showCallDrawer = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.secondary
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(vertical = 15.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("overlay_calls_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Call,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (state.callModeCooldownSec > 0) {
                                "Phone Calls (Cooldown ${state.callModeCooldownSec}s • SOS Open)"
                            } else if (state.snapshot.callAllowPolicy == CallAllowPolicy.WHITELIST_ONLY) {
                                "Whitelisted Calls & Emergency SOS"
                            } else {
                                "Phone Calls & Emergency Dialer"
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                AnimatedVisibility(
                    visible = showCallDrawer,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    OverlayQuickCallCard(
                        callAllowPolicy = state.snapshot.callAllowPolicy,
                        trustedContacts = state.trustedContacts,
                        cooldownSec = state.callModeCooldownSec,
                        onDialNumber = { number ->
                            showCallDrawer = false
                            onDialNumber(number)
                        },
                        onClose = { showCallDrawer = false }
                    )
                }
            }

            // Zero-Escape / Ironclad Unbypassable Seal vs Emergency Override
            if (isUnbypassable) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("overlay_zero_escape_seal")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (state.snapshot.noEmergencyEnd) {
                                "NO EMERGENCY EXIT • SEALED UNTIL $unlockTime"
                            } else {
                                "IRONCLAD SEAL • NO EARLY EXIT UNTIL $unlockTime"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            } else {
                AnimatedVisibility(
                    visible = !showEmergencyDrawer,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    OutlinedButton(
                        onClick = { showEmergencyDrawer = true },
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(vertical = 14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("overlay_emergency_end_button")
                    ) {
                        Icon(
                            imageVector = if (state.snapshot.strictnessMode == StrictnessMode.PARTNER_PIN) {
                                Icons.Default.Key
                            } else {
                                Icons.Default.PowerSettingsNew
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when (state.snapshot.strictnessMode) {
                                StrictnessMode.FRICTION_GUARD -> "Emergency Override (3-Math + 5s Hold)"
                                StrictnessMode.PARTNER_PIN -> "Unlock with Partner PIN"
                                StrictnessMode.IRONCLAD -> "Ironclad Sealed"
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                AnimatedVisibility(
                    visible = showEmergencyDrawer,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    EmergencyEndStudyInlineCard(
                        strictnessMode = state.snapshot.strictnessMode,
                        onVerifyPartnerPin = onVerifyPartnerPin,
                        onConfirmEnd = {
                            showEmergencyDrawer = false
                            onConfirmEmergencyEndStudy()
                        },
                        onCancel = { showEmergencyDrawer = false }
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactCallModeBanner(
    remainingMillis: Long,
    callConfirmedActive: Boolean,
    graceRemainingSec: Int,
    onRestoreFullOverlay: () -> Unit
) {
    Surface(
        onClick = onRestoreFullOverlay,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        border = BorderStroke(
            1.5.dp,
            if (callConfirmedActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
        ),
        shadowElevation = 8.dp,
        modifier = Modifier
            .padding(top = 42.dp, start = 16.dp, end = 16.dp)
            .testTag("overlay_restore_from_call_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = if (callConfirmedActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Column {
                Text(
                    text = if (callConfirmedActive) {
                        "ACTIVE CALL • ${formatOverlayClock(remainingMillis)} LEFT"
                    } else {
                        "CALL WINDOW (${graceRemainingSec}s) • ${formatOverlayClock(remainingMillis)}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (callConfirmedActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                )
                Text(
                    text = if (callConfirmedActive) {
                        "Auto-reseals on hangup • Tap to lock now"
                    } else {
                        "Place call within ${graceRemainingSec}s or Vault auto-reseals"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun OverlayQuickCallCard(
    callAllowPolicy: CallAllowPolicy,
    trustedContacts: List<TrustedContactEntity>,
    cooldownSec: Int,
    onDialNumber: (String) -> Unit,
    onClose: () -> Unit
) {
    var dialedNumber by remember { mutableStateOf("") }
    val activeWhitelisted = remember(trustedContacts) {
        trustedContacts.filter { it.bypassEnabled }
    }
    val whitelistOnly = callAllowPolicy == CallAllowPolicy.WHITELIST_ONLY

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("overlay_quick_call_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (whitelistOnly) "Whitelisted & SOS Calls" else "Guarded Phone Dialer",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = "15s window to start call • Auto-reseals if you exit dialer",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("overlay_close_call_drawer_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close call drawer",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (cooldownSec > 0) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.8f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Call Mode cooling down (${cooldownSec}s) after unused exit. Emergency 911/112 remains open.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            // Emergency SOS Row (Always enabled, never blocked by cooldown or policy)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf("SOS 911" to "911", "Intl 112" to "112").forEach { (label, num) ->
                    Surface(
                        onClick = { onDialNumber(num) },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("overlay_sos_${num}_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Emergency,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            if (activeWhitelisted.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "WHITELISTED CONTACTS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(activeWhitelisted, key = { it.id }) { contact ->
                            Surface(
                                onClick = { if (cooldownSec == 0) onDialNumber(contact.phoneNumber) },
                                enabled = cooldownSec == 0,
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.testTag("overlay_vip_call_${contact.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = contact.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = contact.relationship,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (whitelistOnly) {
                Text(
                    text = "No active whitelisted contacts configured. Only emergency 911/112 is allowed during Whitelist-Only mode.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!whitelistOnly) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp, horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = dialedNumber.ifEmpty { "Enter number to dial..." },
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (dialedNumber.isEmpty()) 15.sp else 20.sp,
                            color = if (dialedNumber.isEmpty()) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                OverlayNumericKeypad(
                    enabled = cooldownSec == 0,
                    leftKeyLabel = "+",
                    onDigit = { d -> if (dialedNumber.length < 18) dialedNumber += d },
                    onLeftKey = { if (dialedNumber.isEmpty()) dialedNumber = "+" },
                    onBackspace = { if (dialedNumber.isNotEmpty()) dialedNumber = dialedNumber.dropLast(1) }
                )

                Button(
                    onClick = {
                        if (dialedNumber.isNotBlank()) {
                            onDialNumber(dialedNumber)
                        }
                    },
                    enabled = cooldownSec == 0 && dialedNumber.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("overlay_place_dialed_call_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Call,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (cooldownSec > 0) "Cooldown (${cooldownSec}s)" else "Dial Number",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun EmergencyEndStudyInlineCard(
    strictnessMode: StrictnessMode,
    onVerifyPartnerPin: (String) -> Boolean,
    onConfirmEnd: () -> Unit,
    onCancel: () -> Unit
) {
    if (strictnessMode == StrictnessMode.IRONCLAD) return

    var stage by remember { mutableIntStateOf(0) } // 0, 1, 2 = math; 3 = 5s hold
    var equation by remember { mutableStateOf(generateMathEquation(0)) }
    var answerInput by remember { mutableStateOf("") }
    var cooldownSeconds by remember {
        mutableIntStateOf(StudyVaultRuntimeBus.getFrictionCooldownRemainingSeconds())
    }
    var feedback by remember { mutableStateOf<String?>(null) }

    var isHolding by remember { mutableStateOf(false) }
    var holdProgress by remember { mutableFloatStateOf(0f) }

    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(cooldownSeconds) {
        if (cooldownSeconds > 0) {
            delay(1000L)
            cooldownSeconds = StudyVaultRuntimeBus.getFrictionCooldownRemainingSeconds()
        }
    }

    LaunchedEffect(isHolding, stage) {
        if (strictnessMode == StrictnessMode.FRICTION_GUARD && stage == 3 && isHolding) {
            val steps = 50 // 5 full seconds
            for (i in 1..steps) {
                if (!isHolding) break
                delay(100L)
                holdProgress = i / steps.toFloat()
            }
            if (isHolding && holdProgress >= 1f) {
                onConfirmEnd()
            }
        } else {
            holdProgress = 0f
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.75f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("overlay_emergency_challenge_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when {
                        strictnessMode == StrictnessMode.PARTNER_PIN -> "Partner PIN Required"
                        stage < 3 -> "Friction Guard (${stage + 1}/3)"
                        else -> "Final 5-Second Hold"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.error
                )
                IconButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("overlay_cancel_emergency_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Cancel emergency exit",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (strictnessMode == StrictnessMode.PARTNER_PIN) {
                Text(
                    text = "Enter your study partner's secret PIN to unlock early.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("overlay_partner_pin_input")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (pinInput.isEmpty()) "••••" else "•".repeat(pinInput.length),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 26.sp,
                            letterSpacing = 6.sp,
                            color = if (pinInput.isEmpty()) {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                    }
                }

                pinError?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                OverlayNumericKeypad(
                    enabled = true,
                    leftKeyLabel = "CLR",
                    onDigit = { digit ->
                        if (pinInput.length < 6) {
                            pinInput += digit
                            pinError = null
                        }
                    },
                    onLeftKey = {
                        pinInput = ""
                        pinError = null
                    },
                    onBackspace = {
                        if (pinInput.isNotEmpty()) {
                            pinInput = pinInput.dropLast(1)
                            pinError = null
                        }
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onCancel,
                        modifier = Modifier.height(48.dp)
                    ) { Text("Stay Locked") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (onVerifyPartnerPin(pinInput)) {
                                onConfirmEnd()
                            } else {
                                pinError = "Incorrect PIN. Stay locked in."
                                pinInput = ""
                            }
                        },
                        enabled = pinInput.length >= 4,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("overlay_verify_pin_button")
                    ) {
                        Text("Unlock Now")
                    }
                }
            } else if (stage < 3) {
                // Friction Guard: 3 mental math problems in a row
                Text(
                    text = "Impulse check: solve 3 mental math problems in a row without mistakes, then hold for 5s.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp, horizontal = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = equation.prompt,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("overlay_math_equation_text")
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                1.dp,
                                if (cooldownSeconds > 0) {
                                    MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                                } else {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("overlay_math_answer_readout")
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = when {
                                        cooldownSeconds > 0 -> "Cooldown: ${cooldownSeconds}s"
                                        answerInput.isEmpty() -> "Tap keypad below"
                                        else -> answerInput
                                    },
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (answerInput.isEmpty() || cooldownSeconds > 0) 15.sp else 22.sp,
                                    color = when {
                                        cooldownSeconds > 0 -> MaterialTheme.colorScheme.error
                                        answerInput.isEmpty() -> MaterialTheme.colorScheme.onSurfaceVariant
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                        }
                    }
                }

                feedback?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                OverlayNumericKeypad(
                    enabled = cooldownSeconds == 0,
                    leftKeyLabel = "−",
                    onDigit = { digit ->
                        if (answerInput.length < 6) {
                            answerInput += digit
                            feedback = null
                        }
                    },
                    onLeftKey = {
                        answerInput = if (answerInput.startsWith("-")) {
                            answerInput.drop(1)
                        } else if (answerInput.length < 6) {
                            "-$answerInput"
                        } else {
                            answerInput
                        }
                        feedback = null
                    },
                    onBackspace = {
                        if (answerInput.isNotEmpty()) {
                            answerInput = answerInput.dropLast(1)
                            feedback = null
                        }
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onCancel,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Return to Study")
                    }
                    Button(
                        onClick = {
                            val parsed = answerInput.trim().toIntOrNull()
                            if (parsed == equation.answer) {
                                val nextStage = stage + 1
                                stage = nextStage
                                answerInput = ""
                                feedback = null
                                if (nextStage < 3) {
                                    equation = generateMathEquation(nextStage)
                                }
                            } else {
                                val penalty = StudyVaultRuntimeBus.recordFrictionWrongAnswer()
                                cooldownSeconds = penalty
                                stage = 0
                                answerInput = ""
                                equation = generateMathEquation(0)
                                feedback = "Wrong answer — streak reset to 1/3 (${penalty}s persistent cooldown)."
                            }
                        },
                        enabled = cooldownSeconds == 0 && answerInput.isNotBlank() && answerInput != "-",
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("overlay_math_check_button")
                    ) {
                        Text("Check (${stage + 1}/3)")
                    }
                }
            } else {
                // Friction Guard Stage 3: Final 5-second continuous hold
                Text(
                    text = "All 3 solved! Press and hold continuously for 5 full seconds to end your study session early.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                LinearProgressIndicator(
                    progress = { holdProgress },
                    color = MaterialTheme.colorScheme.error,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    isHolding = true
                                    tryAwaitRelease()
                                    isHolding = false
                                }
                            )
                        }
                        .testTag("overlay_hold_end_study_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (isHolding) {
                                "RELEASING LOCK... ${(holdProgress * 100).toInt()}%"
                            } else {
                                "PRESS & HOLD 5s TO END STUDY"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onError
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OverlayNumericKeypad(
    enabled: Boolean,
    leftKeyLabel: String,
    onDigit: (String) -> Unit,
    onLeftKey: () -> Unit,
    onBackspace: () -> Unit
) {
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9")
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { rowDigits ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowDigits.forEach { digit ->
                    Surface(
                        onClick = { if (enabled) onDigit(digit) },
                        enabled = enabled,
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("overlay_keypad_$digit")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = digit,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = { if (enabled) onLeftKey() },
                enabled = enabled,
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("overlay_keypad_left")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = leftKeyLabel,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Surface(
                onClick = { if (enabled) onDigit("0") },
                enabled = enabled,
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("overlay_keypad_0")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "0",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            Surface(
                onClick = { if (enabled) onBackspace() },
                enabled = enabled,
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("overlay_keypad_backspace")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Backspace,
                        contentDescription = "Backspace",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

private fun formatOverlayClock(millis: Long): String {
    val totalSec = ((millis + 999L) / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hrs > 0) {
        "%d:%02d:%02d".format(hrs, mins, secs)
    } else {
        "%02d:%02d".format(mins, secs)
    }
}
