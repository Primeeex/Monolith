package com.example.system

import com.example.data.CallAllowPolicy
import com.example.data.CaughtNotificationItem
import com.example.data.NowPlayingInfo
import com.example.data.SessionSummaryDialogState
import com.example.data.TrustedContactEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicBoolean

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

    // Prevents legitimate permitted calls from being counted as focus break attempts.
    val isPermittedCallActive = AtomicBoolean(false)

    // Callback hook invoked when NotificationListenerService is connected to sweep existing distractions.
    @Volatile
    var sweepNotificationsAction: (() -> Unit)? = null

    fun setLockActive(active: Boolean) {
        _isLockActive.value = active
        _incomingCallDetected.value = false
        if (active) {
            sweepNotificationsAction?.invoke()
        }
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
