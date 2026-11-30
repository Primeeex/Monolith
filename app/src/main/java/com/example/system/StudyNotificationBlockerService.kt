package com.example.system

import android.app.Notification
import android.app.Person
import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.data.CallAllowPolicy
import com.example.data.LockStateStore
import com.example.data.MonolithDatabase
import com.example.data.NowPlayingInfo
import com.example.data.PhoneNumberMatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Closes/dismisses distracting notifications while a study lock is active,
 * preserving incoming/ongoing calls and music controls, and feeding live
 * MediaSession track info into the Lock Vault.
 */
class StudyNotificationBlockerService : NotificationListenerService() {

    private val listenerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var mediaSessionManager: MediaSessionManager? = null
    private var trackedController: MediaController? = null

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            pushNowPlayingFrom(trackedController)
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            pushNowPlayingFrom(trackedController)
        }
    }

    private val activeSessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            attachPrimaryController(controllers.orEmpty())
        }

    override fun onListenerConnected() {
        super.onListenerConnected()
        StudyVaultRuntimeBus.sweepNotificationsAction = { sweepActiveDistractions() }

        mediaSessionManager = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
        val component = ComponentName(this, StudyNotificationBlockerService::class.java)
        runCatching {
            mediaSessionManager?.addOnActiveSessionsChangedListener(activeSessionsListener, component)
            val currentSessions = mediaSessionManager?.getActiveSessions(component).orEmpty()
            attachPrimaryController(currentSessions)
        }

        // Re-sync lock state, call policy, and Room whitelist if the process restarted while sealed
        listenerScope.launch {
            runCatching {
                val snapshot = LockStateStore(applicationContext).getSnapshot()
                StudyVaultRuntimeBus.updateCallBypassSettings(
                    allowCalls = snapshot.allowCallsDuringLock,
                    policy = snapshot.callAllowPolicy
                )
                val whitelist = MonolithDatabase.getInstance(applicationContext)
                    .trustedContactDao()
                    .getActiveWhitelistSnapshot()
                StudyVaultRuntimeBus.updateWhitelistedContacts(whitelist)
                if (AntiBypassGuard.remainingMillisStrict(applicationContext, snapshot) > 0L) {
                    StudyVaultRuntimeBus.setLockActive(true)
                }
            }
        }
        if (StudyVaultRuntimeBus.isLockActive.value) {
            sweepActiveDistractions()
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        StudyVaultRuntimeBus.sweepNotificationsAction = null
        detachMediaCallbacks()
    }

    override fun onDestroy() {
        super.onDestroy()
        StudyVaultRuntimeBus.sweepNotificationsAction = null
        detachMediaCallbacks()
        listenerScope.cancel()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn == null) return
        if (!StudyVaultRuntimeBus.isLockActive.value) return

        if (isCallNotification(sbn)) {
            handleIncomingCallNotification(sbn)
            return
        }

        if (shouldSuppressNotification(sbn)) {
            runCatching { cancelNotification(sbn.key) }
            val appLabel = resolveAppLabel(sbn.packageName)
            StudyVaultRuntimeBus.recordBlockedNotification(
                packageName = sbn.packageName,
                appLabel = appLabel,
                timestampMillis = sbn.postTime
            )
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        if (sbn == null) return
        if (isCallNotification(sbn)) {
            StudyVaultRuntimeBus.setIncomingCallDetected(false)
            if (StudyVaultRuntimeBus.isLockActive.value && StudyVaultRuntimeBus.isOverlayActive.value) {
                StudyOverlayLockService.restoreFullOverlay(applicationContext)
            }
        }
    }

    private fun handleIncomingCallNotification(sbn: StatusBarNotification) {
        val allowCalls = StudyVaultRuntimeBus.allowCallsDuringLock.value
        val policy = StudyVaultRuntimeBus.activeCallPolicy.value
        val signals = extractCallerSignals(sbn)
        val isEmergency = PhoneNumberMatcher.containsEmergencySignal(signals)

        if (!allowCalls && !isEmergency) {
            StudyVaultRuntimeBus.recordBlockedNotification(
                packageName = sbn.packageName,
                appLabel = "Phone Call (Muted)",
                timestampMillis = sbn.postTime
            )
            return
        }

        if (policy == CallAllowPolicy.WHITELIST_ONLY && !isEmergency) {
            val matched = PhoneNumberMatcher.findMatchingWhitelistedContact(
                callerSignals = signals,
                contacts = StudyVaultRuntimeBus.whitelistedContacts.value
            )
            if (matched != null) {
                StudyVaultRuntimeBus.setIncomingCallDetected(true)
                RewardFeedbackPlayer.playMicroWinPulse(applicationContext)
            } else {
                // Keep lock overlay sealed for non-whitelisted callers and log in digest
                StudyVaultRuntimeBus.recordBlockedNotification(
                    packageName = sbn.packageName,
                    appLabel = "Non-Whitelisted Call",
                    timestampMillis = sbn.postTime
                )
            }
            return
        }

        // For ALL_CALLS / STARRED_ONLY / REPEAT_CALLERS or emergency calls, let the call bypass the overlay
        StudyVaultRuntimeBus.setIncomingCallDetected(true)
    }

    private fun extractCallerSignals(sbn: StatusBarNotification): List<String> {
        val extras = sbn.notification?.extras ?: return emptyList()
        val signals = mutableListOf<String>()
        listOf(
            Notification.EXTRA_TITLE,
            Notification.EXTRA_TEXT,
            Notification.EXTRA_SUB_TEXT,
            Notification.EXTRA_BIG_TEXT
        ).forEach { key ->
            extras.getCharSequence(key)?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let {
                signals.add(it)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            @Suppress("DEPRECATION")
            val people = extras.getParcelableArrayList<Person>(Notification.EXTRA_PEOPLE_LIST)
            people?.forEach { person ->
                person.name?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { signals.add(it) }
                person.uri?.trim()?.takeIf { it.isNotEmpty() }?.let { signals.add(it) }
            }
        }
        return signals
    }

    private fun isCallNotification(sbn: StatusBarNotification): Boolean {
        val notification = sbn.notification ?: return false
        val category = notification.category
        val pkg = sbn.packageName
        val isOngoingOrLive = (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0 ||
            (notification.flags and Notification.FLAG_INSISTENT) != 0 ||
            notification.fullScreenIntent != null ||
            !sbn.isClearable
        if (!isOngoingOrLive) return false
        return category == Notification.CATEGORY_CALL ||
            pkg.contains("incallui", ignoreCase = true) ||
            (pkg.contains("dialer", ignoreCase = true) && notification.fullScreenIntent != null)
    }

    private fun sweepActiveDistractions() {
        if (!StudyVaultRuntimeBus.isLockActive.value) return
        val current = runCatching { activeNotifications }.getOrNull() ?: return
        for (sbn in current) {
            if (shouldSuppressNotification(sbn)) {
                runCatching { cancelNotification(sbn.key) }
                StudyVaultRuntimeBus.recordBlockedNotification(
                    packageName = sbn.packageName,
                    appLabel = resolveAppLabel(sbn.packageName),
                    timestampMillis = sbn.postTime
                )
            }
        }
    }

    private fun shouldSuppressNotification(sbn: StatusBarNotification): Boolean {
        val pkg = sbn.packageName
        if (pkg == packageName) return false

        val notification = sbn.notification ?: return false
        val category = notification.category

        // Never block calls, alarms, media transport controls, or core system telecom
        if (category == Notification.CATEGORY_CALL ||
            category == Notification.CATEGORY_ALARM ||
            category == Notification.CATEGORY_TRANSPORT ||
            category == Notification.CATEGORY_SYSTEM
        ) {
            return false
        }

        val isTelecomPackage = pkg.contains("dialer", ignoreCase = true) ||
            pkg.contains("telecom", ignoreCase = true) ||
            pkg.contains("incallui", ignoreCase = true) ||
            pkg == "android" ||
            pkg == "com.android.systemui"
        if (isTelecomPackage) return false

        // Keep active media session notifications intact so music controls continue working
        if (notification.extras?.containsKey(Notification.EXTRA_MEDIA_SESSION) == true) {
            return false
        }

        // Ignore non-clearable foreground system services
        if (!sbn.isClearable && (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) {
            return false
        }

        return true
    }

    private fun attachPrimaryController(controllers: List<MediaController>) {
        trackedController?.unregisterCallback(controllerCallback)
        val primary = controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers.firstOrNull()
        trackedController = primary
        primary?.registerCallback(controllerCallback)
        pushNowPlayingFrom(primary)
    }

    private fun detachMediaCallbacks() {
        runCatching { trackedController?.unregisterCallback(controllerCallback) }
        trackedController = null
        runCatching { mediaSessionManager?.removeOnActiveSessionsChangedListener(activeSessionsListener) }
    }

    private fun pushNowPlayingFrom(controller: MediaController?) {
        val previous = StudyVaultRuntimeBus.nowPlaying.value
        if (controller == null) {
            if (!previous.isSpotifyConnected) {
                StudyVaultRuntimeBus.updateNowPlaying(NowPlayingInfo())
            }
            return
        }
        val metadata = controller.metadata
        val state = controller.playbackState
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty()
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST).orEmpty()
        val album = metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM).orEmpty()
        val durationMs = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.coerceAtLeast(0L) ?: 0L
        val posMs = state?.position?.coerceAtLeast(0L) ?: 0L
        val sourceApp = resolveAppLabel(controller.packageName)
        val isPlaying = state?.state == PlaybackState.STATE_PLAYING ||
            state?.state == PlaybackState.STATE_BUFFERING

        StudyVaultRuntimeBus.updateNowPlaying(
            NowPlayingInfo(
                title = title.ifBlank { "Now Playing" },
                artist = artist.ifBlank { sourceApp },
                album = album,
                sourceApp = sourceApp,
                isPlaying = isPlaying,
                hasActiveSession = true,
                positionMillis = if (durationMs > 0L) posMs.coerceIn(0L, durationMs) else posMs,
                durationMillis = durationMs,
                shuffleEnabled = previous.shuffleEnabled,
                repeatMode = previous.repeatMode,
                isSpotifyConnected = previous.isSpotifyConnected,
                deviceName = previous.deviceName
            )
        )
    }

    private fun resolveAppLabel(pkg: String): String {
        return runCatching {
            val info = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() })
    }
}
