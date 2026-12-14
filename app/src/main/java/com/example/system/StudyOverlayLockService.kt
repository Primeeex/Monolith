package com.example.system

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.MainActivity
import com.example.data.CallAllowPolicy
import com.example.data.DopamineEngine
import com.example.data.LockStateStore
import com.example.data.MonolithDatabase
import com.example.data.PhoneNumberMatcher
import com.example.data.RepeatMode
import com.example.data.SecurityHashUtil
import com.example.data.SessionSummaryDialogState
import com.example.data.SoundscapeType
import com.example.data.SpotifyApiResult
import com.example.data.SpotifySearchResults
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
    private lateinit var spotifyClient: SpotifyAuthAndApiClient

    private var overlayRootView: FrameLayout? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null
    private var tickerJob: Job? = null
    private var guardAlertJob: Job? = null
    private var isEndingSession = false
    private var isStoppingIntentionally = false
    private var callConfirmedActive = false
    private var noCallStreakSeconds = 0
    private var lastEscapeResealRealtimeMs = 0L
    private var lastEscapeCountRealtimeMs = 0L
    private var escapeReceiverRegistered = false

    private val overlayUiState = MutableStateFlow(OverlayUiState())

    private val systemEscapeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            if (isEndingSession || isStoppingIntentionally) return
            val snapshot = overlayUiState.value.snapshot
            if (AntiBypassGuard.remainingMillisStrict(applicationContext, snapshot) <= 0L) return

            val inValidCallWindow = overlayUiState.value.isMinimizedForCall &&
                (!StudyVaultRuntimeBus.hasCallModeGraceExpired() ||
                    AntiBypassGuard.isRealPhoneCallActive(applicationContext))
            if (inValidCallWindow) return

            if (action == Intent.ACTION_SCREEN_ON ||
                action == Intent.ACTION_USER_PRESENT ||
                action == ACTION_CLOSE_SYSTEM_DIALOGS_LEGACY
            ) {
                reassertOverlayOnTop(countAsEscape = action == ACTION_CLOSE_SYSTEM_DIALOGS_LEGACY)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        lockStateStore = LockStateStore(applicationContext)
        shieldController = FocusShieldController(applicationContext)
        mediaController = MediaPlaybackController(applicationContext)
        spotifyClient = SpotifyAuthAndApiClient(applicationContext)
        ensureChannel()
        registerEscapeReceiver()
    }

    private fun registerEscapeReceiver() {
        if (escapeReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(ACTION_CLOSE_SYSTEM_DIALOGS_LEGACY)
        }
        runCatching {
            ContextCompat.registerReceiver(
                this,
                systemEscapeReceiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED
            )
            escapeReceiverRegistered = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                isStoppingIntentionally = true
                teardownOverlayAndStop()
                return START_NOT_STICKY
            }

            ACTION_MINIMIZE_FOR_CALL -> {
                if (overlayUiState.value.snapshot.allowCallsDuringLock ||
                    StudyVaultRuntimeBus.isPermittedCallActive.get()
                ) {
                    if (StudyVaultRuntimeBus.getCallModeGraceRemainingMillis() <= 0L) {
                        StudyVaultRuntimeBus.startPermittedCallGraceWindow()
                    }
                    callConfirmedActive = AntiBypassGuard.isRealPhoneCallActive(applicationContext)
                    noCallStreakSeconds = 0
                    switchOverlayWindowMode(minimizedForCall = true)
                }
                return START_STICKY
            }

            ACTION_RESTORE_FULL -> {
                StudyVaultRuntimeBus.clearCallModeState()
                StudyVaultRuntimeBus.setIncomingCallDetected(false)
                callConfirmedActive = false
                noCallStreakSeconds = 0
                switchOverlayWindowMode(minimizedForCall = false)
                return START_STICKY
            }

            else -> {
                isStoppingIntentionally = false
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
        val existingRoot = overlayRootView
        if (existingRoot != null && existingRoot.isAttachedToWindow) {
            switchOverlayWindowMode(minimizedForCall = false)
            applyImmersiveOverlayUi(existingRoot)
            existingRoot.requestFocus()
            return
        }
        if (existingRoot != null) {
            runCatching { windowManager.removeViewImmediate(existingRoot) }
            overlayRootView = null
            lifecycleOwner?.onDestroy()
            lifecycleOwner = null
        }

        val owner = OverlayLifecycleOwner().apply { onCreate() }
        lifecycleOwner = owner

        val container = object : FrameLayout(this) {
            override fun dispatchKeyEvent(event: KeyEvent?): Boolean {
                if (event != null && !overlayUiState.value.isMinimizedForCall) {
                    when (event.keyCode) {
                        KeyEvent.KEYCODE_BACK,
                        KeyEvent.KEYCODE_APP_SWITCH,
                        KeyEvent.KEYCODE_MENU,
                        KeyEvent.KEYCODE_HOME,
                        KeyEvent.KEYCODE_SEARCH -> {
                            if (event.action == KeyEvent.ACTION_UP) {
                                showGuardAlert("Study Vault is sealed until the timer reaches 00:00.")
                            }
                            return true
                        }
                    }
                }
                return super.dispatchKeyEvent(event)
            }

            override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
                super.onWindowFocusChanged(hasWindowFocus)
                if (isEndingSession || isStoppingIntentionally) return
                if (overlayUiState.value.isMinimizedForCall) return
                if (hasWindowFocus) {
                    applyImmersiveOverlayUi(this)
                } else {
                    // Ignore screen-off (Power button); only re-assert when the screen is awake
                    // (notification shade pull-down, notification tap, Quick Settings, or Recents).
                    val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
                    if (pm == null || pm.isInteractive) {
                        reassertOverlayOnTop(countAsEscape = true)
                    }
                }
            }
        }.apply {
            isFocusable = true
            isFocusableInTouchMode = true
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
        }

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
                                handleOverlayTogglePlayPause()
                            }
                        },
                        onSkipPrevious = {
                            if (state.snapshot.allowMusicDuringLock) {
                                handleOverlaySkip(next = false)
                            }
                        },
                        onSkipNext = {
                            if (state.snapshot.allowMusicDuringLock) {
                                handleOverlaySkip(next = true)
                            }
                        },
                        onSeekTo = { positionMs ->
                            if (state.snapshot.allowMusicDuringLock) {
                                handleOverlaySeekTo(positionMs)
                            }
                        },
                        onSeekBy = { deltaMs ->
                            if (state.snapshot.allowMusicDuringLock) {
                                val np = StudyVaultRuntimeBus.nowPlaying.value
                                val target = if (np.durationMillis > 0L) {
                                    (np.positionMillis + deltaMs).coerceIn(0L, np.durationMillis)
                                } else {
                                    (np.positionMillis + deltaMs).coerceAtLeast(0L)
                                }
                                handleOverlaySeekTo(target)
                            }
                        },
                        onToggleShuffle = {
                            if (state.snapshot.allowMusicDuringLock) {
                                handleOverlayToggleShuffle()
                            }
                        },
                        onCycleRepeat = {
                            if (state.snapshot.allowMusicDuringLock) {
                                handleOverlayCycleRepeat()
                            }
                        },
                        onChangeVolume = { fraction ->
                            mediaController.setVolumeFraction(fraction)
                            overlayUiState.update { it.copy(mediaVolume = fraction) }
                        },
                        onSearchSpotify = { query ->
                            if (state.snapshot.allowMusicDuringLock) {
                                handleOverlaySearchSpotify(query)
                            }
                        },
                        onPlaySpotifyUri = { uri, label ->
                            if (state.snapshot.allowMusicDuringLock) {
                                handleOverlayPlaySpotifyUri(uri, label)
                            }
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
                        onDialNumber = { number -> dialNumberFromOverlay(number) },
                        onRestoreFullOverlay = {
                            StudyVaultRuntimeBus.clearCallModeState()
                            StudyVaultRuntimeBus.setIncomingCallDetected(false)
                            callConfirmedActive = false
                            noCallStreakSeconds = 0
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

        container.addView(
            composeView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        val added = runCatching {
            windowManager.addView(container, buildWindowParams(minimizedForCall = false))
            true
        }.getOrDefault(false)

        if (added) {
            overlayRootView = container
            applyImmersiveOverlayUi(container)
            container.requestFocus()
            StudyVaultRuntimeBus.setOverlayActive(true)
        } else {
            owner.onDestroy()
            lifecycleOwner = null
            StudyVaultRuntimeBus.setOverlayActive(false)
            stopSelf()
        }
    }

    private fun applyImmersiveOverlayUi(view: View) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                view.windowInsetsController?.let { controller ->
                    controller.systemBarsBehavior =
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    controller.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                }
            }
        } else {
            @Suppress("DEPRECATION")
            view.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                    View.SYSTEM_UI_FLAG_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                    View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                )
        }
    }

    private fun reassertOverlayOnTop(countAsEscape: Boolean) {
        val nowMs = SystemClock.elapsedRealtime()
        if (nowMs - lastEscapeResealRealtimeMs < 350L) return
        lastEscapeResealRealtimeMs = nowMs

        serviceScope.launch {
            val snapshot = lockStateStore.getSnapshot()
            if (AntiBypassGuard.remainingMillisStrict(applicationContext, snapshot) <= 0L) return@launch
            if (overlayUiState.value.isMinimizedForCall) return@launch

            // Re-seal Study DND in case Quick Settings was used to disable it
            shieldController.ensureStudyDndEnforced(
                callPolicy = snapshot.callAllowPolicy,
                allowCalls = snapshot.allowCallsDuringLock,
                allowMusic = snapshot.allowMusicDuringLock || snapshot.ambientNoiseEnabled
            )

            val root = overlayRootView
            if (root == null || !root.isAttachedToWindow) {
                mountOverlayIfNeeded()
            } else {
                runCatching {
                    windowManager.updateViewLayout(root, buildWindowParams(minimizedForCall = false))
                    applyImmersiveOverlayUi(root)
                    root.requestFocus()
                }
            }

            // Pull the locked Vault Activity right back to the foreground behind the overlay
            // so any app opened from a notification tap is immediately buried.
            bringVaultActivityToFront(applicationContext)

            if (countAsEscape && nowMs - lastEscapeCountRealtimeMs >= 4_000L) {
                lastEscapeCountRealtimeMs = nowMs
                lockStateStore.incrementLeaveAttempts()
                showGuardAlert("Vault Sealed — notifications & app switching are blocked.")
            }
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
        val view = overlayRootView ?: return
        overlayUiState.update { it.copy(isMinimizedForCall = minimizedForCall) }
        runCatching {
            windowManager.updateViewLayout(view, buildWindowParams(minimizedForCall))
            if (!minimizedForCall) {
                applyImmersiveOverlayUi(view)
                view.requestFocus()
            }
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
                WindowManager.LayoutParams.FLAG_FULLSCREEN or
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
                        isStoppingIntentionally = true
                        teardownOverlayAndStop()
                        return@collectLatest
                    }
                    val keepScreenChanged = overlayUiState.value.snapshot.keepScreenOn != snapshot.keepScreenOn
                    overlayUiState.update {
                        it.copy(
                            snapshot = snapshot,
                            remainingMillis = AntiBypassGuard.remainingMillisStrict(applicationContext, snapshot),
                            ambientNoiseEnabled = snapshot.ambientNoiseEnabled,
                            activeSoundscape = snapshot.selectedSoundscape,
                            ambientVolume = snapshot.ambientNoiseVolume
                        )
                    }
                    if (keepScreenChanged && !overlayUiState.value.isMinimizedForCall) {
                        overlayRootView?.let { view ->
                            runCatching {
                                windowManager.updateViewLayout(view, buildWindowParams(minimizedForCall = false))
                                applyImmersiveOverlayUi(view)
                            }
                        }
                    }
                }
            }

            launch {
                MonolithDatabase.getInstance(applicationContext)
                    .trustedContactDao()
                    .getAllContacts()
                    .collectLatest { contacts ->
                        StudyVaultRuntimeBus.updateWhitelistedContacts(contacts)
                        overlayUiState.update { it.copy(trustedContacts = contacts) }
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
                StudyVaultRuntimeBus.spotifyConnected.collectLatest { connected ->
                    overlayUiState.update { it.copy(spotifyConnected = connected) }
                }
            }

            launch {
                StudyVaultRuntimeBus.spotifyPlaylists.collectLatest { playlists ->
                    overlayUiState.update { it.copy(spotifyPlaylists = playlists) }
                }
            }

            launch {
                StudyVaultRuntimeBus.spotifyGuardMode.collectLatest { guardMode ->
                    overlayUiState.update { it.copy(spotifyGuardMode = guardMode) }
                }
            }

            launch {
                StudyVaultRuntimeBus.jukeboxPicksRemaining.collectLatest { picksLeft ->
                    overlayUiState.update { it.copy(jukeboxPicksRemaining = picksLeft) }
                }
            }

            launch {
                if (spotifyClient.isConnected() && StudyVaultRuntimeBus.spotifyPlaylists.value.isEmpty()) {
                    when (val pl = spotifyClient.fetchUserPlaylists()) {
                        is SpotifyApiResult.Success -> {
                            StudyVaultRuntimeBus.updateSpotifyRuntime(
                                connected = true,
                                playlists = pl.data,
                                guardMode = spotifyClient.getGuardMode()
                            )
                        }
                        is SpotifyApiResult.Error -> Unit
                    }
                }
            }

            launch {
                StudyVaultRuntimeBus.incomingCallDetected.collectLatest { incomingCall ->
                    if (incomingCall && overlayRootView != null && overlayUiState.value.snapshot.allowCallsDuringLock) {
                        StudyVaultRuntimeBus.startPermittedCallGraceWindow()
                        callConfirmedActive = true
                        noCallStreakSeconds = 0
                        switchOverlayWindowMode(minimizedForCall = true)
                    }
                }
            }

            // Countdown + Anti-Bypass Watchdog:
            // Monitors Call Mode, continuously re-enforces Study DND, and self-heals the overlay
            // if detached or obscured while a lock is active.
            var tick = 0
            while (isActive) {
                val snapshot = lockStateStore.getSnapshot()
                if (!snapshot.isLocked) {
                    isStoppingIntentionally = true
                    teardownOverlayAndStop()
                    break
                }
                val remaining = AntiBypassGuard.remainingMillisStrict(applicationContext, snapshot)
                if (remaining <= 0L) {
                    endStudySessionFromOverlay(endedEarly = false)
                    break
                }

                // Re-enforce DND if manually disabled in Quick Settings during an active lock
                shieldController.ensureStudyDndEnforced(
                    callPolicy = snapshot.callAllowPolicy,
                    allowCalls = snapshot.allowCallsDuringLock,
                    allowMusic = snapshot.allowMusicDuringLock || snapshot.ambientNoiseEnabled
                )

                // Self-heal overlay window if detached while locked
                val currentRoot = overlayRootView
                if (currentRoot == null || !currentRoot.isAttachedToWindow) {
                    mountOverlayIfNeeded()
                } else if (!overlayUiState.value.isMinimizedForCall && tick % 2 == 0) {
                    applyImmersiveOverlayUi(currentRoot)
                }

                var graceRemainingSec = 0
                if (overlayUiState.value.isMinimizedForCall) {
                    val realCallActive = AntiBypassGuard.isRealPhoneCallActive(applicationContext)
                    if (realCallActive) {
                        callConfirmedActive = true
                        noCallStreakSeconds = 0
                    } else if (callConfirmedActive) {
                        noCallStreakSeconds += 1
                        if (noCallStreakSeconds >= AntiBypassGuard.POST_CALL_RESEAL_GRACE_SECONDS) {
                            callConfirmedActive = false
                            noCallStreakSeconds = 0
                            StudyVaultRuntimeBus.clearCallModeState()
                            StudyVaultRuntimeBus.setIncomingCallDetected(false)
                            switchOverlayWindowMode(minimizedForCall = false)
                            bringVaultActivityToFront(applicationContext)
                            showGuardAlert("Call ended — Study Vault auto-resealed.")
                        }
                    } else {
                        val graceRemMs = StudyVaultRuntimeBus.getCallModeGraceRemainingMillis()
                        graceRemainingSec = ((graceRemMs + 999L) / 1000L).toInt()
                        if (graceRemMs <= 0L) {
                            // User entered Call Mode and exited / didn't place a real call within 15s!
                            callConfirmedActive = false
                            noCallStreakSeconds = 0
                            StudyVaultRuntimeBus.clearCallModeState()
                            StudyVaultRuntimeBus.setIncomingCallDetected(false)
                            StudyVaultRuntimeBus.applyCallModeAbuseCooldown()
                            lockStateStore.incrementLeaveAttempts()
                            switchOverlayWindowMode(minimizedForCall = false)
                            bringVaultActivityToFront(applicationContext)
                            showGuardAlert("No active call detected — Vault auto-resealed (30s Call Mode cooldown).")
                        }
                    }
                } else {
                    callConfirmedActive = false
                    noCallStreakSeconds = 0
                }

                val cooldownSec = StudyVaultRuntimeBus.getCallModeCooldownRemainingSeconds()
                val jukeboxCooldownSec = StudyVaultRuntimeBus.getJukeboxCooldownRemainingSeconds()
                val refreshMod = if (snapshot.batterySaverEnabled) 2 else 3
                if (tick % refreshMod == 0) {
                    mediaController.refreshNowPlaying()
                    if (spotifyClient.isConnected()) {
                        syncOverlaySpotifyPlayback()
                    }
                } else if (!snapshot.batterySaverEnabled) {
                    val np = StudyVaultRuntimeBus.nowPlaying.value
                    if (np.isPlaying && np.durationMillis > 0L) {
                        StudyVaultRuntimeBus.updateNowPlaying(
                            np.copy(positionMillis = (np.positionMillis + 1_000L).coerceAtMost(np.durationMillis))
                        )
                    }
                }
                overlayUiState.update {
                    it.copy(
                        snapshot = snapshot,
                        remainingMillis = remaining,
                        mediaVolume = mediaController.getVolumeFraction(),
                        callModeGraceRemainingSec = graceRemainingSec,
                        callModeConfirmedActive = callConfirmedActive,
                        callModeCooldownSec = cooldownSec,
                        jukeboxCooldownSec = jukeboxCooldownSec
                    )
                }
                tick++
                val mustTickFast = overlayUiState.value.isMinimizedForCall || cooldownSec > 0 || jukeboxCooldownSec > 0
                val tickDelay = if (snapshot.batterySaverEnabled && !mustTickFast) {
                    remaining.coerceIn(1_000L, 5_000L)
                } else {
                    1_000L
                }
                delay(tickDelay)
            }
        }
    }

    private suspend fun syncOverlaySpotifyPlayback() {
        when (val res = spotifyClient.fetchPlaybackState()) {
            is SpotifyApiResult.Success -> {
                res.data?.let { StudyVaultRuntimeBus.updateNowPlaying(it) }
            }
            is SpotifyApiResult.Error -> {
                if (!spotifyClient.isConnected()) {
                    StudyVaultRuntimeBus.updateSpotifyRuntime(
                        connected = false,
                        playlists = emptyList(),
                        guardMode = spotifyClient.getGuardMode()
                    )
                }
            }
        }
    }

    private fun handleOverlayTogglePlayPause() {
        val shouldPlay = !StudyVaultRuntimeBus.nowPlaying.value.isPlaying
        serviceScope.launch {
            if (spotifyClient.isConnected()) {
                val res = spotifyClient.setPlayState(shouldPlay)
                if (res is SpotifyApiResult.Success) {
                    StudyVaultRuntimeBus.updateNowPlaying(
                        StudyVaultRuntimeBus.nowPlaying.value.copy(isPlaying = shouldPlay)
                    )
                    delay(320L)
                    syncOverlaySpotifyPlayback()
                    return@launch
                }
            }
            mediaController.togglePlayPause()
            delay(160L)
            mediaController.refreshNowPlaying()
        }
    }

    private fun handleOverlaySkip(next: Boolean) {
        serviceScope.launch {
            if (spotifyClient.isConnected()) {
                val res = if (next) spotifyClient.skipNext() else spotifyClient.skipPrevious()
                if (res is SpotifyApiResult.Success) {
                    delay(350L)
                    syncOverlaySpotifyPlayback()
                    return@launch
                }
            }
            if (next) mediaController.skipNext() else mediaController.skipPrevious()
            delay(200L)
            mediaController.refreshNowPlaying()
        }
    }

    private fun handleOverlaySeekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        StudyVaultRuntimeBus.updateNowPlaying(
            StudyVaultRuntimeBus.nowPlaying.value.copy(positionMillis = clamped)
        )
        serviceScope.launch {
            if (spotifyClient.isConnected()) {
                val res = spotifyClient.seekTo(clamped)
                if (res is SpotifyApiResult.Success) {
                    delay(300L)
                    syncOverlaySpotifyPlayback()
                    return@launch
                }
            }
            mediaController.seekTo(clamped)
        }
    }

    private fun handleOverlayToggleShuffle() {
        val current = StudyVaultRuntimeBus.nowPlaying.value
        val nextShuffle = !current.shuffleEnabled
        serviceScope.launch {
            if (spotifyClient.isConnected()) {
                when (val res = spotifyClient.setShuffle(nextShuffle)) {
                    is SpotifyApiResult.Success -> {
                        StudyVaultRuntimeBus.updateNowPlaying(current.copy(shuffleEnabled = nextShuffle))
                        return@launch
                    }
                    is SpotifyApiResult.Error -> {
                        if (!res.noActiveDevice) {
                            showGuardAlert(res.message)
                            return@launch
                        }
                    }
                }
            }
            mediaController.tryTriggerSystemCustomAction("shuffle")
            StudyVaultRuntimeBus.updateNowPlaying(current.copy(shuffleEnabled = nextShuffle))
        }
    }

    private fun handleOverlayCycleRepeat() {
        val current = StudyVaultRuntimeBus.nowPlaying.value
        val nextRepeat: RepeatMode = current.repeatMode.next()
        serviceScope.launch {
            if (spotifyClient.isConnected()) {
                when (val res = spotifyClient.setRepeat(nextRepeat)) {
                    is SpotifyApiResult.Success -> {
                        StudyVaultRuntimeBus.updateNowPlaying(current.copy(repeatMode = nextRepeat))
                        return@launch
                    }
                    is SpotifyApiResult.Error -> {
                        if (!res.noActiveDevice) {
                            showGuardAlert(res.message)
                            return@launch
                        }
                    }
                }
            }
            mediaController.tryTriggerSystemCustomAction("repeat")
            StudyVaultRuntimeBus.updateNowPlaying(current.copy(repeatMode = nextRepeat))
        }
    }

    private fun handleOverlaySearchSpotify(query: String) {
        val clean = query.trim()
        if (clean.length < 2) {
            overlayUiState.update {
                it.copy(isSpotifySearching = false, spotifySearchResults = SpotifySearchResults())
            }
            return
        }
        serviceScope.launch {
            overlayUiState.update { it.copy(isSpotifySearching = true) }
            when (val res = spotifyClient.searchTracksAndPlaylists(clean)) {
                is SpotifyApiResult.Success -> {
                    overlayUiState.update {
                        it.copy(isSpotifySearching = false, spotifySearchResults = res.data)
                    }
                }
                is SpotifyApiResult.Error -> {
                    overlayUiState.update { it.copy(isSpotifySearching = false) }
                    showGuardAlert(res.message)
                }
            }
        }
    }

    private fun handleOverlayPlaySpotifyUri(uri: String, label: String) {
        val cooldown = StudyVaultRuntimeBus.getJukeboxCooldownRemainingSeconds()
        if (cooldown > 0) {
            showGuardAlert("Focus Jukebox settling (${cooldown}s cooldown).")
            return
        }
        if (!StudyVaultRuntimeBus.consumeLockedJukeboxPick()) {
            showGuardAlert("Focus Guard: 3/3 session picks used. Shuffle, repeat & skip stay open.")
            return
        }
        overlayUiState.update {
            it.copy(jukeboxCooldownSec = StudyVaultRuntimeBus.getJukeboxCooldownRemainingSeconds())
        }
        serviceScope.launch {
            when (val res = spotifyClient.playUri(uri)) {
                is SpotifyApiResult.Success -> {
                    delay(380L)
                    syncOverlaySpotifyPlayback()
                }
                is SpotifyApiResult.Error -> {
                    showGuardAlert(res.message)
                }
            }
        }
    }

    private fun showGuardAlert(message: String) {
        guardAlertJob?.cancel()
        overlayUiState.update { it.copy(guardAlertMessage = message) }
        guardAlertJob = serviceScope.launch {
            delay(4_500L)
            overlayUiState.update { current ->
                if (current.guardAlertMessage == message) {
                    current.copy(guardAlertMessage = null)
                } else {
                    current
                }
            }
        }
    }

    private fun dialNumberFromOverlay(phoneNumber: String) {
        val state = overlayUiState.value
        val snapshot = state.snapshot
        val sanitized = phoneNumber.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
        if (sanitized.isBlank()) return

        val isEmergency = AntiBypassGuard.isEmergencyNumber(sanitized)
        if (!snapshot.allowCallsDuringLock && !isEmergency) {
            showGuardAlert("Calls are disabled for this session. Emergency 911/112 remains open.")
            return
        }

        if (snapshot.callAllowPolicy == CallAllowPolicy.WHITELIST_ONLY && !isEmergency) {
            val isWhitelisted = state.trustedContacts.any { contact ->
                contact.bypassEnabled && PhoneNumberMatcher.matchesNumber(sanitized, contact.phoneNumber)
            }
            if (!isWhitelisted) {
                showGuardAlert("Whitelist-Only mode: only whitelisted contacts and 911/112 can be dialed.")
                return
            }
        }

        val cooldown = StudyVaultRuntimeBus.getCallModeCooldownRemainingSeconds()
        if (cooldown > 0 && !isEmergency) {
            showGuardAlert("Call Mode cooling down (${cooldown}s) after unused exit. 911/112 always open.")
            return
        }

        val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$sanitized")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = runCatching {
            StudyVaultRuntimeBus.startPermittedCallGraceWindow()
            startActivity(dialIntent)
            true
        }.getOrElse {
            StudyVaultRuntimeBus.clearCallModeState()
            false
        }

        if (launched) {
            callConfirmedActive = false
            noCallStreakSeconds = 0
            overlayUiState.update {
                it.copy(
                    callModeGraceRemainingSec = (AntiBypassGuard.CALL_MODE_GRACE_MILLIS / 1000L).toInt(),
                    callModeConfirmedActive = false
                )
            }
            switchOverlayWindowMode(minimizedForCall = true)
        } else {
            showGuardAlert("No phone dialer app available on this device.")
        }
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
        isStoppingIntentionally = true
        tickerJob?.cancel()
        tickerJob = null
        overlayRootView?.let { view ->
            runCatching { windowManager.removeViewImmediate(view) }
        }
        overlayRootView = null
        lifecycleOwner?.onDestroy()
        lifecycleOwner = null
        StudyVaultRuntimeBus.setOverlayActive(false)
        StudyVaultRuntimeBus.setIncomingCallDetected(false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun buildOverlayNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            action = ACTION_RETURN_TO_VAULT
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pending = PendingIntent.getActivity(
            this,
            201,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_OVERLAY)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle("Monolith Lock Overlay Active")
            .setContentText("Sealed on top of all apps until your study session ends.")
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

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        if (isEndingSession || isStoppingIntentionally) return
        BootCompletedReceiver.scheduleLockResealAlarm(applicationContext, delayMillis = 1_500L)
        serviceScope.launch {
            val snapshot = lockStateStore.getSnapshot()
            if (AntiBypassGuard.remainingMillisStrict(applicationContext, snapshot) > 0L &&
                snapshot.overlayLockEnabled &&
                Settings.canDrawOverlays(applicationContext)
            ) {
                StudyLockService.start(
                    context = applicationContext,
                    endEpochMillis = snapshot.endEpochMillis,
                    intention = snapshot.intention
                )
                start(applicationContext)
                bringVaultActivityToFront(applicationContext)
            }
        }
    }

    override fun onDestroy() {
        val unexpectedDestroy = !isEndingSession && !isStoppingIntentionally && StudyVaultRuntimeBus.isLockActive.value
        super.onDestroy()
        if (escapeReceiverRegistered) {
            runCatching { unregisterReceiver(systemEscapeReceiver) }
            escapeReceiverRegistered = false
        }
        guardAlertJob?.cancel()
        overlayRootView?.let { runCatching { windowManager.removeViewImmediate(it) } }
        overlayRootView = null
        lifecycleOwner?.onDestroy()
        lifecycleOwner = null
        StudyVaultRuntimeBus.setOverlayActive(false)
        serviceScope.cancel()
        if (unexpectedDestroy) {
            BootCompletedReceiver.scheduleLockResealAlarm(applicationContext, delayMillis = 1_200L)
        }
    }

    companion object {
        private const val CHANNEL_OVERLAY = "monolith_overlay_lock"
        private const val NOTIFICATION_ID_OVERLAY = 4201
        private const val ACTION_CLOSE_SYSTEM_DIALOGS_LEGACY = "android.intent.action.CLOSE_SYSTEM_DIALOGS"

        const val ACTION_START = "me.preonic.monolith.action.OVERLAY_START"
        const val ACTION_STOP = "me.preonic.monolith.action.OVERLAY_STOP"
        const val ACTION_MINIMIZE_FOR_CALL = "me.preonic.monolith.action.OVERLAY_MINIMIZE_FOR_CALL"
        const val ACTION_RESTORE_FULL = "me.preonic.monolith.action.OVERLAY_RESTORE_FULL"
        const val ACTION_RETURN_TO_VAULT = "me.preonic.monolith.action.RETURN_TO_VAULT"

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

        fun bringVaultActivityToFront(context: Context) {
            val intent = Intent(context, MainActivity::class.java).apply {
                action = ACTION_RETURN_TO_VAULT
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            runCatching { context.startActivity(intent) }
        }
    }
}
