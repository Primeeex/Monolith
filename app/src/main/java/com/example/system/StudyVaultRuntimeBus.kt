package com.example.system

import android.os.SystemClock
import com.example.data.CallAllowPolicy
import com.example.data.CaughtNotificationItem
import com.example.data.NowPlayingInfo
import com.example.data.SessionSummaryDialogState
import com.example.data.SpotifyDistractionGuardMode
import com.example.data.SpotifyPlaylistItem
import com.example.data.TrustedContactEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

object StudyVaultRuntimeBus {

    private val _isLockActive = MutableStateFlow(false)
    val isLockActive: StateFlow<Boolean> = _isLockActive.asStateFlow()

    private val _caughtNotifications = MutableStateFlow<List<CaughtNotificationItem>>(emptyList())
    val caughtNotifications: StateFlow<List<CaughtNotificationItem>> = _caughtNotifications.asStateFlow()

    private val _totalBlockedCount = MutableStateFlow(0)
    val totalBlockedCount: StateFlow<Int> = _totalBlockedCount.asStateFlow()

    private val _nowPlaying = MutableStateFlow(NowPlayingInfo())
    val nowPlaying: StateFlow<NowPlayingInfo> = _nowPlaying.asStateFlow()

    private val _isOverlayActive = MutableStateFlow(false)
    val isOverlayActive: StateFlow<Boolean> = _isOverlayActive.asStateFlow()

    private val _incomingCallDetected = MutableStateFlow(false)
    val incomingCallDetected: StateFlow<Boolean> = _incomingCallDetected.asStateFlow()

    private val _pendingSessionSummary = MutableStateFlow<SessionSummaryDialogState?>(null)
    val pendingSessionSummary: StateFlow<SessionSummaryDialogState?> = _pendingSessionSummary.asStateFlow()

    private val _whitelistedContacts = MutableStateFlow<List<TrustedContactEntity>>(emptyList())
    val whitelistedContacts: StateFlow<List<TrustedContactEntity>> = _whitelistedContacts.asStateFlow()

    private val _activeCallPolicy = MutableStateFlow(CallAllowPolicy.ALL_CALLS)
    val activeCallPolicy: StateFlow<CallAllowPolicy> = _activeCallPolicy.asStateFlow()

    private val _allowCallsDuringLock = MutableStateFlow(true)
    val allowCallsDuringLock: StateFlow<Boolean> = _allowCallsDuringLock.asStateFlow()

    private val _spotifyConnected = MutableStateFlow(false)
    val spotifyConnected: StateFlow<Boolean> = _spotifyConnected.asStateFlow()

    private val _spotifyPlaylists = MutableStateFlow<List<SpotifyPlaylistItem>>(emptyList())
    val spotifyPlaylists: StateFlow<List<SpotifyPlaylistItem>> = _spotifyPlaylists.asStateFlow()

    private val _spotifyGuardMode = MutableStateFlow(SpotifyDistractionGuardMode.GUIDED_SEARCH)
    val spotifyGuardMode: StateFlow<SpotifyDistractionGuardMode> = _spotifyGuardMode.asStateFlow()

    private val _jukeboxPicksRemaining = MutableStateFlow(MAX_LOCKED_JUKEBOX_PICKS)
    val jukeboxPicksRemaining: StateFlow<Int> = _jukeboxPicksRemaining.asStateFlow()

    private val jukeboxCooldownEndRealtimeMillis = AtomicLong(0L)

    // Prevents legitimate permitted calls from being counted as focus break attempts,
    // strictly bounded by [callModeGraceDeadlineRealtimeMillis] unless a real call is active.
    val isPermittedCallActive = AtomicBoolean(false)

    private val callModeGraceDeadlineRealtimeMillis = AtomicLong(0L)
    private val callModeCooldownEndRealtimeMillis = AtomicLong(0L)

    // Persistent Friction Guard wrong-answer cooldown (cannot be bypassed by dismissing/reopening dialog)
    private val frictionCooldownEndRealtimeMillis = AtomicLong(0L)
    private val frictionWrongAttempts = AtomicInteger(0)

    // Callback hook invoked when NotificationListenerService is connected to sweep existing distractions.
    @Volatile
    var sweepNotificationsAction: (() -> Unit)? = null

    fun setLockActive(active: Boolean) {
        val wasActive = _isLockActive.value
        _isLockActive.value = active
        _incomingCallDetected.value = false
        if (active) {
            if (!wasActive) {
                resetJukeboxSessionBudget()
            }
            sweepNotificationsAction?.invoke()
        } else {
            clearCallModeState()
            resetFrictionCooldown()
            resetJukeboxSessionBudget()
        }
    }

    fun updateSpotifyRuntime(
        connected: Boolean,
        playlists: List<SpotifyPlaylistItem>,
        guardMode: SpotifyDistractionGuardMode
    ) {
        _spotifyConnected.value = connected
        _spotifyPlaylists.value = playlists
        _spotifyGuardMode.value = guardMode
    }

    fun resetJukeboxSessionBudget() {
        _jukeboxPicksRemaining.value = MAX_LOCKED_JUKEBOX_PICKS
        jukeboxCooldownEndRealtimeMillis.set(0L)
    }

    fun getJukeboxCooldownRemainingSeconds(nowRealtimeMillis: Long = SystemClock.elapsedRealtime()): Int {
        val end = jukeboxCooldownEndRealtimeMillis.get()
        val rem = (end - nowRealtimeMillis).coerceAtLeast(0L)
        return ((rem + 999L) / 1000L).toInt()
    }

    /**
     * Consumes one intentional Focus Jukebox pick during a lock session and triggers a 10s
     * settle cooldown so music browsing never turns into procrastination.
     */
    fun consumeLockedJukeboxPick(): Boolean {
        if (!_isLockActive.value) return true
        if (getJukeboxCooldownRemainingSeconds() > 0) return false
        val remaining = _jukeboxPicksRemaining.value
        if (remaining <= 0) return false
        _jukeboxPicksRemaining.value = remaining - 1
        jukeboxCooldownEndRealtimeMillis.set(SystemClock.elapsedRealtime() + JUKEBOX_SETTLE_COOLDOWN_MS)
        return true
    }

    const val MAX_LOCKED_JUKEBOX_PICKS = 3
    private const val JUKEBOX_SETTLE_COOLDOWN_MS = 10_000L

    fun startPermittedCallGraceWindow(durationMillis: Long = AntiBypassGuard.CALL_MODE_GRACE_MILLIS) {
        isPermittedCallActive.set(true)
        callModeGraceDeadlineRealtimeMillis.set(SystemClock.elapsedRealtime() + durationMillis)
    }

    fun getCallModeGraceRemainingMillis(nowRealtimeMillis: Long = SystemClock.elapsedRealtime()): Long {
        val deadline = callModeGraceDeadlineRealtimeMillis.get()
        if (deadline <= 0L) return 0L
        return (deadline - nowRealtimeMillis).coerceAtLeast(0L)
    }

    fun hasCallModeGraceExpired(nowRealtimeMillis: Long = SystemClock.elapsedRealtime()): Boolean {
        val deadline = callModeGraceDeadlineRealtimeMillis.get()
        return deadline > 0L && nowRealtimeMillis >= deadline
    }

    fun clearCallModeState() {
        isPermittedCallActive.set(false)
        callModeGraceDeadlineRealtimeMillis.set(0L)
    }

    fun applyCallModeAbuseCooldown(durationMillis: Long = AntiBypassGuard.CALL_MODE_ABUSE_COOLDOWN_MILLIS) {
        callModeCooldownEndRealtimeMillis.set(SystemClock.elapsedRealtime() + durationMillis)
    }

    fun getCallModeCooldownRemainingSeconds(nowRealtimeMillis: Long = SystemClock.elapsedRealtime()): Int {
        val end = callModeCooldownEndRealtimeMillis.get()
        val rem = (end - nowRealtimeMillis).coerceAtLeast(0L)
        return ((rem + 999L) / 1000L).toInt()
    }

    fun recordFrictionWrongAnswer(): Int {
        val mistakes = frictionWrongAttempts.incrementAndGet()
        // Escalating penalty: 8s, 12s, 16s... capped at 30s so rapid guessing or reopening cannot bypass
        val penaltySec = (8 + (mistakes - 1) * 4).coerceAtMost(30)
        frictionCooldownEndRealtimeMillis.set(SystemClock.elapsedRealtime() + penaltySec * 1000L)
        return penaltySec
    }

    fun getFrictionCooldownRemainingSeconds(nowRealtimeMillis: Long = SystemClock.elapsedRealtime()): Int {
        val end = frictionCooldownEndRealtimeMillis.get()
        val rem = (end - nowRealtimeMillis).coerceAtLeast(0L)
        return ((rem + 999L) / 1000L).toInt()
    }

    fun resetFrictionCooldown() {
        frictionCooldownEndRealtimeMillis.set(0L)
        frictionWrongAttempts.set(0)
    }

    fun updateWhitelistedContacts(contacts: List<TrustedContactEntity>) {
        _whitelistedContacts.value = contacts
    }

    fun updateCallBypassSettings(allowCalls: Boolean, policy: CallAllowPolicy) {
        _allowCallsDuringLock.value = allowCalls
        _activeCallPolicy.value = policy
    }

    fun postPendingSessionSummary(summary: SessionSummaryDialogState) {
        _pendingSessionSummary.value = summary
    }

    fun clearPendingSessionSummary() {
        _pendingSessionSummary.value = null
    }

    fun resetCaughtNotifications() {
        _caughtNotifications.value = emptyList()
        _totalBlockedCount.value = 0
    }

    fun recordBlockedNotification(packageName: String, appLabel: String, timestampMillis: Long) {
        _totalBlockedCount.update { it + 1 }
        _caughtNotifications.update { existing ->
            val index = existing.indexOfFirst { it.packageName == packageName }
            if (index >= 0) {
                existing.toMutableList().apply {
                    val prev = this[index]
                    this[index] = prev.copy(
                        count = prev.count + 1,
                        lastTimestampMillis = timestampMillis
                    )
                }.sortedByDescending { it.count }
            } else {
                (existing + CaughtNotificationItem(
                    packageName = packageName,
                    appLabel = appLabel,
                    count = 1,
                    lastTimestampMillis = timestampMillis
                )).sortedByDescending { it.count }
            }
        }
    }

    fun updateNowPlaying(info: NowPlayingInfo) {
        _nowPlaying.value = info
    }

    fun setOverlayActive(active: Boolean) {
        _isOverlayActive.value = active
    }

    fun setIncomingCallDetected(active: Boolean) {
        _incomingCallDetected.value = active
    }
}
