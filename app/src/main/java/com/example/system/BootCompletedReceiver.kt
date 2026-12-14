package com.example.system

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import com.example.data.LockStateStore
import com.example.data.MonolithDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Prevents bypassing an active study lock by rebooting the phone, swiping the task away,
 * or changing system Date & Time, and restores scheduled gentle study reminders.
 */
class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val isBoot = action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_LOCKED_BOOT_COMPLETED
        val isTimeChange = action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED
        val isReseal = action == ACTION_RESEAL_ACTIVE_LOCK
        if (!isBoot && !isTimeChange && !isReseal) {
            return
        }

        val appContext = context.applicationContext
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val store = LockStateStore(appContext)
                val snapshot = store.getSnapshot()
                val nowWall = System.currentTimeMillis()
                val nowRealtime = SystemClock.elapsedRealtime()
                val bootNow = AntiBypassGuard.currentBootCount(appContext)

                if (isReseal && snapshot.isLocked) {
                    val strictRemaining = AntiBypassGuard.remainingMillisStrict(
                        context = appContext,
                        snapshot = snapshot,
                        nowWallMillis = nowWall,
                        nowRealtimeMillis = nowRealtime
                    )
                    if (strictRemaining > 0L) {
                        val shield = FocusShieldController(appContext)
                        shield.ensureStudyDndEnforced(
                            callPolicy = snapshot.callAllowPolicy,
                            allowCalls = snapshot.allowCallsDuringLock,
                            allowMusic = snapshot.allowMusicDuringLock || snapshot.ambientNoiseEnabled
                        )
                        StudyLockService.start(
                            context = appContext,
                            endEpochMillis = snapshot.endEpochMillis,
                            intention = snapshot.intention
                        )
                        if (snapshot.overlayLockEnabled && Settings.canDrawOverlays(appContext)) {
                            StudyOverlayLockService.start(appContext)
                            StudyOverlayLockService.bringVaultActivityToFront(appContext)
                        }
                    }
                    return@launch
                }

                if (isTimeChange && snapshot.isLocked) {
                    // System clock was modified while locked: rely on monotonic uptime clock
                    // and re-anchor wall-clock endEpochMillis so "Unlocks at" stays accurate
                    // and advancing the phone clock forward cannot unlock the vault early.
                    val strictRemaining = AntiBypassGuard.remainingMillisStrict(
                        context = appContext,
                        snapshot = snapshot,
                        nowWallMillis = nowWall,
                        nowRealtimeMillis = nowRealtime
                    )
                    if (strictRemaining > 0L) {
                        val anchoredEndWall = nowWall + strictRemaining
                        val anchoredMonotonic = if (snapshot.monotonicEndRealtimeMillis > 0L && snapshot.lockBootCount == bootNow) {
                            snapshot.monotonicEndRealtimeMillis
                        } else {
                            nowRealtime + strictRemaining
                        }
                        store.resyncLockDeadlines(
                            endEpochMillis = anchoredEndWall,
                            monotonicEndRealtimeMillis = anchoredMonotonic,
                            lockBootCount = bootNow
                        )
                        StudyLockService.start(
                            context = appContext,
                            endEpochMillis = anchoredEndWall,
                            intention = snapshot.intention
                        )
                        val shield = FocusShieldController(appContext)
                        if (snapshot.overlayLockEnabled && shield.canDrawOverlays()) {
                            StudyOverlayLockService.start(appContext)
                        }
                    }
                } else if (isBoot && snapshot.isLocked) {
                    val maxSessionMillis = (snapshot.plannedMinutes.coerceAtLeast(1) * 60_000L)
                    val remainingAfterBoot = (snapshot.endEpochMillis - nowWall)
                        .coerceIn(0L, maxSessionMillis)
                    if (remainingAfterBoot > 0L) {
                        val anchoredEndWall = nowWall + remainingAfterBoot
                        store.resyncLockDeadlines(
                            endEpochMillis = anchoredEndWall,
                            monotonicEndRealtimeMillis = nowRealtime + remainingAfterBoot,
                            lockBootCount = bootNow
                        )
                        val shield = FocusShieldController(appContext)
                        shield.enableStudyDnd(
                            callPolicy = snapshot.callAllowPolicy,
                            allowCalls = snapshot.allowCallsDuringLock,
                            allowMusic = snapshot.allowMusicDuringLock || snapshot.ambientNoiseEnabled
                        )
                        StudyLockService.start(
                            context = appContext,
                            endEpochMillis = anchoredEndWall,
                            intention = snapshot.intention
                        )
                        if (snapshot.overlayLockEnabled && shield.canDrawOverlays()) {
                            StudyOverlayLockService.start(appContext)
                        }
                    } else {
                        // Lock expired while the device was powered off — restore DND so it doesn't stay stuck on
                        FocusShieldController(appContext).restoreDnd(snapshot.previousInterruptionFilter)
                    }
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

    companion object {
        const val ACTION_RESEAL_ACTIVE_LOCK = "me.preonic.monolith.action.RESEAL_ACTIVE_LOCK"
        private const val REQUEST_CODE_RESEAL = 4901

        /**
         * Schedules a lightweight, permission-free AlarmManager safety check 1.5s from now
         * so swiping Monolith from Recents cannot terminate an active study lock.
         */
        fun scheduleLockResealAlarm(context: Context, delayMillis: Long = 1_500L) {
            val appContext = context.applicationContext
            val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(appContext, BootCompletedReceiver::class.java).apply {
                action = ACTION_RESEAL_ACTIVE_LOCK
            }
            val pending = PendingIntent.getBroadcast(
                appContext,
                REQUEST_CODE_RESEAL,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val triggerAt = SystemClock.elapsedRealtime() + delayMillis.coerceAtLeast(1_000L)
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.ELAPSED_REALTIME_WAKEUP,
                        triggerAt,
                        pending
                    )
                } else {
                    alarmManager.set(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pending)
                }
            }
        }
    }
}
