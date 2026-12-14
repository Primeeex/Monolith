package com.example.system

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.data.StudyReminderSchedule
import java.util.Calendar
import java.util.Locale

/**
 * Schedules gentle, Play-Policy-compliant inexact reminders during the user's preferred study
 * hours if they haven't started a study session yet that day.
 */
object StudyReminderScheduler {

    const val CHANNEL_GENTLE_REMINDER = "monolith_gentle_reminders"
    const val NOTIFICATION_ID_REMINDER = 4301

    const val ACTION_STUDY_REMINDER = "me.preonic.monolith.action.STUDY_REMINDER"
    const val ACTION_SNOOZE_REMINDER = "me.preonic.monolith.action.SNOOZE_REMINDER"
    const val EXTRA_IS_SNOOZE = "extra_is_snooze"

    private const val REQUEST_CODE_REMINDER = 4201
    private const val REQUEST_CODE_SNOOZE = 4202

    private val gentleTitles = listOf(
        "Your quiet study window is open",
        "Ready for a calm focus block?",
        "A gentle nudge toward your goal",
        "Time to seal distractions away"
    )

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_GENTLE_REMINDER,
                "Gentle Study Reminders",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Calm reminders during your preferred study hours if you haven't started a session yet."
                enableVibration(true)
                setShowBadge(true)
            }
            nm.createNotificationChannel(channel)
        }
    }

    /**
     * Synchronizes the AlarmManager trigger with the user's current schedule and today's study status.
     * Returns the scheduled trigger epoch millis, or null if reminders are disabled.
     */
    fun syncSchedule(
        context: Context,
        schedule: StudyReminderSchedule,
        hasStudiedToday: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): Long? {
        ensureChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = buildReminderPendingIntent(context, isSnooze = false)

        if (!schedule.enabled || schedule.activeDaysMask == 0) {
            alarmManager.cancel(pendingIntent)
            alarmManager.cancel(buildReminderPendingIntent(context, isSnooze = true))
            return null
        }

        val nextTrigger = computeNextTriggerMillis(
            schedule = schedule,
            hasStudiedToday = hasStudiedToday,
            nowMillis = nowMillis
        ) ?: run {
            alarmManager.cancel(pendingIntent)
            return null
        }

        scheduleInexactWakeup(alarmManager, nextTrigger, pendingIntent)
        return nextTrigger
    }

    fun scheduleSnooze(context: Context, delayMinutes: Int = 60): Long {
        ensureChannel(context)
        dismissReminderNotification(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerAt = System.currentTimeMillis() + (delayMinutes * 60_000L)
        val pendingIntent = buildReminderPendingIntent(context, isSnooze = true)
        scheduleInexactWakeup(alarmManager, triggerAt, pendingIntent)
        return triggerAt
    }

    fun cancelAll(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(buildReminderPendingIntent(context, isSnooze = false))
        alarmManager.cancel(buildReminderPendingIntent(context, isSnooze = true))
        dismissReminderNotification(context)
    }

    fun dismissReminderNotification(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(NOTIFICATION_ID_REMINDER)
    }

    /**
     * Computes the next valid reminder timestamp within the user's preferred study hours and active days.
     * Skips the remainder of today if the user has already started a study session today.
     */
    fun computeNextTriggerMillis(
        schedule: StudyReminderSchedule,
        hasStudiedToday: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): Long? {
        if (!schedule.enabled || schedule.activeDaysMask == 0) return null

        val minFutureMillis = nowMillis + 30_000L
        val startDayOffset = if (hasStudiedToday) 1 else 0

        for (dayOffset in startDayOffset..7) {
            val startCal = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_YEAR, dayOffset)
                set(Calendar.HOUR_OF_DAY, schedule.startHour.coerceIn(0, 23))
                set(Calendar.MINUTE, schedule.startMinute.coerceIn(0, 59))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }

            if (!schedule.isDayEnabled(startCal.get(Calendar.DAY_OF_WEEK))) {
                continue
            }

            val windowStartMillis = startCal.timeInMillis
            val endCal = Calendar.getInstance().apply {
                timeInMillis = windowStartMillis
                set(Calendar.HOUR_OF_DAY, schedule.endHour.coerceIn(0, 23))
                set(Calendar.MINUTE, schedule.endMinute.coerceIn(0, 59))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            // Handle overnight preferred windows (e.g., 21:00 -> 01:00)
            if (endCal.timeInMillis <= windowStartMillis) {
                endCal.add(Calendar.DAY_OF_YEAR, 1)
            }
            val windowEndMillis = endCal.timeInMillis

            if (schedule.intervalMinutes <= 0) {
                // Once per day at preferred start time
                if (windowStartMillis >= minFutureMillis) {
                    return windowStartMillis
                }
            } else {
                val stepMillis = schedule.intervalMinutes.coerceAtLeast(30) * 60_000L
                var slot = windowStartMillis
                while (slot <= windowEndMillis) {
                    if (slot >= minFutureMillis) {
                        return slot
                    }
                    slot += stepMillis
                }
            }
        }
        return null
    }

    fun isWithinStudyWindow(
        schedule: StudyReminderSchedule,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val startMins = schedule.startHour * 60 + schedule.startMinute
        val endMins = schedule.endHour * 60 + schedule.endMinute
        val currentMins = nowCal.get(Calendar.HOUR_OF_DAY) * 60 + nowCal.get(Calendar.MINUTE)

        return if (endMins > startMins) {
            schedule.isDayEnabled(nowCal.get(Calendar.DAY_OF_WEEK)) &&
                currentMins in startMins..endMins
        } else if (endMins < startMins) {
            // Overnight window: either late evening on an active day, or early morning after an active day
            if (currentMins >= startMins) {
                schedule.isDayEnabled(nowCal.get(Calendar.DAY_OF_WEEK))
            } else if (currentMins <= endMins) {
                val yesterday = (nowCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
                schedule.isDayEnabled(yesterday.get(Calendar.DAY_OF_WEEK))
            } else {
                false
            }
        } else {
            // Identical start and end means single-point daily reminder at start
            schedule.isDayEnabled(nowCal.get(Calendar.DAY_OF_WEEK))
        }
    }

    fun postGentleReminderNotification(
        context: Context,
        dailyTargetMinutes: Int,
        isTest: Boolean = false
    ): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }

        ensureChannel(context)

        val openVaultIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openVaultPending = PendingIntent.getActivity(
            context,
            4203,
            openVaultIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, StudyReminderReceiver::class.java).apply {
            action = ACTION_SNOOZE_REMINDER
        }
        val snoozePending = PendingIntent.getBroadcast(
            context,
            4204,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dayIndex = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
        val title = if (isTest) {
            "Gentle Study Reminder Preview"
        } else {
            gentleTitles[dayIndex % gentleTitles.size]
        }

        val targetText = formatDurationCompact(dailyTargetMinutes)
        val body = if (isTest) {
            "This is how Monolith will gently nudge you during your study hours if you haven't started toward your $targetText goal yet."
        } else {
            "You haven't started a study session yet today. Even a short focus block moves you closer to your $targetText daily goal."
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_GENTLE_REMINDER)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openVaultPending)
            .addAction(0, "Start Studying", openVaultPending)
            .addAction(0, "Snooze 1h", snoozePending)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID_REMINDER, notification)
        return true
    }

    fun startOfTodayMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        return Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun formatTime12h(hour24: Int, minute: Int): String {
        val h = hour24.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        val amPm = if (h < 12) "AM" else "PM"
        val displayHour = when {
            h == 0 -> 12
            h > 12 -> h - 12
            else -> h
        }
        return if (m == 0) {
            "$displayHour $amPm"
        } else {
            String.format(Locale.US, "%d:%02d %s", displayHour, m, amPm)
        }
    }

    fun formatNextTriggerSummary(nextTriggerMillis: Long?, nowMillis: Long = System.currentTimeMillis()): String {
        if (nextTriggerMillis == null) return "Not scheduled"
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val targetCal = Calendar.getInstance().apply { timeInMillis = nextTriggerMillis }
        val timeLabel = formatTime12h(
            targetCal.get(Calendar.HOUR_OF_DAY),
            targetCal.get(Calendar.MINUTE)
        )

        val sameYear = nowCal.get(Calendar.YEAR) == targetCal.get(Calendar.YEAR)
        val dayDiff = if (sameYear) {
            targetCal.get(Calendar.DAY_OF_YEAR) - nowCal.get(Calendar.DAY_OF_YEAR)
        } else {
            val tomorrow = (nowCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
            if (tomorrow.get(Calendar.YEAR) == targetCal.get(Calendar.YEAR) &&
                tomorrow.get(Calendar.DAY_OF_YEAR) == targetCal.get(Calendar.DAY_OF_YEAR)
            ) 1 else 2
        }

        return when (dayDiff) {
            0 -> "Today at $timeLabel"
            1 -> "Tomorrow at $timeLabel"
            else -> {
                val dayName = targetCal.getDisplayName(
                    Calendar.DAY_OF_WEEK,
                    Calendar.SHORT,
                    Locale.getDefault()
                ) ?: "Next"
                "$dayName at $timeLabel"
            }
        }
    }

    private fun formatDurationCompact(minutes: Int): String {
        val hrs = minutes / 60
        val rem = minutes % 60
        return when {
            hrs > 0 && rem == 0 -> "${hrs}h"
            hrs > 0 -> "${hrs}h ${rem}m"
            else -> "${minutes}m"
        }
    }

    private fun buildReminderPendingIntent(context: Context, isSnooze: Boolean): PendingIntent {
        val intent = Intent(context, StudyReminderReceiver::class.java).apply {
            action = ACTION_STUDY_REMINDER
            putExtra(EXTRA_IS_SNOOZE, isSnooze)
        }
        val requestCode = if (isSnooze) REQUEST_CODE_SNOOZE else REQUEST_CODE_REMINDER
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun scheduleInexactWakeup(
        alarmManager: AlarmManager,
        triggerAtMillis: Long,
        pendingIntent: PendingIntent
    ) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            } else {
                alarmManager.set(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
        }
    }
}
