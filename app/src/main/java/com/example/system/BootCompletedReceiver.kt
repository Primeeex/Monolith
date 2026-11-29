package com.example.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.LockStateStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Prevents bypassing an active study lock by rebooting the phone.
 * Re-engages DND and restarts the active StudyLockService if the deadline has not passed.
 */
class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_LOCKED_BOOT_COMPLETED) {
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val store = LockStateStore(context.applicationContext)
                val snapshot = store.getSnapshot()
                if (snapshot.isStillActive()) {
                    val shield = FocusShieldController(context.applicationContext)
                    shield.enableStudyDnd(
                        callPolicy = snapshot.callAllowPolicy,
                        allowCalls = snapshot.allowCallsDuringLock,
                        allowMusic = snapshot.allowMusicDuringLock
                    )
                    StudyLockService.start(
                        context = context.applicationContext,
                        endEpochMillis = snapshot.endEpochMillis,
                        intention = snapshot.intention
                    )
                    if (snapshot.overlayLockEnabled && shield.canDrawOverlays()) {
                        StudyOverlayLockService.start(context.applicationContext)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
