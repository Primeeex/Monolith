package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "study_sessions")
data class StudySessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val intention: String,
    val startedAtMillis: Long,
    val completedAtMillis: Long,
    val plannedMinutes: Int,
    val actualMinutes: Int,
    val strictnessMode: String,
    val blockedNotificationsCount: Int,
    val leaveAttempts: Int,
    val completed: Boolean,
    val tasksCompleted: Int,
    val tasksTotal: Int
)

@Entity(tableName = "trusted_contacts")
data class TrustedContactEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phoneNumber: String,
    val relationship: String,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val bypassEnabled: Boolean = true
)

@Entity(tableName = "focus_badges")
data class FocusBadgeEntity(
    @PrimaryKey val badgeId: String,
    val title: String,
    val description: String,
    val category: String,
    val rarity: String,
    val unlockedAtMillis: Long,
    val unlockedStreakDays: Int,
    val bonusXpAwarded: Int
)
