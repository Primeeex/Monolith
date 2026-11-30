package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.Forest
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.DefaultStudyPresets
import com.example.data.SoundscapeType
import com.example.data.StrictnessMode
import com.example.data.StudyPreset
import com.example.data.StudyReminderSchedule
import com.example.ui.MonolithUiState
import com.example.ui.components.DailyTargetCard
import com.example.ui.components.MomentumRankCard
import com.example.ui.components.StudyReminderCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.environmentThemeBadge
import kotlin.math.roundToInt

@Composable
fun SetupScreen(
    uiState: MonolithUiState,
    onSelectPreset: (StudyPreset) -> Unit,
    onUpdateDuration: (Int) -> Unit,
    onUpdateDailyTarget: (Int) -> Unit,
    onOpenInsights: () -> Unit,
    onToggleStudyReminders: (Boolean) -> Unit,
    onUpdateReminderSchedule: (StudyReminderSchedule) -> Unit,
    onRequestPostNotifications: () -> Unit,
    onSendTestReminder: () -> Unit,
    onUpdateIntention: (String) -> Unit,
    onAddTask: (String) -> Unit,
    onRemoveTask: (String) -> Unit,
    onSelectStrictness: (StrictnessMode) -> Unit,
    onToggleNoEmergencyEnd: (Boolean) -> Unit,
    onToggleAllowMusic: (Boolean) -> Unit,
    onToggleAllowCalls: (Boolean) -> Unit,
    onOpenWhitelistManager: () -> Unit,
    onToggleAmbientNoise: (Boolean) -> Unit,
    onSelectSoundscape: (SoundscapeType) -> Unit,
    onUpdateSoundscapeGain: (Float) -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onToggleOverlayLock: (Boolean) -> Unit,
    onOpenDndSettings: () -> Unit,
    onOpenNotificationListenerSettings: () -> Unit,
    onTogglePinScreen: (Boolean) -> Unit,
    onCancelBreak: () -> Unit,
    onConfirmStartLock: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var taskDraft by remember { mutableStateOf("") }
    var showSealConfirmDialog by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 14.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.app_name).uppercase(),
                        style = MaterialTheme.typography.headlineLarge,
                        letterSpacing = 2.sp,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.vault_subtitle),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                val armedCount = listOf(
                    uiState.permissionsStatus.hasOverlayPermission && uiState.overlayLockEnabled,
                    uiState.permissionsStatus.hasDndAccess,
                    uiState.permissionsStatus.hasNotificationListenerAccess,
                    uiState.pinScreenEnabled
                ).count { it }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (armedCount >= 3) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    border = BorderStroke(
                        1.dp,
                        if (armedCount >= 3) {
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = if (armedCount >= 3) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "$armedCount/4 ARMED",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (armedCount >= 3) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                    }
                }
            }

            // Optional Break Timer Banner
            if (uiState.breakRemainingMillis > 0L) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Coffee,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Column {
                                Text(
                                    text = "Study Break Active",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                val sec = (uiState.breakRemainingMillis / 1000L).coerceAtLeast(0L)
                                Text(
                                    text = "%02d:%02d until next focus block".format(sec / 60, sec % 60),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        TextButton(onClick = onCancelBreak) {
                            Text("End", color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
            }

            // Optional Transient Status Banner
            uiState.statusBannerMessage?.let { bannerMsg ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("setup_status_banner")
                ) {
                    Text(
                        text = bannerMsg,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            // Focus Momentum, Scholar Rank & Streak Card (Dopamine Habit Loop)
            MomentumRankCard(
                profile = uiState.dopamineProfile,
                onClick = onOpenInsights
            )

            // Daily Study Target Progress Card (Updates live as sessions complete)
            DailyTargetCard(
                todayFocusedMinutes = uiState.todayFocusedMinutes,
                dailyTargetMinutes = uiState.dailyTargetMinutes,
                onUpdateDailyTarget = onUpdateDailyTarget
            )

            // Gentle Study Reminders Card (Nudges during preferred hours if not started yet)
            StudyReminderCard(
                schedule = uiState.reminderSchedule,
                hasStudiedToday = uiState.hasStudiedToday,
                nextReminderEpochMillis = uiState.nextReminderEpochMillis,
                hasPostNotificationsPermission = uiState.permissionsStatus.hasPostNotificationsPermission,
                onToggleEnabled = onToggleStudyReminders,
                onSaveSchedule = onUpdateReminderSchedule,
                onRequestPostNotifications = onRequestPostNotifications,
                onSendTestReminder = onSendTestReminder
            )

            // Hero Precision Duration Dial Card
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                                    MaterialTheme.colorScheme.surface
                                ),
                                radius = 520f
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "LOCK DURATION",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                onClick = { onUpdateDuration(uiState.selectedMinutes - 5) },
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .testTag("duration_minus_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Remove,
                                    contentDescription = "Decrease 5 minutes",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = formatMinutesHeadline(uiState.selectedMinutes),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 44.sp,
                                    letterSpacing = (-1.2).sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.testTag("selected_duration_text")
                                )
                                val exceptionsSummary = when {
                                    uiState.allowMusicDuringLock && uiState.allowCallsDuringLock ->
                                        "Music & calls stay unlocked"
                                    uiState.allowMusicDuringLock ->
                                        "Only music stays unlocked"
                                    uiState.allowCallsDuringLock ->
                                        "Only phone calls stay unlocked"
                                    else ->
                                        "Total silence • zero phone access"
                                }
                                Text(
                                    text = exceptionsSummary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            IconButton(
                                onClick = { onUpdateDuration(uiState.selectedMinutes + 5) },
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .testTag("duration_plus_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Increase 5 minutes",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Slider(
                            value = uiState.selectedMinutes.toFloat(),
                            onValueChange = { value ->
                                val stepped = ((value / 5f).roundToInt() * 5).coerceIn(5, 240)
                                onUpdateDuration(stepped)
                            },
                            valueRange = 5f..240f,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("duration_slider")
                        )

                        // Study Cadence Presets
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(DefaultStudyPresets, key = { it.id }) { preset ->
                                val isSelected = uiState.selectedPresetId == preset.id
                                Surface(
                                    onClick = { onSelectPreset(preset) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outline
                                        }
                                    ),
                                    modifier = Modifier.testTag("preset_${preset.id}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "${preset.name} • ${preset.durationMinutes}m",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                        Text(
                                            text = preset.tagline,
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

            // Shield Readiness Quick-Arm Strip (2x2 Grid)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "PROTECTION LAYERS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReadinessChip(
                        title = "Overlay Lock",
                        armed = uiState.permissionsStatus.hasOverlayPermission && uiState.overlayLockEnabled,
                        icon = Icons.Default.Layers,
                        onClick = {
                            if (uiState.permissionsStatus.hasOverlayPermission && !uiState.overlayLockEnabled) {
                                onToggleOverlayLock(true)
                            } else {
                                onOpenOverlaySettings()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("arm_overlay_chip")
                    )
                    ReadinessChip(
                        title = "DND Mute",
                        armed = uiState.permissionsStatus.hasDndAccess,
                        icon = Icons.Default.NotificationsOff,
                        onClick = onOpenDndSettings,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("arm_dnd_chip")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReadinessChip(
                        title = "Notif + Song",
                        armed = uiState.permissionsStatus.hasNotificationListenerAccess,
                        icon = Icons.Default.MusicNote,
                        onClick = onOpenNotificationListenerSettings,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("arm_listener_chip")
                    )
                    ReadinessChip(
                        title = "Pin Lock",
                        armed = uiState.pinScreenEnabled,
                        icon = Icons.Default.PushPin,
                        onClick = { onTogglePinScreen(!uiState.pinScreenEnabled) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("toggle_pin_chip")
                    )
                }
            }

            // Background Ambient Noise Player Card (White Noise / Rain / Forest)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    if (uiState.ambientNoiseEnabled) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.outline
                    }
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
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
                            Icon(
                                imageVector = Icons.Default.GraphicEq,
                                contentDescription = null,
                                tint = if (uiState.ambientNoiseEnabled) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Background Ambient Noise",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (uiState.ambientNoiseEnabled) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer
                                        ) {
                                            Text(
                                                text = environmentThemeBadge(
                                                    environment = uiState.activeSoundscape,
                                                    customThemeEnabled = uiState.customTheme.enabled
                                                ),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                                    .testTag("active_environment_theme_badge")
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = if (uiState.ambientNoiseEnabled) {
                                        if (uiState.customTheme.enabled) {
                                            "${uiState.activeSoundscape.title} sound active with your Custom Theme"
                                        } else {
                                            "${uiState.activeSoundscape.title} sound & matching focus theme active"
                                        }
                                    } else {
                                        "White noise, rain, or forest with matching theme & backdrop"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = uiState.ambientNoiseEnabled,
                            onCheckedChange = onToggleAmbientNoise,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                checkedTrackColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("setup_ambient_noise_switch")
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
                            val selected = uiState.ambientNoiseEnabled && uiState.activeSoundscape == type
                            Surface(
                                onClick = { onSelectSoundscape(type) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("setup_noise_${type.name.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = type.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (selected) {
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

                    if (uiState.ambientNoiseEnabled) {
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
                                value = uiState.soundscapeGain,
                                onValueChange = onUpdateSoundscapeGain,
                                valueRange = 0.08f..1f,
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.primary,
                                    activeTrackColor = MaterialTheme.colorScheme.primary,
                                    inactiveTrackColor = MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("setup_ambient_volume_slider")
                            )
                        }
                    }
                }
            }

            // Zero-Escape Lock & Allowed Exceptions Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (uiState.noEmergencyEnd) {
                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
                } else {
                    MaterialTheme.colorScheme.surface
                },
                border = BorderStroke(
                    1.dp,
                    if (uiState.noEmergencyEnd) {
                        MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.outline
                    }
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "LOCK RULES & ALLOWED EXCEPTIONS",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (uiState.noEmergencyEnd) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Remove Emergency End",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.errorContainer
                                ) {
                                    Text(
                                        text = "ZERO ESCAPE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Removes every emergency exit button. You cannot use your phone until the timer reaches 00:00.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Switch(
                            checked = uiState.noEmergencyEnd,
                            onCheckedChange = onToggleNoEmergencyEnd,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.onError,
                                checkedTrackColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier.testTag("switch_no_emergency_end")
                        )
                    }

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
                            Icon(
                                imageVector = Icons.Default.MusicNote,
                                contentDescription = null,
                                tint = if (uiState.allowMusicDuringLock) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "Allow Music Controls",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Keep play, pause & skip controls accessible while locked.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Switch(
                            checked = uiState.allowMusicDuringLock,
                            onCheckedChange = onToggleAllowMusic,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                checkedTrackColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("switch_allow_music")
                        )
                    }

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
                            Icon(
                                imageVector = Icons.Default.Call,
                                contentDescription = null,
                                tint = if (uiState.allowCallsDuringLock) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "Allow Phone Calls",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Permit incoming calls and quick dialing while locked.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Switch(
                            checked = uiState.allowCallsDuringLock,
                            onCheckedChange = onToggleAllowCalls,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.onSecondary,
                                checkedTrackColor = MaterialTheme.colorScheme.secondary
                            ),
                            modifier = Modifier.testTag("switch_allow_calls")
                        )
                    }

                    if (uiState.allowCallsDuringLock) {
                        val activeWhitelistCount = uiState.trustedContacts.count { it.bypassEnabled }
                        Surface(
                            onClick = onOpenWhitelistManager,
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setup_manage_whitelist_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Call Whitelist • $activeWhitelistCount active bypass number(s)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = "Manage →",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                }
            }

            // Strictness Tier Selector (Relevant when Emergency End is enabled)
            if (!uiState.noEmergencyEnd) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "ANTI-BYPASS STRICTNESS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                StrictnessMode.entries.forEach { mode ->
                    val selected = uiState.strictnessMode == mode
                    val accent = when (mode) {
                        StrictnessMode.IRONCLAD -> MaterialTheme.colorScheme.error
                        StrictnessMode.FRICTION_GUARD -> MaterialTheme.colorScheme.primary
                        StrictnessMode.PARTNER_PIN -> MaterialTheme.colorScheme.tertiary
                    }
                    Surface(
                        onClick = { onSelectStrictness(mode) },
                        shape = RoundedCornerShape(18.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.surfaceVariant
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) accent else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("strictness_${mode.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(accent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = when (mode) {
                                        StrictnessMode.IRONCLAD -> Icons.Default.Lock
                                        StrictnessMode.FRICTION_GUARD -> Icons.Default.Security
                                        StrictnessMode.PARTNER_PIN -> Icons.Default.Key
                                    },
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = mode.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = accent.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = mode.badge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accent,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = mode.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                }
            }

            // Study Intention & Micro-Checklist Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "SESSION INTENTION & CHECKLIST",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = uiState.draftIntention,
                        onValueChange = onUpdateIntention,
                        placeholder = {
                            Text(
                                "e.g., Organic Chemistry Ch. 6 practice set",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("intention_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = taskDraft,
                            onValueChange = { taskDraft = it.take(60) },
                            placeholder = {
                                Text(
                                    "Add a study milestone (optional)",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    if (taskDraft.isNotBlank()) {
                                        onAddTask(taskDraft)
                                        taskDraft = ""
                                    }
                                }
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("milestone_input")
                        )
                        IconButton(
                            onClick = {
                                if (taskDraft.isNotBlank()) {
                                    onAddTask(taskDraft)
                                    taskDraft = ""
                                }
                            },
                            enabled = taskDraft.isNotBlank() && uiState.draftTasks.size < 4,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .testTag("add_milestone_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Add milestone",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    uiState.draftTasks.forEach { task ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "• ${task.title}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onRemoveTask(task.id) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Remove task",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Primary Seal Phone CTA
            Button(
                onClick = { showSealConfirmDialog = true },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = RoundedCornerShape(18.dp),
                contentPadding = PaddingValues(vertical = 18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("seal_phone_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.seal_phone_cta, uiState.selectedMinutes).uppercase(),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }

    if (showSealConfirmDialog) {
        SealConfirmationDialog(
            minutes = uiState.selectedMinutes,
            strictnessMode = uiState.strictnessMode,
            noEmergencyEnd = uiState.noEmergencyEnd,
            allowMusic = uiState.allowMusicDuringLock,
            allowCalls = uiState.allowCallsDuringLock,
            ambientNoiseLabel = if (uiState.ambientNoiseEnabled) uiState.activeSoundscape.title else null,
            overlayArmed = uiState.permissionsStatus.hasOverlayPermission && uiState.overlayLockEnabled,
            pinScreenEnabled = uiState.pinScreenEnabled,
            onGrantOverlay = {
                showSealConfirmDialog = false
                onOpenOverlaySettings()
            },
            onConfirm = { partnerPin ->
                showSealConfirmDialog = false
                onConfirmStartLock(partnerPin)
            },
            onDismiss = { showSealConfirmDialog = false }
        )
    }
}

@Composable
private fun ReadinessChip(
    title: String,
    armed: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (armed) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (armed) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(1.dp, accent.copy(alpha = if (armed) 0.55f else 0.4f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (armed) "ARMED" else "TAP TO ARM",
                style = MaterialTheme.typography.labelSmall,
                color = accent
            )
        }
    }
}

@Composable
private fun SealConfirmationDialog(
    minutes: Int,
    strictnessMode: StrictnessMode,
    noEmergencyEnd: Boolean,
    allowMusic: Boolean,
    allowCalls: Boolean,
    ambientNoiseLabel: String?,
    overlayArmed: Boolean,
    pinScreenEnabled: Boolean,
    onGrantOverlay: () -> Unit,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var partnerPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val allowedLine = buildList {
        if (allowMusic) add("Music controls")
        if (allowCalls) add("Phone calls")
        if (ambientNoiseLabel != null) add("$ambientNoiseLabel ambient audio")
    }.ifEmpty { listOf("No exceptions (pure silence)") }.joinToString(" • ")

    val isUnbypassable = noEmergencyEnd || strictnessMode == StrictnessMode.IRONCLAD

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = when {
                    noEmergencyEnd -> "Zero-Escape Lock ($minutes min)?"
                    strictnessMode == StrictnessMode.IRONCLAD -> "Ironclad Seal ($minutes min)?"
                    else -> "Seal Phone for $minutes min?"
                },
                style = MaterialTheme.typography.headlineMedium
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val explanation = if (noEmergencyEnd) {
                    "EMERGENCY END IS REMOVED. Your phone will stay locked with no early-exit button until the full $minutes minutes expire."
                } else {
                    when (strictnessMode) {
                        StrictnessMode.IRONCLAD ->
                            "IRONCLAD LOCK — No early exit until 00:00. Notifications will be muted and dismissed until the full $minutes minutes finish."
                        StrictnessMode.FRICTION_GUARD ->
                            "Notifications will be muted and dismissed. Early exit requires 3 mental math problems in a row without mistakes plus a 5-second hold."
                        StrictnessMode.PARTNER_PIN ->
                            "Have a friend or study partner enter a 4-digit PIN below. The vault will not open early without this PIN."
                    }
                }
                Text(
                    text = explanation,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isUnbypassable) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "ALLOWED DURING LOCK",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = allowedLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (overlayArmed) {
                    Text(
                        text = "System Alert Window Overlay is ARMED — lock screen will stay on top of other apps.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                } else {
                    Surface(
                        onClick = onGrantOverlay,
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dialog_grant_overlay_button")
                    ) {
                        Text(
                            text = "Tip: Tap here to grant 'Display over other apps' so the lock screen stays on top of all apps.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (pinScreenEnabled) {
                    Text(
                        text = "Screen Pinning is also enabled for extra hardware-button protection.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (!noEmergencyEnd && strictnessMode == StrictnessMode.PARTNER_PIN) {
                    OutlinedTextField(
                        value = partnerPin,
                        onValueChange = {
                            partnerPin = it.filter { c -> c.isDigit() }.take(6)
                            errorMsg = null
                        },
                        label = { Text("Enter 4+ digit PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("setup_partner_pin_input")
                    )
                    OutlinedTextField(
                        value = confirmPin,
                        onValueChange = {
                            confirmPin = it.filter { c -> c.isDigit() }.take(6)
                            errorMsg = null
                        },
                        label = { Text("Confirm PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("setup_partner_pin_confirm_input")
                    )
                    errorMsg?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (!noEmergencyEnd && strictnessMode == StrictnessMode.PARTNER_PIN) {
                        when {
                            partnerPin.length < 4 -> errorMsg = "PIN must be at least 4 digits."
                            partnerPin != confirmPin -> errorMsg = "PINs do not match."
                            else -> onConfirm(partnerPin)
                        }
                    } else {
                        onConfirm("")
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isUnbypassable) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    contentColor = if (isUnbypassable) {
                        MaterialTheme.colorScheme.onError
                    } else {
                        MaterialTheme.colorScheme.onPrimary
                    }
                ),
                modifier = Modifier.testTag("confirm_seal_lock_button")
            ) {
                Text(if (isUnbypassable) "Seal (No Exit)" else "Lock Now")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

private fun formatMinutesHeadline(minutes: Int): String {
    val hrs = minutes / 60
    val rem = minutes % 60
    return when {
        hrs > 0 && rem == 0 -> "${hrs}h 00m"
        hrs > 0 -> "${hrs}h ${rem}m"
        else -> "$minutes min"
    }
}
