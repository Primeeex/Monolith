package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DailyFocusSummary
import com.example.data.WeeklyStudySummary
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.util.Locale
import kotlin.math.ceil

@Composable
fun WeeklyStudySummaryChart(
    summary: WeeklyStudySummary,
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onResetCurrentWeek: () -> Unit,
    modifier: Modifier = Modifier
) {
    val defaultSelectedIndex = remember(summary.weekOffset, summary.days) {
        summary.days.indexOfFirst { it.isToday }.takeIf { it >= 0 }
            ?: summary.peakDay?.dayIndex
            ?: 0
    }
    var selectedDayIndex by remember(summary.weekOffset) {
        mutableIntStateOf(defaultSelectedIndex)
    }
    val selectedDay = summary.days.getOrNull(selectedDayIndex)

    // Compute a clean upper bound in focus hours for the Y-axis
    val maxHoursInWeek = remember(summary.days) {
        summary.days.maxOfOrNull { it.focusHours } ?: 0f
    }
    val yAxisMaxHours = remember(maxHoursInWeek, summary.dailyTargetHours) {
        val rawMax = maxOf(maxHoursInWeek, summary.dailyTargetHours, 1.0f)
        when {
            rawMax <= 1.5f -> 2.0f
            rawMax <= 3.0f -> ceil(rawMax * 2f) / 2f
            else -> ceil(rawMax)
        }
    }
    val midAxisHours = yAxisMaxHours / 2f

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .fillMaxWidth()
            .testTag("weekly_study_summary_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                // Header + Week Navigation Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.BarChart,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "WEEKLY STUDY SUMMARY",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = summary.rangeLabel.ifBlank { summary.weekHeading },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(
                            onClick = onPreviousWeek,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("weekly_chart_prev_week")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Previous week",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Surface(
                            onClick = onResetCurrentWeek,
                            enabled = summary.weekOffset != 0,
                            shape = RoundedCornerShape(50),
                            color = if (summary.weekOffset == 0) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            border = BorderStroke(
                                1.dp,
                                if (summary.weekOffset == 0) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.outline
                                }
                            ),
                            modifier = Modifier.testTag("weekly_chart_week_pill")
                        ) {
                            Text(
                                text = if (summary.weekOffset == 0) "This Week" else summary.weekHeading,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (summary.weekOffset == 0) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }

                        IconButton(
                            onClick = onNextWeek,
                            enabled = summary.canStepForward,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("weekly_chart_next_week")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Next week",
                                tint = if (summary.canStepForward) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                }
                            )
                        }
                    }
                }

                // Hero Total Focus Hours Readout
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = formatHoursDecimal(summary.totalHours),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 34.sp,
                                letterSpacing = (-1.0).sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("weekly_total_hours_text")
                            )
                            Text(
                                text = "focus hrs",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(bottom = 5.dp)
                            )
                        }
                        Text(
                            text = if (summary.totalSessions > 0) {
                                "${summary.totalSessions} session(s) • ${summary.totalMinutes} total minutes saved locally"
                            } else {
                                "0 sessions recorded for this week"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "Goal ${formatHoursShort(summary.dailyTargetHours)}/day",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                }

                // Mini Weekly KPI Strip (Daily Avg • Peak Day • Goal Days)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WeeklyMiniMetric(
                        label = "DAILY AVG",
                        value = formatHoursShort(summary.averageDailyHours),
                        modifier = Modifier.weight(1f)
                    )
                    WeeklyMiniMetric(
                        label = "PEAK DAY",
                        value = summary.peakDay?.let { "${it.shortLabel} ${formatHoursShort(it.focusHours)}" } ?: "—",
                        modifier = Modifier.weight(1f)
                    )
                    WeeklyMiniMetric(
                        label = "GOAL HIT",
                        value = "${summary.daysMetTarget}/7 days",
                        modifier = Modifier.weight(1f)
                    )
                }

                // Bar Graph Area with Y-axis Focus Hours Scale + Interactive 7-Day Columns
                val chartHeight = 152.dp
                val gridLineColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                val targetLineColor = MaterialTheme.colorScheme.secondary

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("weekly_focus_bar_graph"),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Above-bar focus hour value labels (aligned with the 7 columns)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Spacer(modifier = Modifier.width(42.dp))
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            summary.days.forEach { day ->
                                val isSelected = selectedDay?.dayIndex == day.dayIndex
                                val metGoal = day.focusMinutes >= summary.dailyTargetMinutes
                                val valueAccent = if (metGoal) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                                Text(
                                    text = if (day.focusMinutes > 0) formatHoursShort(day.focusHours) else "",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 10.sp,
                                    color = if (isSelected) valueAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        // Left Y-axis Hours Labels (pixel-aligned with chartHeight plot area)
                        Column(
                            modifier = Modifier
                                .width(34.dp)
                                .height(chartHeight),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = formatAxisHour(yAxisMaxHours),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = formatAxisHour(midAxisHours),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "0h",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        // Plot Area: Horizontal Grid Lines + Target Line + Interactive Bar Columns
                        Column(modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(chartHeight)
                            ) {
                                // Background Grid & Daily Target Reference Line
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                                    // Top, middle, bottom horizontal gridlines
                                    listOf(0f, size.height * 0.5f, size.height).forEach { y ->
                                        drawLine(
                                            color = gridLineColor,
                                            start = Offset(0f, y),
                                            end = Offset(size.width, y),
                                            strokeWidth = 1.dp.toPx(),
                                            pathEffect = if (y == size.height) null else dashEffect
                                        )
                                    }

                                    // Daily Target Hours Dashed Line
                                    val targetFrac = (summary.dailyTargetHours / yAxisMaxHours).coerceIn(0f, 1f)
                                    val targetY = size.height * (1f - targetFrac)
                                    drawLine(
                                        color = targetLineColor.copy(alpha = 0.8f),
                                        start = Offset(0f, targetY),
                                        end = Offset(size.width, targetY),
                                        strokeWidth = 1.5.dp.toPx(),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 6f), 0f)
                                    )
                                }

                                // 7 Interactive Vertical Bar Columns
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    summary.days.forEach { day ->
                                        val isSelected = selectedDay?.dayIndex == day.dayIndex
                                        val metGoal = day.focusMinutes >= summary.dailyTargetMinutes
                                        val targetBarFraction = (day.focusHours / yAxisMaxHours).coerceIn(0f, 1f)
                                        val animatedFraction by animateFloatAsState(
                                            targetValue = targetBarFraction,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessLow
                                            ),
                                            label = "weekly_bar_${day.dayIndex}"
                                        )

                                        val barTopColor = if (metGoal) {
                                            MaterialTheme.colorScheme.secondary
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        }
                                        val barBottomColor = barTopColor.copy(alpha = if (isSelected) 0.92f else 0.55f)

                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = ripple(bounded = true),
                                                    onClick = { selectedDayIndex = day.dayIndex }
                                                )
                                                .testTag("weekly_bar_day_${day.dayIndex}"),
                                            contentAlignment = Alignment.BottomCenter
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(0.68f)
                                                    .fillMaxHeight(
                                                        if (day.focusMinutes > 0) {
                                                            animatedFraction.coerceAtLeast(0.05f)
                                                        } else {
                                                            0.025f
                                                        }
                                                    )
                                                    .clip(
                                                        RoundedCornerShape(
                                                            topStart = 8.dp,
                                                            topEnd = 8.dp,
                                                            bottomStart = 3.dp,
                                                            bottomEnd = 3.dp
                                                        )
                                                    )
                                                    .background(
                                                        if (day.focusMinutes > 0) {
                                                            Brush.verticalGradient(
                                                                colors = listOf(barTopColor, barBottomColor)
                                                            )
                                                        } else {
                                                            Brush.verticalGradient(
                                                                colors = listOf(
                                                                    MaterialTheme.colorScheme.surfaceVariant,
                                                                    MaterialTheme.colorScheme.surfaceVariant
                                                                )
                                                            )
                                                        }
                                                    )
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // X-axis Day Labels (Mon - Sun)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                summary.days.forEach { day ->
                                    val isSelected = selectedDay?.dayIndex == day.dayIndex
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { selectedDayIndex = day.dayIndex }
                                            .padding(vertical = 2.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = day.shortLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (isSelected || day.isToday) FontWeight.Bold else FontWeight.Normal,
                                            color = when {
                                                isSelected -> MaterialTheme.colorScheme.primary
                                                day.isToday -> MaterialTheme.colorScheme.onSurface
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            textAlign = TextAlign.Center,
                                            maxLines = 1
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(5.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    when {
                                                        isSelected -> MaterialTheme.colorScheme.primary
                                                        day.isToday -> MaterialTheme.colorScheme.secondary
                                                        else -> androidx.compose.ui.graphics.Color.Transparent
                                                    }
                                                )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Selected Day Detail Strip or Friendly Empty State Tip
                if (summary.totalMinutes == 0) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.background,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("weekly_chart_empty_state")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocalFireDepartment,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (summary.weekOffset == 0) {
                                    "No focus hours logged yet this week. Complete a study lock on the Vault tab to grow your weekly bar graph."
                                } else {
                                    "No study sessions were recorded in Room during ${summary.rangeLabel}."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else if (selectedDay != null) {
                    AnimatedContent(
                        targetState = selectedDay,
                        label = "weekly_selected_day_detail"
                    ) { day ->
                        SelectedDaySummaryStrip(
                            day = day,
                            dailyTargetMinutes = summary.dailyTargetMinutes
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeeklyMiniMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SelectedDaySummaryStrip(
    day: DailyFocusSummary,
    dailyTargetMinutes: Int
) {
    val metGoal = day.focusMinutes >= dailyTargetMinutes
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(
            1.dp,
            if (metGoal) {
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.outline
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("weekly_selected_day_strip")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (day.isToday) "${day.fullDateLabel} (Today)" else day.fullDateLabel,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (metGoal) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Daily goal met",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "${day.sessionCount} session(s) • ${day.focusMinutes}m",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (day.blockedCount > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.NotificationsOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "${day.blockedCount} blocked",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (metGoal) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                }
            ) {
                Text(
                    text = "${formatHoursDecimal(day.focusHours)} hrs",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = if (metGoal) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

private fun formatHoursDecimal(hours: Float): String {
    return String.format(Locale.US, "%.1f", hours.coerceAtLeast(0f))
}

private fun formatHoursShort(hours: Float): String {
    val safe = hours.coerceAtLeast(0f)
    return if (safe == 0f) "0h" else String.format(Locale.US, "%.1fh", safe)
}

private fun formatAxisHour(hours: Float): String {
    val roundedInt = hours.toInt()
    return if (hours == roundedInt.toFloat()) {
        "${roundedInt}h"
    } else {
        String.format(Locale.US, "%.1fh", hours)
    }
}
