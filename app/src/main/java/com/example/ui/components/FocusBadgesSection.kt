package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BadgeCategory
import com.example.data.BadgeRarity
import com.example.data.DopamineProfile
import com.example.data.StudyBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class BadgeFilter(val label: String, val tag: String) {
    ALL("All", "badge_filter_all"),
    STREAKS("Streaks", "badge_filter_streaks"),
    MASTERY("Mastery", "badge_filter_mastery")
}

@Composable
fun FocusBadgesSection(
    profile: DopamineProfile,
    modifier: Modifier = Modifier
) {
    val badges = profile.badges
    var selectedFilter by remember { mutableStateOf(BadgeFilter.ALL) }
    var inspectedBadge by remember { mutableStateOf<StudyBadge?>(null) }

    val filteredBadges = remember(badges, selectedFilter) {
        when (selectedFilter) {
            BadgeFilter.ALL -> badges
            BadgeFilter.STREAKS -> badges.filter { it.category == BadgeCategory.STREAK }
            BadgeFilter.MASTERY -> badges.filter { it.category == BadgeCategory.MASTERY }
        }
    }

    val streakUnlockedCount = remember(badges) {
        badges.count { it.category == BadgeCategory.STREAK && it.unlocked }
    }
    val streakTotalCount = remember(badges) {
        badges.count { it.category == BadgeCategory.STREAK }
    }
    val masteryUnlockedCount = remember(badges) {
        badges.count { it.category == BadgeCategory.MASTERY && it.unlocked }
    }
    val masteryTotalCount = remember(badges) {
        badges.count { it.category == BadgeCategory.MASTERY }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("focus_badges_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Section Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "FOCUS BADGES",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Saved permanently on this device • Best streak: ${profile.bestStreakDays}d",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.secondaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
                modifier = Modifier.testTag("focus_badges_unlocked_counter")
            ) {
                Text(
                    text = "${profile.unlockedBadgeCount}/${profile.totalBadgeCount} UNLOCKED",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        // Next Streak Milestone Callout Banner
        profile.nextLockedStreakBadge?.let { nextStreak ->
            NextStreakMilestoneCard(
                badge = nextStreak,
                currentStreakDays = profile.currentStreakDays,
                onClick = { inspectedBadge = nextStreak }
            )
        }

        // Filter Chips Row (All / Streaks / Mastery)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BadgeFilter.entries.forEach { filter ->
                val isSelected = selectedFilter == filter
                val countLabel = when (filter) {
                    BadgeFilter.ALL -> "${profile.unlockedBadgeCount}/${profile.totalBadgeCount}"
                    BadgeFilter.STREAKS -> "$streakUnlockedCount/$streakTotalCount"
                    BadgeFilter.MASTERY -> "$masteryUnlockedCount/$masteryTotalCount"
                }
                Surface(
                    onClick = { selectedFilter = filter },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag(filter.tag)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${filter.label} $countLabel",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 2-Column Trophy Cabinet Grid
        filteredBadges.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { badge ->
                    FocusBadgeTile(
                        badge = badge,
                        onClick = { inspectedBadge = badge },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) {
                    Box(modifier = Modifier.weight(1f))
                }
            }
        }
    }

    inspectedBadge?.let { badge ->
        FocusBadgeDetailDialog(
            badge = badge,
            onDismiss = { inspectedBadge = null }
        )
    }
}

@Composable
private fun NextStreakMilestoneCard(
    badge: StudyBadge,
    currentStreakDays: Int,
    onClick: () -> Unit
) {
    val animatedProgress by animateFloatAsState(
        targetValue = badge.progressFraction,
        animationSpec = tween(durationMillis = 600),
        label = "next_streak_badge_progress"
    )
    val daysRemaining = (badge.targetProgress - badge.currentProgress).coerceAtLeast(1)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("next_streak_badge_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f)
                        )
                    )
                )
                .padding(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocalFireDepartment,
                                contentDescription = "Next streak Focus Badge",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = "NEXT STREAK BADGE • ${badge.title.uppercase()}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (currentStreakDays > 0) {
                                    "$daysRemaining more streak day(s) to unlock +${badge.rewardXp} XP"
                                } else {
                                    "Complete a session today to ignite your streak (+${badge.rewardXp} XP)"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Text(
                        text = "${badge.currentProgress}/${badge.targetProgress}d",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    if (animatedProgress > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(animatedProgress.coerceAtLeast(0.05f))
                                .clip(RoundedCornerShape(50))
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            MaterialTheme.colorScheme.primary,
                                            MaterialTheme.colorScheme.secondary
                                        )
                                    )
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusBadgeTile(
    badge: StudyBadge,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rarityAccent = rarityColorFor(badge.rarity)
    val iconTint = if (badge.unlocked) rarityAccent else MaterialTheme.colorScheme.onSurfaceVariant
    val unlockedDateText = remember(badge.unlockedAtMillis) {
        badge.unlockedAtMillis?.let { millis ->
            SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(millis))
        }
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = if (badge.unlocked) {
            MaterialTheme.colorScheme.surfaceVariant
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (badge.unlocked) 1.25.dp else 1.dp,
            color = if (badge.unlocked) {
                rarityAccent.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outline
            }
        ),
        modifier = modifier
            .heightIn(min = 148.dp)
            .testTag("focus_badge_${badge.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            if (badge.unlocked) {
                                rarityAccent.copy(alpha = 0.18f)
                            } else {
                                MaterialTheme.colorScheme.background
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = iconForFocusBadge(badge.id),
                        contentDescription = badge.title,
                        tint = iconTint,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (badge.unlocked) {
                        rarityAccent.copy(alpha = 0.16f)
                    } else {
                        MaterialTheme.colorScheme.background
                    }
                ) {
                    Text(
                        text = badge.rarity.label,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        color = if (badge.unlocked) rarityAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = badge.title,
                style = MaterialTheme.typography.titleSmall,
                color = if (badge.unlocked) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = badge.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(2.dp))

            if (badge.unlocked) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Verified,
                            contentDescription = "Unlocked",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = unlockedDateText ?: "Unlocked",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Text(
                        text = "+${badge.rewardXp} XP",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = rarityAccent
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.background)
                    ) {
                        if (badge.progressFraction > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(badge.progressFraction.coerceAtLeast(0.06f))
                                    .clip(RoundedCornerShape(50))
                                    .background(rarityAccent.copy(alpha = 0.85f))
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${badge.currentProgress}/${badge.targetProgress} ${badge.progressUnit}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "+${badge.rewardXp} XP",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusBadgeDetailDialog(
    badge: StudyBadge,
    onDismiss: () -> Unit
) {
    val rarityAccent = rarityColorFor(badge.rarity)
    val fullDate = remember(badge.unlockedAtMillis) {
        badge.unlockedAtMillis?.let { millis ->
            SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault()).format(Date(millis))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(
                            if (badge.unlocked) {
                                rarityAccent.copy(alpha = 0.2f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = iconForFocusBadge(badge.id),
                        contentDescription = badge.title,
                        tint = if (badge.unlocked) rarityAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = badge.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${badge.rarity.label} • ${badge.category.label.uppercase()} • +${badge.rewardXp} XP",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = rarityAccent
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = badge.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(
                        1.dp,
                        if (badge.unlocked) {
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.outline
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (badge.unlocked) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Verified,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Badge Unlocked & Saved Locally",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            if (fullDate != null) {
                                Text(
                                    text = "Earned on $fullDate",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            val streakSnap = badge.unlockedStreakDays
                            if (streakSnap != null && streakSnap > 0) {
                                Text(
                                    text = "Streak at unlock: $streakSnap consecutive day(s)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "PROGRESS TO UNLOCK",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${badge.currentProgress} / ${badge.targetProgress} ${badge.progressUnit}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = rarityAccent
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                if (badge.progressFraction > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(badge.progressFraction.coerceAtLeast(0.05f))
                                            .clip(RoundedCornerShape(50))
                                            .background(rarityAccent)
                                    )
                                }
                            }
                            Text(
                                text = "Once unlocked, this Focus Badge is stored permanently in your local vault along with +${badge.rewardXp} bonus Focus XP.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("dismiss_badge_detail_button")
            ) {
                Text("Close")
            }
        }
    )
}

@Composable
private fun rarityColorFor(rarity: BadgeRarity): Color = when (rarity) {
    BadgeRarity.COMMON -> MaterialTheme.colorScheme.secondary
    BadgeRarity.RARE -> MaterialTheme.colorScheme.primary
    BadgeRarity.EPIC -> MaterialTheme.colorScheme.tertiary
    BadgeRarity.MYTHIC -> MaterialTheme.colorScheme.primary
}

private fun iconForFocusBadge(id: String): ImageVector = when (id) {
    "streak_2" -> Icons.Default.AutoAwesome
    "streak_3" -> Icons.Default.LocalFireDepartment
    "streak_7" -> Icons.Default.Whatshot
    "streak_14" -> Icons.Default.MilitaryTech
    "streak_30" -> Icons.Default.WorkspacePremium
    "first_seal" -> Icons.Default.Lock
    "iron_will" -> Icons.Default.Shield
    "deep_flow" -> Icons.Default.Bolt
    "target_crusher" -> Icons.Default.Flag
    "task_finisher" -> Icons.Default.CheckCircle
    "distraction_slayer" -> Icons.Default.NotificationsOff
    "focus_centurion" -> Icons.Default.EmojiEvents
    else -> Icons.Default.EmojiEvents
}
