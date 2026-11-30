package com.example.system

import android.content.Context
import android.media.AudioManager
import android.os.SystemClock
import android.provider.Settings
import com.example.data.ActiveLockSnapshot
import com.example.data.PhoneNumberMatcher

/**
 * Zero-permission anti-bypass utilities:
 * 1. Monotonic timer evaluation immune to System Date & Time clock tampering.
 * 2. Real phone-call state detection via AudioManager.mode + NotificationListener signals.
 * 3. Call Mode grace-window & anti-spam cooldown constants.
 */
object AntiBypassGuard {

    /** Maximum window to place a call after opening the dialer before the lock auto-reseals. */
    const val CALL_MODE_GRACE_MILLIS = 15_000L

    /** Cooldown applied to non-emergency Call Mode if the user exits without placing a real call. */
    const val CALL_MODE_ABUSE_COOLDOWN_MILLIS = 30_000L

    /** Consecutive seconds of no active call audio after a confirmed call ends before auto-resealing. */
    const val POST_CALL_RESEAL_GRACE_SECONDS = 2

    fun currentBootCount(context: Context): Int {
        return runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0)
        }.getOrDefault(0)
    }

    /**
     * Computes true remaining lock duration using the monotonic [SystemClock.elapsedRealtime]
     * deadline whenever on the same boot, preventing bypass via changing the phone's clock.
     */
    fun remainingMillisStrict(
        context: Context,
        snapshot: ActiveLockSnapshot,
        nowWallMillis: Long = System.currentTimeMillis(),
        nowRealtimeMillis: Long = SystemClock.elapsedRealtime()
    ): Long {
        if (!snapshot.isLocked) return 0L
        val bootNow = currentBootCount(context)
        return snapshot.remainingMillis(
            nowMillis = nowWallMillis,
            currentRealtimeMillis = nowRealtimeMillis,
            currentBootCount = bootNow
        )
    }

    /**
     * Detects whether the device is genuinely ringing or inside an active voice/VoIP call
     * without requiring READ_PHONE_STATE or READ_CALL_LOG.
     */
    fun isRealPhoneCallActive(context: Context): Boolean {
        if (StudyVaultRuntimeBus.incomingCallDetected.value) return true
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        val mode = runCatching { audioManager.mode }.getOrDefault(AudioManager.MODE_NORMAL)
        return mode == AudioManager.MODE_IN_CALL ||
            mode == AudioManager.MODE_RINGTONE ||
            mode == AudioManager.MODE_IN_COMMUNICATION
    }

    fun isEmergencyNumber(phoneNumber: String): Boolean {
        return PhoneNumberMatcher.isEmergencyNumber(phoneNumber)
    }
}
