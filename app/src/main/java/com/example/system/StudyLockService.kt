package com.example.system

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.LockStateStore
import com.example.data.SoundscapeType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class StudyLockService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var timerJob: Job? = null
    private val soundEngine = FocusSoundEngine()
    private lateinit var lockStateStore: LockStateStore
    private lateinit var shieldController: FocusShieldController
    private var isStoppingIntentionally = false

    override fun onCreate() {
        super.onCreate()
        lockStateStore = LockStateStore(applicationContext)
        shieldController = FocusShieldController(applicationContext)
        ensureNotificationChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                isStoppingIntentionally = true
                soundEngine.stop()
                StudyVaultRuntimeBus.setLockActive(false)
                clearReturnAlert(this)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_SOUNDSCAPE -> {
                val typeName = intent.getStringExtra(EXTRA_SOUNDSCAPE) ?: SoundscapeType.OFF.name
                val type = runCatching { SoundscapeType.valueOf(typeName) }.getOrDefault(SoundscapeType.OFF)
                val gain = intent.getFloatExtra(EXTRA_SOUNDSCAPE_GAIN, 0.55f)
                val batterySaver = intent.getBooleanExtra(EXTRA_BATTERY_SAVER, false)
                soundEngine.setGain(gain)
                if (type == SoundscapeType.OFF) {
                    soundEngine.stop()
                } else {
                    soundEngine.start(type, batterySaver = batterySaver)
                }
                return START_STICKY
            }

            ACTION_RETURN_ALERT -> {
                postReturnToStudyAlert()
                return START_STICKY
            }

            else -> {
                isStoppingIntentionally = false
                val endEpoch = intent?.getLongExtra(EXTRA_END_EPOCH, 0L) ?: 0L
                val intention = intent?.getStringExtra(EXTRA_INTENTION).orEmpty()
                startLockForeground(endEpoch, intention)
            }
        }
        return START_STICKY
    }

    private fun startLockForeground(initialEndEpoch: Long, initialIntention: String) {
        StudyVaultRuntimeBus.setLockActive(true)
        val notification = buildStatusNotification(
            remainingText = formatDuration(
                (initialEndEpoch - System.currentTimeMillis()).coerceAtLeast(0L)
            ),
            intention = initialIntention
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID_LOCK,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID_LOCK,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID_LOCK, notification)
        }

        timerJob?.cancel()
        timerJob = serviceScope.launch {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            while (isActive) {
                val snapshot = lockStateStore.getSnapshot()
                if (!snapshot.isLocked) {
                    isStoppingIntentionally = true
                    soundEngine.stop()
                    StudyVaultRuntimeBus.setLockActive(false)
                    clearReturnAlert(applicationContext)
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    break
                }

                // Keep background ambient noise player aligned with user's active toggle, choice & Battery Saver
                if (snapshot.ambientNoiseEnabled && snapshot.selectedSoundscape != SoundscapeType.OFF) {
                    soundEngine.setGain(snapshot.ambientNoiseVolume)
                    soundEngine.start(
                        type = snapshot.selectedSoundscape,
                        batterySaver = snapshot.batterySaverEnabled
                    )
                } else {
                    soundEngine.stop()
                }

                val remaining = AntiBypassGuard.remainingMillisStrict(applicationContext, snapshot)
                if (remaining <= 0L) {
                    // Restore DND once the lock deadline naturally expires even if Activity is backgrounded
                    isStoppingIntentionally = true
                    shieldController.restoreDnd(snapshot.previousInterruptionFilter)
                    soundEngine.stop()
                    StudyVaultRuntimeBus.setLockActive(false)
                    StudyOverlayLockService.stop(applicationContext)
                    clearReturnAlert(applicationContext)
                    postSessionCompletedNotification(snapshot.plannedMinutes)
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    break
                }

                // Continuously re-seal Do Not Disturb if manually toggled off in Quick Settings
                shieldController.ensureStudyDndEnforced(
                    callPolicy = snapshot.callAllowPolicy,
                    allowCalls = snapshot.allowCallsDuringLock,
                    allowMusic = snapshot.allowMusicDuringLock || snapshot.ambientNoiseEnabled
                )

                // Self-heal overlay lock immediately if the system or user killed it while locked
                if (snapshot.overlayLockEnabled &&
                    Settings.canDrawOverlays(applicationContext) &&
                    !StudyVaultRuntimeBus.isOverlayActive.value
                ) {
                    StudyOverlayLockService.start(applicationContext)
                }

                // Enforce Call Mode grace window even when overlay is not mounted
                if (StudyVaultRuntimeBus.isPermittedCallActive.get() &&
                    StudyVaultRuntimeBus.hasCallModeGraceExpired() &&
                    !AntiBypassGuard.isRealPhoneCallActive(applicationContext)
                ) {
                    StudyVaultRuntimeBus.clearCallModeState()
                    StudyVaultRuntimeBus.applyCallModeAbuseCooldown()
                    lockStateStore.incrementLeaveAttempts()
                    if (snapshot.overlayLockEnabled && Settings.canDrawOverlays(applicationContext)) {
                        if (StudyVaultRuntimeBus.isOverlayActive.value) {
                            StudyOverlayLockService.restoreFullOverlay(applicationContext)
                        } else {
                            StudyOverlayLockService.start(applicationContext)
                        }
                        StudyOverlayLockService.bringVaultActivityToFront(applicationContext)
                    } else {
                        postReturnToStudyAlert()
                    }
                }

                nm.notify(
                    NOTIFICATION_ID_LOCK,
                    buildStatusNotification(
                        remainingText = formatDuration(remaining),
                        intention = snapshot.intention,
                        allowCalls = snapshot.allowCallsDuringLock,
                        allowMusic = snapshot.allowMusicDuringLock,
                        batterySaver = snapshot.batterySaverEnabled
                    )
                )
                val baseInterval = if (snapshot.batterySaverEnabled) {
                    remaining.coerceIn(1_000L, BATTERY_SAVER_UPDATE_INTERVAL_MS)
                } else {
                    remaining.coerceIn(1_000L, STANDARD_UPDATE_INTERVAL_MS)
                }
                val updateIntervalMillis = if (StudyVaultRuntimeBus.isPermittedCallActive.get()) {
                    baseInterval.coerceAtMost(1_500L)
                } else {
                    baseInterval
                }
                delay(updateIntervalMillis)
            }
        }
    }

    private fun postReturnToStudyAlert() {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            action = StudyOverlayLockService.ACTION_RETURN_TO_VAULT
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pending = PendingIntent.getActivity(
            this,
            102,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val alert = NotificationCompat.Builder(this, CHANNEL_GUARD_ALERT)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle("Monolith Lock Still Active")
            .setContentText("Your study session is still sealed. Tap to return to the Vault.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()

        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID_RETURN, alert)
    }

    private fun postSessionCompletedNotification(plannedMinutes: Int) {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pending = PendingIntent.getActivity(
            this,
            103,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_GUARD_ALERT)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Study Lock Complete (${plannedMinutes}m)")
            .setContentText("Your phone is unlocked! Tap to claim your Focus XP & Mystery Spark.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()

        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID_COMPLETE, notification)
    }

    private fun buildStatusNotification(
        remainingText: String,
        intention: String,
        allowCalls: Boolean = true,
        allowMusic: Boolean = true,
        batterySaver: Boolean = false
    ): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            action = StudyOverlayLockService.ACTION_RETURN_TO_VAULT
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pending = PendingIntent.getActivity(
            this,
            101,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val exceptionsNote = when {
            allowCalls && allowMusic -> "Calls & music permitted"
            allowCalls -> "Calls permitted"
            allowMusic -> "Music permitted"
            else -> "Total silence"
        }
        val ecoSuffix = if (batterySaver) " • Battery Saver" else ""
        val subtitle = if (intention.isNotBlank()) {
            "$remainingText left • $intention$ecoSuffix"
        } else {
            "$remainingText remaining • $exceptionsNote$ecoSuffix"
        }

        val notification = NotificationCompat.Builder(this, CHANNEL_LOCK_STATUS)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle(getString(R.string.app_name) + " Vault Sealed")
            .setContentText(subtitle)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(pending)
            .build()
        notification.flags = notification.flags or
            Notification.FLAG_NO_CLEAR or
            Notification.FLAG_ONGOING_EVENT
        return notification
    }

    private fun ensureNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val lockChannel = NotificationChannel(
                CHANNEL_LOCK_STATUS,
                "Active Study Lock",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows remaining time while your phone is sealed for studying"
                setShowBadge(false)
            }
            val alertChannel = NotificationChannel(
                CHANNEL_GUARD_ALERT,
                "Focus Guard Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Reminds you to return if you leave Monolith during an active lock"
            }
            nm.createNotificationChannel(lockChannel)
            nm.createNotificationChannel(alertChannel)
        }
    }

    private fun formatDuration(millis: Long): String {
        val totalSec = (millis / 1000L).coerceAtLeast(0L)
        val hrs = totalSec / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return if (hrs > 0) {
            "%d:%02d:%02d".format(hrs, mins, secs)
        } else {
            "%02d:%02d".format(mins, secs)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        if (isStoppingIntentionally) return
        // Schedule immediate OS-level resurrection alarm in case the OEM kills the process
        BootCompletedReceiver.scheduleLockResealAlarm(applicationContext, delayMillis = 1_500L)
        serviceScope.launch {
            val snapshot = lockStateStore.getSnapshot()
            if (AntiBypassGuard.remainingMillisStrict(applicationContext, snapshot) > 0L) {
                start(
                    context = applicationContext,
                    endEpochMillis = snapshot.endEpochMillis,
                    intention = snapshot.intention
                )
                if (snapshot.overlayLockEnabled && Settings.canDrawOverlays(applicationContext)) {
                    StudyOverlayLockService.start(applicationContext)
                    StudyOverlayLockService.bringVaultActivityToFront(applicationContext)
                }
            }
        }
    }

    override fun onDestroy() {
        val unexpectedDestroy = !isStoppingIntentionally && StudyVaultRuntimeBus.isLockActive.value
        super.onDestroy()
        soundEngine.stop()
        timerJob?.cancel()
        serviceScope.cancel()
        if (unexpectedDestroy) {
            BootCompletedReceiver.scheduleLockResealAlarm(applicationContext, delayMillis = 1_200L)
        }
    }

    companion object {
        private const val CHANNEL_LOCK_STATUS = "monolith_lock_status"
        private const val CHANNEL_GUARD_ALERT = "monolith_guard_alert"
        private const val NOTIFICATION_ID_LOCK = 4101
        private const val NOTIFICATION_ID_RETURN = 4102
        private const val NOTIFICATION_ID_COMPLETE = 4103

        const val ACTION_START = "me.preonic.monolith.action.LOCK_START"
        const val ACTION_STOP = "me.preonic.monolith.action.LOCK_STOP"
        const val ACTION_SOUNDSCAPE = "me.preonic.monolith.action.SOUNDSCAPE"
        const val ACTION_RETURN_ALERT = "me.preonic.monolith.action.RETURN_ALERT"

        const val EXTRA_END_EPOCH = "extra_end_epoch"
        const val EXTRA_INTENTION = "extra_intention"
        const val EXTRA_SOUNDSCAPE = "extra_soundscape"
        const val EXTRA_SOUNDSCAPE_GAIN = "extra_soundscape_gain"
        const val EXTRA_BATTERY_SAVER = "extra_battery_saver"

        private const val STANDARD_UPDATE_INTERVAL_MS = 2_000L
        private const val BATTERY_SAVER_UPDATE_INTERVAL_MS = 8_000L

        fun start(context: Context, endEpochMillis: Long, intention: String) {
            val intent = Intent(context, StudyLockService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_END_EPOCH, endEpochMillis)
                putExtra(EXTRA_INTENTION, intention)
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, StudyLockService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
        }

        fun updateSoundscape(
            context: Context,
            type: SoundscapeType,
            gain: Float,
            batterySaver: Boolean = false
        ) {
            val intent = Intent(context, StudyLockService::class.java).apply {
                action = ACTION_SOUNDSCAPE
                putExtra(EXTRA_SOUNDSCAPE, type.name)
                putExtra(EXTRA_SOUNDSCAPE_GAIN, gain)
                putExtra(EXTRA_BATTERY_SAVER, batterySaver)
            }
            runCatching { context.startService(intent) }
        }

        fun notifyReturnToStudy(context: Context) {
            val intent = Intent(context, StudyLockService::class.java).apply {
                action = ACTION_RETURN_ALERT
            }
            runCatching { context.startService(intent) }
        }

        fun clearReturnAlert(context: Context) {
            runCatching {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.cancel(NOTIFICATION_ID_RETURN)
            }
        }
    }
}
