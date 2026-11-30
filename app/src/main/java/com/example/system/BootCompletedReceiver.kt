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
 * Prevents bypassing an active study lock by rebooting the phone, and restores
 * scheduled gentle study reminders after reboot or clock/timezone changes.
 */
class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val isBoot = action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_LOCKED_BOOT_COMPLETED
        val isTimeChange = action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED
        if (!isBoot && !isTimeChange) {
            return
        }

        val appContext = context.applicationContext
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val store = LockStateStore(appContext)
                val snapshot = store.getSnapshot()

                if (isBoot && snapshot.isStillActive()) {
                    val shield = FocusShieldController(appContext)
                    shield.enableStudyDnd(
                        callPolicy = snapshot.callAllowPolicy,
                        allowCalls = snapshot.allowCallsDuringLock,
                        allowMusic = snapshot.allowMusicDuringLock || snapshot.ambientNoiseEnabled
                    )
                    StudyLockService.start(
                        context = appContext,
                        endEpochMillis = snapshot.endEpochMillis,
                        intention = snapshot.intention
                    )
                    if (snapshot.overlayLockEnabled && shield.canDrawOverlays()) {
                        StudyOverlayLockService.start(appContext)
                    }
                } else if (isBoot && snapshot.isLocked && !snapshot.isStillActive()) {
                    // Lock expired while the device was powered off — restore DND so it doesn't stay stuck on
                    FocusShieldController(appContext).restoreDnd(snapshot.previousInterruptionFilter)
                }

                if (snapshot.reminderSchedule.enabled) {
                    val todayKey = LockStateStore.dateKeyFor()
                    val todayStart = StudyReminderScheduler.startOfTodayMillis()
                    val hasDbSessionToday = runCatching {
                        MonolithDatabase.getInstance(appContext)
                            .studySessionDao()
                            .countSessionsSince(todayStart) > 0
                    }.getOrDefault(false)
                    val hasStudiedToday =
                        snapshot.reminderSchedule.lastSessionStartedDateKey == todayKey || hasDbSessionToday

                    StudyReminderScheduler.syncSchedule(
                        context = appContext,
                        schedule = snapshot.reminderSchedule,
                        hasStudiedToday = hasStudiedToday
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
