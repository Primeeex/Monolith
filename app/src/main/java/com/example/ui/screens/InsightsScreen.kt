package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.StudySessionEntity
import com.example.ui.MonolithUiState
import com.example.ui.components.MasteryRelicsGrid
import com.example.ui.components.MomentumRankCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private data class DayFocusBar(
    val dayLabel: String,
    val minutes: Int
)

@Composable
fun InsightsScreen(
    uiState: MonolithUiState,
    modifier: Modifier = Modifier
) {
    val sessions = uiState.sessionHistory
    val totalMinutes = remember(sessions) { sessions.sumOf { it.actualMinutes } }
    val totalBlocked = remember(sessions) { sessions.sumOf { it.blockedNotificationsCount } }
    val integrityPercent = remember(sessions) {
        if (sessions.isEmpty()) 100
        else {
            val cleanSessions = sessions.count { it.completed && it.leaveAttempts == 0 }
            ((cleanSessions * 100) / sessions.size).coerceIn(0, 100)
        }
    }
    val weeklyBars = remember(sessions) { buildLastSevenDaysBars(sessions) }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Focus Insights",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Track your Scholar Rank, study streaks, Mastery Relics, and local focus telemetry.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Scholar Rank & Streak Momentum Banner
            MomentumRankCard(profile = uiState.dopamineProfile)

            // KPI Summary Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    label = "DEEP FOCUS",
                    value = formatHoursCompact(totalMinutes),
                    icon = Icons.Default.Schedule,
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "BLOCKED",
                    value = "$totalBlocked",
                    icon = Icons.Default.NotificationsOff,
                    accent = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "INTEGRITY",
                    value = "$integrityPercent%",
                    icon = Icons.Default.Shield,
                    accent = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f)
                )
            }

            // 7-Day Focus Rhythm Bar Chart (Custom Compose Canvas)
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "7-DAY STUDY RHYTHM",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${weeklyBars.sumOf { it.minutes }} min this week",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    val barColor = MaterialTheme.colorScheme.primary
                    val targetMetColor = MaterialTheme.colorScheme.secondary
                    val trackColor = MaterialTheme.colorScheme.surfaceVariant
                    val targetMins = uiState.dailyTargetMinutes.coerceAtLeast(15)
                    val maxMins = maxOf(
                        weeklyBars.maxOfOrNull { it.minutes } ?: 60,
                        targetMins,
                        30
                    )
                    val daysHitTarget = weeklyBars.count { it.minutes >= targetMins }

                    Text(
                        text = "Daily target: ${formatHoursCompact(targetMins)} • Hit $daysHitTarget/7 days",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(132.dp)
                    ) {
                        val slotWidth = size.width / weeklyBars.size
                        val barWidth = (slotWidth * 0.48f).coerceAtMost(28.dp.toPx())
                        val radius = CornerRadius(8.dp.toPx(), 8.dp.toPx())

                        weeklyBars.forEachIndexed { idx, bar ->
                            val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                            drawRoundRect(
                                color = trackColor,
                                topLeft = Offset(left, 0f),
                                size = Size(barWidth, size.height),
                                cornerRadius = radius
                            )
                            val heightFraction = (bar.minutes.toFloat() / maxMins.toFloat()).coerceIn(0f, 1f)
                            if (heightFraction > 0f) {
                                val filledHeight = (size.height * heightFraction).coerceAtLeast(8.dp.toPx())
                                drawRoundRect(
                                    color = if (bar.minutes >= targetMins) targetMetColor else barColor,
                                    topLeft = Offset(left, size.height - filledHeight),
                                    size = Size(barWidth, filledHeight),
                                    cornerRadius = radius
                                )
                            }
                        }

                        // Subtle dashed Daily Target reference line
                        val targetY = size.height * (1f - (targetMins.toFloat() / maxMins.toFloat()).coerceIn(0f, 1f))
                        drawLine(
                            color = targetMetColor.copy(alpha = 0.7f),
                            start = Offset(0f, targetY),
                            end = Offset(size.width, targetY),
                            strokeWidth = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        weeklyBars.forEach { bar ->
                            Text(
                                text = bar.dayLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Mastery Relics Trophy Grid
            if (uiState.dopamineProfile.badges.isNotEmpty()) {
                MasteryRelicsGrid(badges = uiState.dopamineProfile.badges)
            }

            // Recent Sessions List
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "RECENT VAULT SESSIONS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (sessions.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = "No completed sessions yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Seal your phone on the Vault tab to start building distraction-free study streaks.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    sessions.take(15).forEach { session ->
                        SessionHistoryCard(session = session)
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = value,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SessionHistoryCard(session: StudySessionEntity) {
    val dateLabel = remember(session.completedAtMillis) {
        SimpleDateFormat("MMM d • h:mm a", Locale.getDefault()).format(Date(session.completedAtMillis))
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (session.completed) Icons.Default.CheckCircle else Icons.Default.Shield,
                        contentDescription = null,
                        tint = if (session.completed) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = session.intention,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "$dateLabel • ${session.blockedNotificationsCount} blocked" +
                        if (session.tasksTotal > 0) " • ${session.tasksCompleted}/${session.tasksTotal} tasks" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.size(10.dp))

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = "${session.actualMinutes}m",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

private fun formatHoursCompact(totalMinutes: Int): String {
    if (totalMinutes < 60) return "${totalMinutes}m"
    val hrs = totalMinutes / 60
    val rem = totalMinutes % 60
    return if (rem == 0) "${hrs}h" else "${hrs}h ${rem}m"
}

private fun buildLastSevenDaysBars(sessions: List<StudySessionEntity>): List<DayFocusBar> {
    val dayFmt = SimpleDateFormat("EEE", Locale.getDefault())
    val result = mutableListOf<DayFocusBar>()
    val cal = Calendar.getInstance()

    for (daysAgo in 6 downTo 0) {
        cal.timeInMillis = System.currentTimeMillis()
        cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val startOfDay = cal.timeInMillis
        val endOfDay = startOfDay + 86_400_000L

        val dayTotal = sessions
            .filter { it.completedAtMillis in startOfDay until endOfDay }
            .sumOf { it.actualMinutes }

        result.add(
            DayFocusBar(
                dayLabel = dayFmt.format(Date(startOfDay)).uppercase().take(3),
                minutes = dayTotal
            )
        )
    }
    return result
}
