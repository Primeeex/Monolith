package com.example.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.LockStateStore
import com.example.data.MonolithDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Handles scheduled gentle study reminder alarms and notification snooze actions.
 * Only notifies if the user is not currently in a lock and has not started a study session yet today.
 */
class StudyReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val appContext = context.applicationContext
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val store = LockStateStore(appContext)
                val snapshot = store.getSnapshot()
                val schedule = snapshot.reminderSchedule

                val isLockActive = AntiBypassGuard.remainingMillisStrict(appContext, snapshot) > 0L

                when (action) {
                    StudyReminderScheduler.ACTION_SNOOZE_REMINDER -> {
                        StudyReminderScheduler.dismissReminderNotification(appContext)
                        if (schedule.enabled && !isLockActive) {
                            StudyReminderScheduler.scheduleSnooze(appContext, delayMinutes = 60)
                        }
                    }

                    StudyReminderScheduler.ACTION_STUDY_REMINDER -> {
                        val isSnooze = intent.getBooleanExtra(
                            StudyReminderScheduler.EXTRA_IS_SNOOZE,
                            false
                        )
                        val todayKey = LockStateStore.dateKeyFor()
                        val todayStart = StudyReminderScheduler.startOfTodayMillis()
                        val hasDbSessionToday = runCatching {
                            MonolithDatabase.getInstance(appContext)
                                .studySessionDao()
                                .countSessionsSince(todayStart) > 0
                        }.getOrDefault(false)
                        val hasStudiedToday =
                            schedule.lastSessionStartedDateKey == todayKey || hasDbSessionToday

                        if (schedule.enabled && !isLockActive && !hasStudiedToday) {
                            val inPreferredHours = isSnooze ||
                                StudyReminderScheduler.isWithinStudyWindow(schedule)
                            if (inPreferredHours) {
                                StudyReminderScheduler.postGentleReminderNotification(
                                    context = appContext,
                                    dailyTargetMinutes = snapshot.dailyTargetMinutes,
                                    isTest = false
                                )
                            }
                        }

                        // Chain the next upcoming reminder slot (or tomorrow if already studied today)
                        StudyReminderScheduler.syncSchedule(
                            context = appContext,
                            schedule = schedule,
                            hasStudiedToday = hasStudiedToday
                        )
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
