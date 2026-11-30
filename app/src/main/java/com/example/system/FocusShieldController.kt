package com.example.system

import android.Manifest
import android.app.ActivityManager
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.example.data.CallAllowPolicy
import com.example.data.ShieldPermissionsStatus

class FocusShieldController(private val context: Context) {

    private val notificationManager: NotificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private val activityManager: ActivityManager =
        context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager

    fun checkPermissionsStatus(): ShieldPermissionsStatus {
        val hasDnd = notificationManager.isNotificationPolicyAccessGranted
        val hasListener = isNotificationListenerEnabled()
        val hasOverlay = canDrawOverlays()
        val hasPostNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val isPinned = activityManager.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE

        return ShieldPermissionsStatus(
            hasDndAccess = hasDnd,
            hasNotificationListenerAccess = hasListener,
            hasOverlayPermission = hasOverlay,
            hasPostNotificationsPermission = hasPostNotif,
            isScreenPinned = isPinned
        )
    }

    fun canDrawOverlays(): Boolean {
        return Settings.canDrawOverlays(context)
    }

    fun isNotificationListenerEnabled(): Boolean {
        val enabledListeners = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        val expectedComponent = ComponentName(
            context,
            StudyNotificationBlockerService::class.java
        ).flattenToString()
        return enabledListeners.split(":").any {
            it.equals(expectedComponent, ignoreCase = true) ||
                it.contains(StudyNotificationBlockerService::class.java.simpleName)
        }
    }

    /**
     * Activates Study Do Not Disturb: suppresses visual & audible distractions
     * while selectively permitting Calls and Media according to the user's choices.
     * Returns the previous interruption filter so it can be restored upon unlock.
     */
    fun enableStudyDnd(
        callPolicy: CallAllowPolicy,
        allowCalls: Boolean = true,
        allowMusic: Boolean = true
    ): Int {
        if (!notificationManager.isNotificationPolicyAccessGranted) return -1
        return runCatching {
            val previousFilter = notificationManager.currentInterruptionFilter
            val priorityCategories = buildPriorityCategories(
                callPolicy = callPolicy,
                allowCalls = allowCalls,
                allowMusic = allowMusic
            )
            val callSenders = when (callPolicy) {
                CallAllowPolicy.WHITELIST_ONLY -> NotificationManager.Policy.PRIORITY_SENDERS_STARRED
                CallAllowPolicy.ALL_CALLS -> NotificationManager.Policy.PRIORITY_SENDERS_ANY
                CallAllowPolicy.STARRED_ONLY -> NotificationManager.Policy.PRIORITY_SENDERS_STARRED
                CallAllowPolicy.REPEAT_CALLERS -> NotificationManager.Policy.PRIORITY_SENDERS_STARRED
            }

            val suppressedVisualEffects = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                NotificationManager.Policy.SUPPRESSED_EFFECT_PEEK or
                    NotificationManager.Policy.SUPPRESSED_EFFECT_LIGHTS or
                    NotificationManager.Policy.SUPPRESSED_EFFECT_BADGE or
                    NotificationManager.Policy.SUPPRESSED_EFFECT_STATUS_BAR or
                    NotificationManager.Policy.SUPPRESSED_EFFECT_AMBIENT or
                    NotificationManager.Policy.SUPPRESSED_EFFECT_NOTIFICATION_LIST
            } else {
                NotificationManager.Policy.SUPPRESSED_EFFECT_SCREEN_ON or
                    NotificationManager.Policy.SUPPRESSED_EFFECT_SCREEN_OFF
            }

            val policy = NotificationManager.Policy(
                priorityCategories,
                callSenders,
                NotificationManager.Policy.PRIORITY_SENDERS_STARRED,
                suppressedVisualEffects
            )
            notificationManager.notificationPolicy = policy
            notificationManager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            previousFilter
        }.getOrDefault(-1)
    }

    private fun buildPriorityCategories(
        callPolicy: CallAllowPolicy,
        allowCalls: Boolean,
        allowMusic: Boolean
    ): Int {
        var categories = 0
        if (allowCalls) {
            categories = categories or NotificationManager.Policy.PRIORITY_CATEGORY_REPEAT_CALLERS
            if (callPolicy != CallAllowPolicy.REPEAT_CALLERS) {
                categories = categories or NotificationManager.Policy.PRIORITY_CATEGORY_CALLS
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            categories = categories or NotificationManager.Policy.PRIORITY_CATEGORY_ALARMS
            if (allowMusic) {
                categories = categories or NotificationManager.Policy.PRIORITY_CATEGORY_MEDIA
            }
        }
        return categories
    }

    fun restoreDnd(previousFilter: Int) {
        if (!notificationManager.isNotificationPolicyAccessGranted) return
        runCatching {
            val targetFilter = if (previousFilter in listOf(
                    NotificationManager.INTERRUPTION_FILTER_ALL,
                    NotificationManager.INTERRUPTION_FILTER_PRIORITY,
                    NotificationManager.INTERRUPTION_FILTER_ALARMS,
                    NotificationManager.INTERRUPTION_FILTER_NONE
                )
            ) {
                previousFilter
            } else {
                NotificationManager.INTERRUPTION_FILTER_ALL
            }
            notificationManager.setInterruptionFilter(targetFilter)
        }
    }

    fun openDndSettings() {
        val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openNotificationListenerSettings() {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openOverlayPermissionSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    /**
     * Launches the native Phone Dialer pre-filled with [phoneNumber].
     * Zero dangerous call permissions required; starts a strict 15-second Call Mode
     * grace window so exiting the dialer without placing a real call auto-reseals the lock.
     */
    fun dialNumber(phoneNumber: String): Boolean {
        val sanitized = phoneNumber.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
        if (sanitized.isBlank()) return false
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$sanitized")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            StudyVaultRuntimeBus.startPermittedCallGraceWindow()
            context.startActivity(intent)
            true
        }.getOrElse {
            StudyVaultRuntimeBus.clearCallModeState()
            false
        }
    }
}
