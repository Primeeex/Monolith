package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.StudyReminderSchedule
import com.example.system.StudyReminderScheduler
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun StudyReminderCard(
    schedule: StudyReminderSchedule,
    hasStudiedToday: Boolean,
    nextReminderEpochMillis: Long?,
    hasPostNotificationsPermission: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onSaveSchedule: (StudyReminderSchedule) -> Unit,
    onRequestPostNotifications: () -> Unit,
    onSendTestReminder: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showEditorDialog by remember { mutableStateOf(false) }

    val activeAccent = if (schedule.enabled && hasStudiedToday) {
        MaterialTheme.colorScheme.secondary
    } else if (schedule.enabled) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = when {
                schedule.enabled && !hasPostNotificationsPermission ->
                    MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                schedule.enabled && hasStudiedToday ->
                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                schedule.enabled ->
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                else -> MaterialTheme.colorScheme.outline
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("study_reminder_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = when {
                            schedule.enabled && hasStudiedToday -> Icons.Default.CheckCircle
                            schedule.enabled -> Icons.Default.NotificationsActive
                            else -> Icons.Outlined.NotificationsNone
                        },
                        contentDescription = null,
                        tint = activeAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.study_reminders_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = activeAccent
                    )
                }

                Switch(
                    checked = schedule.enabled,
                    onCheckedChange = { enabled ->
                        if (enabled && !hasPostNotificationsPermission) {
                            onRequestPostNotifications()
                        }
                        onToggleEnabled(enabled)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag("study_reminder_toggle")
                )
            }

            if (schedule.enabled) {
                val windowText = "${StudyReminderScheduler.formatTime12h(schedule.startHour, schedule.startMinute)} – ${StudyReminderScheduler.formatTime12h(schedule.endHour, schedule.endMinute)}"
                val cadenceText = cadenceShortLabel(schedule.intervalMinutes)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "$windowText • $cadenceText",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("study_reminder_window_text")
                        )
                        val statusLine = if (hasStudiedToday) {
                            "Session started today — paused until ${StudyReminderScheduler.formatNextTriggerSummary(nextReminderEpochMillis)}."
                        } else {
                            "Next gentle nudge: ${StudyReminderScheduler.formatNextTriggerSummary(nextReminderEpochMillis)}"
                        }
                        Text(
                            text = statusLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (hasStudiedToday) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.testTag("study_reminder_status_text")
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Surface(
                        onClick = { showEditorDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.testTag("edit_study_reminders_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = "Edit reminder hours",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = stringResource(R.string.study_reminders_edit_hours),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                if (!hasPostNotificationsPermission) {
                    Surface(
                        onClick = onRequestPostNotifications,
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reminder_grant_notif_permission_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.NotificationsOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Notifications are blocked. Tap here to allow gentle study reminders.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.study_reminders_subtitle_off),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    TextButton(
                        onClick = { showEditorDialog = true },
                        modifier = Modifier.testTag("configure_study_reminders_button")
                    ) {
                        Text(
                            text = "Configure",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }

    if (showEditorDialog) {
        StudyReminderEditorDialog(
            initialSchedule = schedule,
            hasPostNotificationsPermission = hasPostNotificationsPermission,
            onRequestPostNotifications = onRequestPostNotifications,
            onSendTestReminder = onSendTestReminder,
            onSave = { updated ->
                if (updated.enabled && !hasPostNotificationsPermission) {
                    onRequestPostNotifications()
                }
                onSaveSchedule(updated)
                showEditorDialog = false
            },
            onDismiss = { showEditorDialog = false }
        )
    }
}

@Composable
private fun StudyReminderEditorDialog(
    initialSchedule: StudyReminderSchedule,
    hasPostNotificationsPermission: Boolean,
    onRequestPostNotifications: () -> Unit,
    onSendTestReminder: () -> Unit,
    onSave: (StudyReminderSchedule) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember {
        mutableStateOf(
            if (initialSchedule.enabled) initialSchedule else initialSchedule.copy(enabled = true)
        )
    }

    val windowPresets = listOf(
        Triple("Morning", 8 to 0, 12 to 0),
        Triple("Afternoon", 13 to 0, 18 to 0),
        Triple("Evening", 18 to 0, 22 to 0),
        Triple("All Day", 9 to 0, 21 to 0)
    )
    val intervalOptions = listOf(
        60 to "Every 1h",
        120 to "Every 2h",
        180 to "Every 3h",
        0 to "Once"
    )
    val dayLetters = listOf("S", "M", "T", "W", "T", "F", "S")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = stringResource(R.string.study_reminders_dialog_title),
                style = MaterialTheme.typography.headlineMedium
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Monolith sends calm reminders during these hours only if you haven't started a study session yet that day.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Quick Preferred Study Window Presets
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "PREFERRED STUDY WINDOW",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    windowPresets.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { (label, startPair, endPair) ->
                                val selected = draft.startHour == startPair.first &&
                                    draft.startMinute == startPair.second &&
                                    draft.endHour == endPair.first &&
                                    draft.endMinute == endPair.second
                                Surface(
                                    onClick = {
                                        draft = draft.copy(
                                            startHour = startPair.first,
                                            startMinute = startPair.second,
                                            endHour = endPair.first,
                                            endMinute = endPair.second
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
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
                                        .testTag("reminder_preset_${label.lowercase().replace(" ", "_")}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                        Text(
                                            text = "${StudyReminderScheduler.formatTime12h(startPair.first, startPair.second)}–${StudyReminderScheduler.formatTime12h(endPair.first, endPair.second)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Start & End Time Steppers (30-minute precision)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TimeStepperRow(
                            label = "Start",
                            hour = draft.startHour,
                            minute = draft.startMinute,
                            onStep = { deltaMins ->
                                val (h, m) = shiftTimeMinutes(draft.startHour, draft.startMinute, deltaMins)
                                draft = draft.copy(startHour = h, startMinute = m)
                            },
                            tagPrefix = "reminder_start"
                        )
                        TimeStepperRow(
                            label = "End",
                            hour = draft.endHour,
                            minute = draft.endMinute,
                            onStep = { deltaMins ->
                                val (h, m) = shiftTimeMinutes(draft.endHour, draft.endMinute, deltaMins)
                                draft = draft.copy(endHour = h, endMinute = m)
                            },
                            tagPrefix = "reminder_end"
                        )
                    }
                }

                // Reminder Cadence Chips
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "NUDGE FREQUENCY",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        intervalOptions.forEach { (mins, label) ->
                            val selected = draft.intervalMinutes == mins
                            Surface(
                                onClick = { draft = draft.copy(intervalMinutes = mins) },
                                shape = RoundedCornerShape(10.dp),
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
                                    .testTag("reminder_interval_$mins")
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Active Days Selector
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "ACTIVE DAYS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        dayLetters.forEachIndexed { bitIndex, letter ->
                            val selected = (draft.activeDaysMask and (1 shl bitIndex)) != 0
                            Surface(
                                onClick = { draft = draft.toggleDay(bitIndex) },
                                shape = CircleShape,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .size(38.dp)
                                    .testTag("reminder_day_$bitIndex")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = letter,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Preview Notification Button
                OutlinedButton(
                    onClick = {
                        if (!hasPostNotificationsPermission) {
                            onRequestPostNotifications()
                        } else {
                            onSendTestReminder()
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("send_test_reminder_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (hasPostNotificationsPermission) {
                            "Send Test Gentle Reminder"
                        } else {
                            "Allow Notifications & Test"
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(draft) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("save_study_reminder_button")
            ) {
                Text("Save Schedule")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun TimeStepperRow(
    label: String,
    hour: Int,
    minute: Int,
    onStep: (Int) -> Unit,
    tagPrefix: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconButton(
                onClick = { onStep(-30) },
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .testTag("${tagPrefix}_minus")
            ) {
                Icon(
                    imageVector = Icons.Default.Remove,
                    contentDescription = "Earlier by 30 minutes",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp)
                )
            }

            Text(
                text = StudyReminderScheduler.formatTime12h(hour, minute),
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("${tagPrefix}_value")
            )

            IconButton(
                onClick = { onStep(30) },
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .testTag("${tagPrefix}_plus")
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Later by 30 minutes",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

private fun shiftTimeMinutes(hour: Int, minute: Int, deltaMinutes: Int): Pair<Int, Int> {
    val total = (hour * 60 + minute + deltaMinutes + 1440) % 1440
    return (total / 60) to (total % 60)
}

private fun cadenceShortLabel(intervalMinutes: Int): String = when {
    intervalMinutes <= 0 -> "Once at start"
    intervalMinutes % 60 == 0 -> "Every ${intervalMinutes / 60}h"
    else -> "Every ${intervalMinutes}m"
}
