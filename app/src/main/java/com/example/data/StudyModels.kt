package com.example.data

import java.security.MessageDigest

enum class StrictnessMode(
    val title: String,
    val badge: String,
    val summary: String
) {
    IRONCLAD(
        title = "Ironclad",
        badge = "UNBYPASSABLE",
        summary = "Zero early exit until timer hits 00:00. Only your allowed calls & music work."
    ),
    FRICTION_GUARD(
        title = "Friction Guard",
        badge = "3-MATH + HOLD",
        summary = "Emergency override requires 3 tough math problems in a row plus a 5s hold."
    ),
    PARTNER_PIN(
        title = "Partner PIN",
        badge = "SECRET PIN",
        summary = "A friend sets a 4-digit PIN before locking. Cannot exit early without it."
    )
}

enum class CallAllowPolicy(
    val title: String,
    val subtitle: String
) {
    WHITELIST_ONLY(
        title = "Whitelisted Numbers Only",
        subtitle = "Only your whitelisted numbers bypass the lock screen; other callers stay sealed out."
    ),
    ALL_CALLS(
        title = "Allow All Incoming Calls",
        subtitle = "Every phone call rings through while all app alerts stay muted."
    ),
    STARRED_ONLY(
        title = "Starred Contacts & Repeat Callers",
        subtitle = "Only favorite contacts or someone calling twice within 15 minutes."
    ),
    REPEAT_CALLERS(
        title = "Repeat Callers Only (Urgent)",
        subtitle = "Blocks single calls; lets urgent callers ring through on a 2nd attempt."
    )
}

enum class SoundscapeType(
    val title: String,
    val subtitle: String
) {
    OFF("Off", "Silent background"),
    WHITE_NOISE("White Noise", "Crisp focus mask"),
    RAIN("Rain", "Steady rainfall"),
    FOREST("Forest", "Wind & woodland")
}

data class StudyPreset(
    val id: String,
    val name: String,
    val durationMinutes: Int,
    val breakMinutes: Int,
    val tagline: String,
    val suggestedMode: StrictnessMode
)

val DefaultStudyPresets = listOf(
    StudyPreset(
        id = "pomodoro",
        name = "Pomodoro",
        durationMinutes = 25,
        breakMinutes = 5,
        tagline = "Classic crisp sprint",
        suggestedMode = StrictnessMode.FRICTION_GUARD
    ),
    StudyPreset(
        id = "deep_work",
        name = "Deep Work",
        durationMinutes = 50,
        breakMinutes = 10,
        tagline = "Sustained cognitive flow",
        suggestedMode = StrictnessMode.IRONCLAD
    ),
    StudyPreset(
        id = "exam_cram",
        name = "Exam Vault",
        durationMinutes = 90,
        breakMinutes = 15,
        tagline = "Zero-distraction lock",
        suggestedMode = StrictnessMode.IRONCLAD
    ),
    StudyPreset(
        id = "marathon",
        name = "Library Block",
        durationMinutes = 120,
        breakMinutes = 20,
        tagline = "Full chapter immersion",
        suggestedMode = StrictnessMode.IRONCLAD
    )
)

data class StudyTask(
    val id: String,
    val title: String,
    val completed: Boolean = false
)

data class CaughtNotificationItem(
    val packageName: String,
    val appLabel: String,
    val count: Int,
    val lastTimestampMillis: Long
)

data class NowPlayingInfo(
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val sourceApp: String = "",
    val isPlaying: Boolean = false,
    val hasActiveSession: Boolean = false,
    val positionMillis: Long = 0L,
    val durationMillis: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val isSpotifyConnected: Boolean = false,
    val deviceName: String = ""
)

data class ShieldPermissionsStatus(
    val hasDndAccess: Boolean = false,
    val hasNotificationListenerAccess: Boolean = false,
    val hasOverlayPermission: Boolean = false,
    val hasPostNotificationsPermission: Boolean = true,
    val isScreenPinned: Boolean = false
)

data class StudyReminderSchedule(
    val enabled: Boolean = false,
    val startHour: Int = 9,
    val startMinute: Int = 0,
    val endHour: Int = 21,
    val endMinute: Int = 0,
    val intervalMinutes: Int = 120,
    val activeDaysMask: Int = 0b1111111,
    val lastSessionStartedDateKey: String = ""
) {
    fun isDayEnabled(calendarDayOfWeek: Int): Boolean {
        // Calendar.SUNDAY == 1 .. Calendar.SATURDAY == 7 -> bit 0..6
        val bitIndex = (calendarDayOfWeek - 1).coerceIn(0, 6)
        return (activeDaysMask and (1 shl bitIndex)) != 0
    }

    fun toggleDay(bitIndex: Int): StudyReminderSchedule {
        val bit = 1 shl bitIndex.coerceIn(0, 6)
        val toggled = activeDaysMask xor bit
        // Always keep at least one day active
        val safeMask = if (toggled == 0) bit else toggled
        return copy(activeDaysMask = safeMask)
    }
}

data class CustomThemeConfig(
    val enabled: Boolean = false,
    val primaryColorArgb: Int = 0xFFF0A830.toInt(),
    val secondaryColorArgb: Int = 0xFF38C69A.toInt(),
    val canvasColorArgb: Int = 0xFF0B0E11.toInt()
)

data class ActiveLockSnapshot(
    val isLocked: Boolean = false,
    val startEpochMillis: Long = 0L,
    val endEpochMillis: Long = 0L,
    val plannedMinutes: Int = 25,
    val breakMinutes: Int = 5,
    val intention: String = "",
    val tasks: List<StudyTask> = emptyList(),
    val strictnessMode: StrictnessMode = StrictnessMode.IRONCLAD,
    val partnerPinHash: String = "",
    val noEmergencyEnd: Boolean = false,
    val allowMusicDuringLock: Boolean = true,
    val allowCallsDuringLock: Boolean = true,
    val overlayLockEnabled: Boolean = true,
    val pinScreenEnabled: Boolean = true,
    val keepScreenOn: Boolean = true,
    val callAllowPolicy: CallAllowPolicy = CallAllowPolicy.ALL_CALLS,
    val leaveAttempts: Int = 0,
    val previousInterruptionFilter: Int = -1,
    val ambientNoiseEnabled: Boolean = false,
    val selectedSoundscape: SoundscapeType = SoundscapeType.RAIN,
    val ambientNoiseVolume: Float = 0.55f,
    val dailyTargetMinutes: Int = 120,
    val reminderSchedule: StudyReminderSchedule = StudyReminderSchedule(),
    val bonusFocusXp: Int = 0,
    val focusQuoteText: String = "",
    val focusQuoteAuthor: String = "",
    val focusQuoteTag: String = "",
    val customTheme: CustomThemeConfig = CustomThemeConfig(),
    val batterySaverEnabled: Boolean = false,
    val monotonicEndRealtimeMillis: Long = 0L,
    val lockBootCount: Int = -1
) {
    fun remainingMillis(
        nowMillis: Long = System.currentTimeMillis(),
        currentRealtimeMillis: Long = android.os.SystemClock.elapsedRealtime(),
        currentBootCount: Int = -1
    ): Long {
        if (!isLocked) return 0L
        val sameBoot = lockBootCount < 0 || currentBootCount < 0 || lockBootCount == currentBootCount
        if (monotonicEndRealtimeMillis > 0L && sameBoot) {
            return (monotonicEndRealtimeMillis - currentRealtimeMillis).coerceAtLeast(0L)
        }
        val maxPlausibleMillis = (plannedMinutes.coerceAtLeast(1) * 60_000L) + 60_000L
        return (endEpochMillis - nowMillis).coerceIn(0L, maxPlausibleMillis)
    }

    fun isStillActive(
        nowMillis: Long = System.currentTimeMillis(),
        currentRealtimeMillis: Long = android.os.SystemClock.elapsedRealtime(),
        currentBootCount: Int = -1
    ): Boolean {
        return isLocked && remainingMillis(nowMillis, currentRealtimeMillis, currentBootCount) > 0L
    }
}

data class SessionSummaryDialogState(
    val intention: String,
    val durationMinutes: Int,
    val blockedCount: Int,
    val caughtApps: List<CaughtNotificationItem>,
    val tasksCompleted: Int,
    val tasksTotal: Int,
    val leaveAttempts: Int,
    val endedEarly: Boolean,
    val suggestedBreakMinutes: Int,
    val earnedXp: Int = 0,
    val xpBreakdownSummary: String = "",
    val streakDaysAfter: Int = 0,
    val leveledUpToRank: String? = null,
    val newlyUnlockedBadgeTitles: List<String> = emptyList(),
    val canClaimMysterySpark: Boolean = false,
    val claimedSparkTier: String? = null,
    val claimedSparkBonusXp: Int = 0,
    val claimedSparkFlavor: String = ""
)

object SecurityHashUtil {
    fun sha256(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(raw.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
