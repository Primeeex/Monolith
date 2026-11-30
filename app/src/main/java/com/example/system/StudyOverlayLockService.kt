package com.example.system

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.app.NotificationCompat
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.MainActivity
import com.example.data.DopamineEngine
import com.example.data.LockStateStore
import com.example.data.MonolithDatabase
import com.example.data.SecurityHashUtil
import com.example.data.SessionSummaryDialogState
import com.example.data.SoundscapeType
import com.example.data.StrictnessMode
import com.example.data.StudyQuoteLibrary
import com.example.data.StudySessionEntity
import com.example.ui.components.OverlayLockScreenContent
import com.example.ui.components.OverlayUiState
import com.example.ui.theme.MonolithTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.ceil

/**
 * System Alert Window (TYPE_APPLICATION_OVERLAY) Foreground Service acting as the primary
 * study lock screen that remains on top of other apps, providing media controls,
 * background ambient noise (White Noise / Rain / Forest), optional calls access,
 * and strict Zero-Escape enforcement when Emergency End is removed.
 */
class StudyOverlayLockService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var windowManager: WindowManager
    private lateinit var lockStateStore: LockStateStore
    private lateinit var shieldController: FocusShieldController
    private lateinit var mediaController: MediaPlaybackController

    private var overlayView: ComposeView? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null
    private var tickerJob: Job? = null
    private var isEndingSession = false

    private val overlayUiState = MutableStateFlow(OverlayUiState())

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        lockStateStore = LockStateStore(applicationContext)
        shieldController = FocusShieldController(applicationContext)
        mediaController = MediaPlaybackController(applicationContext)
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                teardownOverlayAndStop()
                return START_NOT_STICKY
            }

            ACTION_MINIMIZE_FOR_CALL -> {
                if (overlayUiState.value.snapshot.allowCallsDuringLock) {
                    switchOverlayWindowMode(minimizedForCall = true)
                }
                return START_STICKY
            }

            ACTION_RESTORE_FULL -> {
                StudyVaultRuntimeBus.isPermittedCallActive.set(false)
                StudyVaultRuntimeBus.setIncomingCallDetected(false)
                switchOverlayWindowMode(minimizedForCall = false)
                return START_STICKY
            }

            else -> {
                if (!Settings.canDrawOverlays(this)) {
                    StudyVaultRuntimeBus.setOverlayActive(false)
                    stopSelf()
                    return START_NOT_STICKY
                }
                startForegroundSafe()
                mountOverlayIfNeeded()
                startObserversAndTicker()
            }
        }
        return START_STICKY
    }

    private fun startForegroundSafe() {
        val notification = buildOverlayNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID_OVERLAY,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID_OVERLAY,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID_OVERLAY, notification)
        }
    }

    private fun mountOverlayIfNeeded() {
        if (overlayView != null) {
            switchOverlayWindowMode(minimizedForCall = false)
            return
        }

        val owner = OverlayLifecycleOwner().apply { onCreate() }
        lifecycleOwner = owner

        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setContent {
                val state by overlayUiState.collectAsState()
                val activeEnvironment = if (state.ambientNoiseEnabled) {
                    state.activeSoundscape
                } else {
                    SoundscapeType.OFF
                }
                MonolithTheme(
                    environment = activeEnvironment,
                    customTheme = state.snapshot.customTheme
                ) {
                    OverlayLockScreenContent(
                        state = state,
                        onTogglePlayPause = {
                            if (state.snapshot.allowMusicDuringLock) {
                                mediaController.togglePlayPause()
                                serviceScope.launch {
                                    delay(160L)
                                    mediaController.refreshNowPlaying()
                                }
                            }
                        },
                        onSkipPrevious = {
                            if (state.snapshot.allowMusicDuringLock) {
                                mediaController.skipPrevious()
                                serviceScope.launch {
                                    delay(200L)
                                    mediaController.refreshNowPlaying()
                                }
                            }
                        },
                        onSkipNext = {
                            if (state.snapshot.allowMusicDuringLock) {
                                mediaController.skipNext()
                                serviceScope.launch {
                                    delay(200L)
                                    mediaController.refreshNowPlaying()
                                }
                            }
                        },
                        onChangeVolume = { fraction ->
                            mediaController.setVolumeFraction(fraction)
                            overlayUiState.update { it.copy(mediaVolume = fraction) }
                        },
                        onToggleAmbientNoise = { enabled ->
                            updateAmbientNoise(
                                enabled = enabled,
                                type = state.activeSoundscape,
                                volume = state.ambientVolume
                            )
                        },
                        onSelectSoundscape = { type ->
                            updateAmbientNoise(
                                enabled = type != SoundscapeType.OFF,
                                type = if (type == SoundscapeType.OFF) state.activeSoundscape else type,
                                volume = state.ambientVolume
                            )
                        },
                        onChangeAmbientVolume = { volume ->
                            updateAmbientNoise(
                                enabled = state.ambientNoiseEnabled,
                                type = state.activeSoundscape,
                                volume = volume
                            )
                        },
                        onOpenPhoneDialer = { openDialerFromOverlay() },
                        onRestoreFullOverlay = {
                            StudyVaultRuntimeBus.isPermittedCallActive.set(false)
                            StudyVaultRuntimeBus.setIncomingCallDetected(false)
                            switchOverlayWindowMode(minimizedForCall = false)
                        },
                        onRefreshQuote = {
                            val nextQuote = StudyQuoteLibrary.pickRandomQuote(
                                excludeText = overlayUiState.value.snapshot.focusQuoteText
                            )
                            serviceScope.launch {
                                lockStateStore.updateFocusQuote(nextQuote)
                            }
                        },
                        onVerifyPartnerPin = { pin ->
                            val snap = overlayUiState.value.snapshot
                            if (snap.noEmergencyEnd || snap.strictnessMode == StrictnessMode.IRONCLAD) {
                                false
                            } else {
                                val expectedHash = snap.partnerPinHash
                                expectedHash.isNotBlank() && SecurityHashUtil.sha256(pin) == expectedHash
                            }
                        },
                        onConfirmEmergencyEndStudy = {
                            val snap = overlayUiState.value.snapshot
                            if (!snap.noEmergencyEnd && snap.strictnessMode != StrictnessMode.IRONCLAD) {
                                endStudySessionFromOverlay(endedEarly = true)
                            }
                        }
                    )
                }
            }
        }

        val added = runCatching {
            windowManager.addView(composeView, buildWindowParams(minimizedForCall = false))
            true
        }.getOrDefault(false)

        if (added) {
            overlayView = composeView
            StudyVaultRuntimeBus.setOverlayActive(true)
        } else {
            owner.onDestroy()
            lifecycleOwner = null
            StudyVaultRuntimeBus.setOverlayActive(false)
            stopSelf()
        }
    }

    private fun updateAmbientNoise(enabled: Boolean, type: SoundscapeType, volume: Float) {
        val clampedVol = volume.coerceIn(0.05f, 1f)
        val effectiveType = if (type == SoundscapeType.OFF) SoundscapeType.RAIN else type
        overlayUiState.update {
            it.copy(
                ambientNoiseEnabled = enabled,
                activeSoundscape = effectiveType,
                ambientVolume = clampedVol
            )
        }
        serviceScope.launch {
            lockStateStore.updatePreferences(
                ambientNoiseEnabled = enabled,
                selectedSoundscape = effectiveType,
                ambientNoiseVolume = clampedVol
            )
        }
        StudyLockService.updateSoundscape(
            context = applicationContext,
            type = if (enabled) effectiveType else SoundscapeType.OFF,
            gain = clampedVol,
            batterySaver = overlayUiState.value.snapshot.batterySaverEnabled
        )
    }

    private fun switchOverlayWindowMode(minimizedForCall: Boolean) {
        val view = overlayView ?: return
        overlayUiState.update { it.copy(isMinimizedForCall = minimizedForCall) }
        runCatching {
            windowManager.updateViewLayout(view, buildWindowParams(minimizedForCall))
        }
    }

    private fun buildWindowParams(minimizedForCall: Boolean): WindowManager.LayoutParams {
        val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        return if (minimizedForCall) {
            WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                windowType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            }
        } else {
            @Suppress("DEPRECATION")
            val fullFlags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                if (overlayUiState.value.snapshot.keepScreenOn) {
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                } else {
                    0
                }
            WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                windowType,
                fullFlags,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.CENTER
                softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
        }
    }

    private fun startObserversAndTicker() {
        tickerJob?.cancel()
        tickerJob = serviceScope.launch {
            launch {
                lockStateStore.snapshotFlow.collectLatest { snapshot ->
                    if (!snapshot.isLocked) {
                        teardownOverlayAndStop()
                        return@collectLatest
                    }
                    val keepScreenChanged = overlayUiState.value.snapshot.keepScreenOn != snapshot.keepScreenOn
                    overlayUiState.update {
                        it.copy(
                            snapshot = snapshot,
                            remainingMillis = snapshot.remainingMillis(),
                            ambientNoiseEnabled = snapshot.ambientNoiseEnabled,
                            activeSoundscape = snapshot.selectedSoundscape,
                            ambientVolume = snapshot.ambientNoiseVolume
                        )
                    }
                    if (keepScreenChanged && !overlayUiState.value.isMinimizedForCall) {
                        overlayView?.let { view ->
                            runCatching {
                                windowManager.updateViewLayout(view, buildWindowParams(minimizedForCall = false))
                            }
                        }
                    }
                }
            }

            launch {
                StudyVaultRuntimeBus.nowPlaying.collectLatest { np ->
                    overlayUiState.update { it.copy(nowPlaying = np) }
                }
            }

            launch {
                StudyVaultRuntimeBus.totalBlockedCount.collectLatest { count ->
                    overlayUiState.update { it.copy(blockedCount = count) }
                }
            }

            launch {
                StudyVaultRuntimeBus.incomingCallDetected.collectLatest { incomingCall ->
                    if (incomingCall && overlayView != null && overlayUiState.value.snapshot.allowCallsDuringLock) {
                        switchOverlayWindowMode(minimizedForCall = true)
                    }
                }
            }

            // Wall-clock countdown sync: 1s normally, or 15s eco interval in Battery Saver mode
            var tick = 0
            while (isActive) {
                val snapshot = lockStateStore.getSnapshot()
                if (!snapshot.isLocked) {
                    teardownOverlayAndStop()
                    break
                }
                val remaining = snapshot.remainingMillis()
                if (remaining <= 0L) {
                    endStudySessionFromOverlay(endedEarly = false)
                    break
                }
                val refreshMod = if (snapshot.batterySaverEnabled) 2 else 3
                if (tick % refreshMod == 0) {
                    mediaController.refreshNowPlaying()
                }
                overlayUiState.update {
                    it.copy(
                        snapshot = snapshot,
                        remainingMillis = remaining,
                        mediaVolume = mediaController.getVolumeFraction()
                    )
                }
                tick++
                val tickDelay = if (snapshot.batterySaverEnabled) {
                    remaining.coerceIn(1_000L, 15_000L)
                } else {
                    1_000L
                }
                delay(tickDelay)
            }
        }
    }

    private fun openDialerFromOverlay() {
        if (!overlayUiState.value.snapshot.allowCallsDuringLock) return
        switchOverlayWindowMode(minimizedForCall = true)
        StudyVaultRuntimeBus.isPermittedCallActive.set(true)
        val dialIntent = Intent(Intent.ACTION_DIAL).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(dialIntent) }
    }

    private fun endStudySessionFromOverlay(endedEarly: Boolean) {
        if (isEndingSession) return
        isEndingSession = true
        serviceScope.launch {
            try {
                val snapshot = lockStateStore.getSnapshot()
                if (snapshot.isLocked) {
                    shieldController.restoreDnd(snapshot.previousInterruptionFilter)
                    StudyVaultRuntimeBus.setLockActive(false)
                    StudyLockService.stop(applicationContext)

                    val now = System.currentTimeMillis()
                    val elapsedMillis = (now - snapshot.startEpochMillis).coerceAtLeast(60_000L)
                    val actualMinutes = if (!endedEarly) {
                        snapshot.plannedMinutes
                    } else {
                        ceil(elapsedMillis / 60_000.0).toInt().coerceAtLeast(1)
                    }

                    val blockedTotal = StudyVaultRuntimeBus.totalBlockedCount.value
                    val caughtList = StudyVaultRuntimeBus.caughtNotifications.value
                    val tasksDone = snapshot.tasks.count { it.completed }
                    val tasksTotal = snapshot.tasks.size
                    val storedStrictness = if (snapshot.noEmergencyEnd) {
                        "ZERO_ESCAPE"
                    } else {
                        snapshot.strictnessMode.name
                    }

                    val db = MonolithDatabase.getInstance(applicationContext)
                    val beforeSessions = runCatching {
                        db.studySessionDao().getAllSessions().first()
                    }.getOrDefault(emptyList())
                    val persistedBadgesBefore = runCatching {
                        db.focusBadgeDao().getUnlockedBadgesSnapshot()
                    }.getOrDefault(emptyList())
                    val beforeProfile = DopamineEngine.computeProfile(
                        sessions = beforeSessions,
                        bonusXp = snapshot.bonusFocusXp,
                        dailyTargetMinutes = snapshot.dailyTargetMinutes,
                        persistedBadges = persistedBadgesBefore,
                        nowMillis = now
                    )

                    val newSession = StudySessionEntity(
                        intention = snapshot.intention.ifBlank { "${snapshot.plannedMinutes}m Study Vault" },
                        startedAtMillis = snapshot.startEpochMillis,
                        completedAtMillis = now,
                        plannedMinutes = snapshot.plannedMinutes,
                        actualMinutes = actualMinutes,
                        strictnessMode = storedStrictness,
                        blockedNotificationsCount = blockedTotal,
                        leaveAttempts = snapshot.leaveAttempts,
                        completed = !endedEarly,
                        tasksCompleted = tasksDone,
                        tasksTotal = tasksTotal
                    )

                    val xpBreakdown = DopamineEngine.computeSessionXp(
                        actualMinutes = actualMinutes,
                        strictnessModeName = storedStrictness,
                        noEmergencyEnd = snapshot.noEmergencyEnd,
                        tasksCompleted = tasksDone,
                        completedFullSession = !endedEarly,
                        streakDays = beforeProfile.currentStreakDays.coerceAtLeast(1)
                    )

                    val afterSessions = listOf(newSession) + beforeSessions
                    val candidateAfterProfile = DopamineEngine.computeProfile(
                        sessions = afterSessions,
                        bonusXp = snapshot.bonusFocusXp + xpBreakdown.streakBonusXp,
                        dailyTargetMinutes = snapshot.dailyTargetMinutes,
                        persistedBadges = persistedBadgesBefore,
                        nowMillis = now
                    )
                    val newlyQualifiedBadges = DopamineEngine.collectNewlyUnlockedBadgeEntities(
                        profile = candidateAfterProfile,
                        persistedBadges = persistedBadgesBefore,
                        nowMillis = now
                    )
                    // Persist badges BEFORE inserting the session so ViewModel's sessions Flow
                    // observer sees them already saved and cannot race this completion path.
                    val newlyPersistedBadges = if (newlyQualifiedBadges.isNotEmpty()) {
                        val rowIds = db.focusBadgeDao().insertUnlockedBadges(newlyQualifiedBadges)
                        newlyQualifiedBadges.filterIndexed { index, _ ->
                            rowIds.getOrElse(index) { -1L } != -1L
                        }
                    } else {
                        emptyList()
                    }
                    db.studySessionDao().insertSession(newSession)
                    lockStateStore.clearActiveLock()
                    val badgeBonusXp = newlyPersistedBadges.sumOf { it.bonusXpAwarded }
                    val totalPersistedBonusDelta = xpBreakdown.streakBonusXp + badgeBonusXp
                    if (totalPersistedBonusDelta > 0) {
                        lockStateStore.addBonusFocusXp(totalPersistedBonusDelta)
                    }

                    val afterProfile = DopamineEngine.computeProfile(
                        sessions = afterSessions,
                        bonusXp = snapshot.bonusFocusXp + totalPersistedBonusDelta,
                        dailyTargetMinutes = snapshot.dailyTargetMinutes,
                        persistedBadges = persistedBadgesBefore + newlyPersistedBadges,
                        nowMillis = now
                    )

                    val leveledUpTitle = if (afterProfile.rank.level > beforeProfile.rank.level) {
                        "Lv.${afterProfile.rank.level} ${afterProfile.rank.title}"
                    } else {
                        null
                    }
                    val newlyUnlockedTitles = newlyPersistedBadges.map { it.title }

                    if (!endedEarly) {
                        RewardFeedbackPlayer.playCelebration(
                            context = applicationContext,
                            isGrandReward = leveledUpTitle != null || newlyUnlockedTitles.isNotEmpty()
                        )
                    }

                    StudyVaultRuntimeBus.postPendingSessionSummary(
                        SessionSummaryDialogState(
                            intention = snapshot.intention.ifBlank { "Focused Study Session" },
                            durationMinutes = actualMinutes,
                            blockedCount = blockedTotal,
                            caughtApps = caughtList,
                            tasksCompleted = tasksDone,
                            tasksTotal = tasksTotal,
                            leaveAttempts = snapshot.leaveAttempts,
                            endedEarly = endedEarly,
                            suggestedBreakMinutes = snapshot.breakMinutes,
                            earnedXp = xpBreakdown.totalXp + badgeBonusXp,
                            xpBreakdownSummary = xpBreakdown.toReadableSummary(badgeBonusXp = badgeBonusXp),
                            streakDaysAfter = afterProfile.currentStreakDays,
                            leveledUpToRank = leveledUpTitle,
                            newlyUnlockedBadgeTitles = newlyUnlockedTitles,
                            canClaimMysterySpark = !endedEarly
                        )
                    )
                }
            } finally {
                teardownOverlayAndStop()
            }
        }
    }

    private fun teardownOverlayAndStop() {
        tickerJob?.cancel()
        tickerJob = null
        overlayView?.let { view ->
            runCatching { windowManager.removeViewImmediate(view) }
        }
        overlayView = null
        lifecycleOwner?.onDestroy()
        lifecycleOwner = null
        StudyVaultRuntimeBus.setOverlayActive(false)
        StudyVaultRuntimeBus.setIncomingCallDetected(false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun buildOverlayNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pending = PendingIntent.getActivity(
            this,
            201,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_OVERLAY)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle("Monolith Lock Overlay Active")
            .setContentText("Staying on top of other apps until your study session ends.")
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(pending)
            .build()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_OVERLAY,
                "Study Lock Overlay",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps the Monolith study lock screen on top of other apps"
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        overlayView?.let { runCatching { windowManager.removeViewImmediate(it) } }
        overlayView = null
        lifecycleOwner?.onDestroy()
        lifecycleOwner = null
        StudyVaultRuntimeBus.setOverlayActive(false)
        serviceScope.cancel()
    }

    companion object {
        private const val CHANNEL_OVERLAY = "monolith_overlay_lock"
        private const val NOTIFICATION_ID_OVERLAY = 4201

        const val ACTION_START = "com.example.action.OVERLAY_START"
        const val ACTION_STOP = "com.example.action.OVERLAY_STOP"
        const val ACTION_MINIMIZE_FOR_CALL = "com.example.action.OVERLAY_MINIMIZE_FOR_CALL"
        const val ACTION_RESTORE_FULL = "com.example.action.OVERLAY_RESTORE_FULL"

        fun start(context: Context) {
            if (!Settings.canDrawOverlays(context)) return
            val intent = Intent(context, StudyOverlayLockService::class.java).apply {
                action = ACTION_START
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
            val intent = Intent(context, StudyOverlayLockService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
        }

        fun minimizeForCall(context: Context) {
            if (!StudyVaultRuntimeBus.isOverlayActive.value) return
            val intent = Intent(context, StudyOverlayLockService::class.java).apply {
                action = ACTION_MINIMIZE_FOR_CALL
            }
            runCatching { context.startService(intent) }
        }

        fun restoreFullOverlay(context: Context) {
            if (!StudyVaultRuntimeBus.isOverlayActive.value) return
            val intent = Intent(context, StudyOverlayLockService::class.java).apply {
                action = ACTION_RESTORE_FULL
            }
            runCatching { context.startService(intent) }
        }
    }
}
