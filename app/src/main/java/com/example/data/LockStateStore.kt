package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.Calendar
import java.util.Locale

private val Context.monolithDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "monolith_lock_vault_prefs"
)

class LockStateStore(private val context: Context) {

    private object Keys {
        val IS_LOCKED = booleanPreferencesKey("is_locked")
        val START_EPOCH = longPreferencesKey("lock_start_epoch")
        val END_EPOCH = longPreferencesKey("lock_end_epoch")
        val PLANNED_MINUTES = intPreferencesKey("planned_minutes")
        val BREAK_MINUTES = intPreferencesKey("break_minutes")
        val INTENTION = stringPreferencesKey("intention")
        val TASKS_SERIALIZED = stringPreferencesKey("tasks_serialized")
        val STRICTNESS_MODE = stringPreferencesKey("strictness_mode")
        val PARTNER_PIN_HASH = stringPreferencesKey("partner_pin_hash")
        val NO_EMERGENCY_END = booleanPreferencesKey("no_emergency_end")
        val ALLOW_MUSIC_DURING_LOCK = booleanPreferencesKey("allow_music_during_lock")
        val ALLOW_CALLS_DURING_LOCK = booleanPreferencesKey("allow_calls_during_lock")
        val OVERLAY_LOCK_ENABLED = booleanPreferencesKey("overlay_lock_enabled")
        val PIN_SCREEN_ENABLED = booleanPreferencesKey("pin_screen_enabled")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val CALL_ALLOW_POLICY = stringPreferencesKey("call_allow_policy")
        val LEAVE_ATTEMPTS = intPreferencesKey("leave_attempts")
        val PREVIOUS_DND_FILTER = intPreferencesKey("previous_dnd_filter")
        val AMBIENT_NOISE_ENABLED = booleanPreferencesKey("ambient_noise_enabled")
        val SELECTED_SOUNDSCAPE = stringPreferencesKey("selected_soundscape")
        val AMBIENT_NOISE_VOLUME = floatPreferencesKey("ambient_noise_volume")
        val DAILY_TARGET_MINUTES = intPreferencesKey("daily_target_minutes")
        val REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        val REMINDER_START_HOUR = intPreferencesKey("reminder_start_hour")
        val REMINDER_START_MINUTE = intPreferencesKey("reminder_start_minute")
        val REMINDER_END_HOUR = intPreferencesKey("reminder_end_hour")
        val REMINDER_END_MINUTE = intPreferencesKey("reminder_end_minute")
        val REMINDER_INTERVAL_MINUTES = intPreferencesKey("reminder_interval_minutes")
        val REMINDER_ACTIVE_DAYS_MASK = intPreferencesKey("reminder_active_days_mask")
        val LAST_SESSION_STARTED_DATE = stringPreferencesKey("last_session_started_date")
        val BONUS_FOCUS_XP = intPreferencesKey("bonus_focus_xp")
        val FOCUS_QUOTE_TEXT = stringPreferencesKey("focus_quote_text")
        val FOCUS_QUOTE_AUTHOR = stringPreferencesKey("focus_quote_author")
        val FOCUS_QUOTE_TAG = stringPreferencesKey("focus_quote_tag")
        val CUSTOM_THEME_ENABLED = booleanPreferencesKey("custom_theme_enabled")
        val CUSTOM_THEME_PRIMARY = intPreferencesKey("custom_theme_primary")
        val CUSTOM_THEME_SECONDARY = intPreferencesKey("custom_theme_secondary")
        val CUSTOM_THEME_CANVAS = intPreferencesKey("custom_theme_canvas")
        val BATTERY_SAVER_ENABLED = booleanPreferencesKey("battery_saver_enabled")
        val MONOTONIC_END_REALTIME = longPreferencesKey("monotonic_end_realtime")
        val LOCK_BOOT_COUNT = intPreferencesKey("lock_boot_count")
    }

    val snapshotFlow: Flow<ActiveLockSnapshot> = context.monolithDataStore.data.map { prefs ->
        mapPreferences(prefs)
    }

    suspend fun getSnapshot(): ActiveLockSnapshot {
        return mapPreferences(context.monolithDataStore.data.first())
    }

    private fun mapPreferences(prefs: Preferences): ActiveLockSnapshot {
        val mode = prefs[Keys.STRICTNESS_MODE]?.let {
            runCatching { StrictnessMode.valueOf(it) }.getOrNull()
        } ?: StrictnessMode.IRONCLAD

        val callPolicy = prefs[Keys.CALL_ALLOW_POLICY]?.let {
            runCatching { CallAllowPolicy.valueOf(it) }.getOrNull()
        } ?: CallAllowPolicy.ALL_CALLS

        val soundscape = prefs[Keys.SELECTED_SOUNDSCAPE]?.let {
            runCatching { SoundscapeType.valueOf(it) }.getOrNull()
        } ?: SoundscapeType.RAIN

        return ActiveLockSnapshot(
            isLocked = prefs[Keys.IS_LOCKED] ?: false,
            startEpochMillis = prefs[Keys.START_EPOCH] ?: 0L,
            endEpochMillis = prefs[Keys.END_EPOCH] ?: 0L,
            plannedMinutes = prefs[Keys.PLANNED_MINUTES] ?: 25,
            breakMinutes = prefs[Keys.BREAK_MINUTES] ?: 5,
            intention = prefs[Keys.INTENTION] ?: "",
            tasks = deserializeTasks(prefs[Keys.TASKS_SERIALIZED].orEmpty()),
            strictnessMode = mode,
            partnerPinHash = prefs[Keys.PARTNER_PIN_HASH] ?: "",
            noEmergencyEnd = prefs[Keys.NO_EMERGENCY_END] ?: false,
            allowMusicDuringLock = prefs[Keys.ALLOW_MUSIC_DURING_LOCK] ?: true,
            allowCallsDuringLock = prefs[Keys.ALLOW_CALLS_DURING_LOCK] ?: true,
            overlayLockEnabled = prefs[Keys.OVERLAY_LOCK_ENABLED] ?: true,
            pinScreenEnabled = prefs[Keys.PIN_SCREEN_ENABLED] ?: true,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
            callAllowPolicy = callPolicy,
            leaveAttempts = prefs[Keys.LEAVE_ATTEMPTS] ?: 0,
            previousInterruptionFilter = prefs[Keys.PREVIOUS_DND_FILTER] ?: -1,
            ambientNoiseEnabled = prefs[Keys.AMBIENT_NOISE_ENABLED] ?: false,
            selectedSoundscape = if (soundscape == SoundscapeType.OFF) SoundscapeType.RAIN else soundscape,
            ambientNoiseVolume = (prefs[Keys.AMBIENT_NOISE_VOLUME] ?: 0.55f).coerceIn(0.05f, 1f),
            dailyTargetMinutes = (prefs[Keys.DAILY_TARGET_MINUTES] ?: 120).coerceIn(15, 720),
            reminderSchedule = StudyReminderSchedule(
                enabled = prefs[Keys.REMINDER_ENABLED] ?: false,
                startHour = (prefs[Keys.REMINDER_START_HOUR] ?: 9).coerceIn(0, 23),
                startMinute = (prefs[Keys.REMINDER_START_MINUTE] ?: 0).coerceIn(0, 59),
                endHour = (prefs[Keys.REMINDER_END_HOUR] ?: 21).coerceIn(0, 23),
                endMinute = (prefs[Keys.REMINDER_END_MINUTE] ?: 0).coerceIn(0, 59),
                intervalMinutes = (prefs[Keys.REMINDER_INTERVAL_MINUTES] ?: 120).coerceIn(0, 480),
                activeDaysMask = (prefs[Keys.REMINDER_ACTIVE_DAYS_MASK] ?: 0b1111111).let {
                    if (it == 0) 0b1111111 else it
                },
                lastSessionStartedDateKey = prefs[Keys.LAST_SESSION_STARTED_DATE] ?: ""
            ),
            bonusFocusXp = (prefs[Keys.BONUS_FOCUS_XP] ?: 0).coerceAtLeast(0),
            focusQuoteText = prefs[Keys.FOCUS_QUOTE_TEXT] ?: "",
            focusQuoteAuthor = prefs[Keys.FOCUS_QUOTE_AUTHOR] ?: "",
            focusQuoteTag = prefs[Keys.FOCUS_QUOTE_TAG] ?: "",
            customTheme = CustomThemeConfig(
                enabled = prefs[Keys.CUSTOM_THEME_ENABLED] ?: false,
                primaryColorArgb = prefs[Keys.CUSTOM_THEME_PRIMARY] ?: 0xFFF0A830.toInt(),
                secondaryColorArgb = prefs[Keys.CUSTOM_THEME_SECONDARY] ?: 0xFF38C69A.toInt(),
                canvasColorArgb = prefs[Keys.CUSTOM_THEME_CANVAS] ?: 0xFF0B0E11.toInt()
            ),
            batterySaverEnabled = prefs[Keys.BATTERY_SAVER_ENABLED] ?: false,
            monotonicEndRealtimeMillis = prefs[Keys.MONOTONIC_END_REALTIME] ?: 0L,
            lockBootCount = prefs[Keys.LOCK_BOOT_COUNT] ?: -1
        )
    }

    suspend fun saveActiveLock(
        startEpochMillis: Long,
        endEpochMillis: Long,
        plannedMinutes: Int,
        breakMinutes: Int,
        intention: String,
        tasks: List<StudyTask>,
        strictnessMode: StrictnessMode,
        partnerPinHash: String,
        noEmergencyEnd: Boolean,
        allowMusicDuringLock: Boolean,
        allowCallsDuringLock: Boolean,
        ambientNoiseEnabled: Boolean,
        selectedSoundscape: SoundscapeType,
        ambientNoiseVolume: Float,
        previousInterruptionFilter: Int,
        focusQuote: StudyQuote,
        monotonicEndRealtimeMillis: Long,
        lockBootCount: Int
    ) {
        context.monolithDataStore.edit { prefs ->
            prefs[Keys.IS_LOCKED] = true
            prefs[Keys.START_EPOCH] = startEpochMillis
            prefs[Keys.END_EPOCH] = endEpochMillis
            prefs[Keys.MONOTONIC_END_REALTIME] = monotonicEndRealtimeMillis
            prefs[Keys.LOCK_BOOT_COUNT] = lockBootCount
            prefs[Keys.PLANNED_MINUTES] = plannedMinutes
            prefs[Keys.BREAK_MINUTES] = breakMinutes
            prefs[Keys.INTENTION] = intention
            prefs[Keys.TASKS_SERIALIZED] = serializeTasks(tasks)
            prefs[Keys.STRICTNESS_MODE] = strictnessMode.name
            prefs[Keys.PARTNER_PIN_HASH] = partnerPinHash
            prefs[Keys.NO_EMERGENCY_END] = noEmergencyEnd
            prefs[Keys.ALLOW_MUSIC_DURING_LOCK] = allowMusicDuringLock
            prefs[Keys.ALLOW_CALLS_DURING_LOCK] = allowCallsDuringLock
            prefs[Keys.AMBIENT_NOISE_ENABLED] = ambientNoiseEnabled
            prefs[Keys.SELECTED_SOUNDSCAPE] = selectedSoundscape.name
            prefs[Keys.AMBIENT_NOISE_VOLUME] = ambientNoiseVolume.coerceIn(0.05f, 1f)
            prefs[Keys.LEAVE_ATTEMPTS] = 0
            prefs[Keys.PREVIOUS_DND_FILTER] = previousInterruptionFilter
            prefs[Keys.LAST_SESSION_STARTED_DATE] = dateKeyFor(startEpochMillis)
            prefs[Keys.FOCUS_QUOTE_TEXT] = focusQuote.text
            prefs[Keys.FOCUS_QUOTE_AUTHOR] = focusQuote.author
            prefs[Keys.FOCUS_QUOTE_TAG] = focusQuote.tag
        }
    }

    suspend fun resyncLockDeadlines(
        endEpochMillis: Long,
        monotonicEndRealtimeMillis: Long,
        lockBootCount: Int
    ) {
        context.monolithDataStore.edit { prefs ->
            if (prefs[Keys.IS_LOCKED] == true) {
                prefs[Keys.END_EPOCH] = endEpochMillis
                prefs[Keys.MONOTONIC_END_REALTIME] = monotonicEndRealtimeMillis
                prefs[Keys.LOCK_BOOT_COUNT] = lockBootCount
            }
        }
    }

    suspend fun clearActiveLock() {
        context.monolithDataStore.edit { prefs ->
            prefs[Keys.IS_LOCKED] = false
            prefs[Keys.START_EPOCH] = 0L
            prefs[Keys.END_EPOCH] = 0L
            prefs[Keys.MONOTONIC_END_REALTIME] = 0L
            prefs[Keys.LOCK_BOOT_COUNT] = -1
            prefs[Keys.PARTNER_PIN_HASH] = ""
            prefs[Keys.LEAVE_ATTEMPTS] = 0
            prefs[Keys.PREVIOUS_DND_FILTER] = -1
        }
    }

    suspend fun updateTasks(tasks: List<StudyTask>) {
        context.monolithDataStore.edit { prefs ->
            prefs[Keys.TASKS_SERIALIZED] = serializeTasks(tasks)
        }
    }

    suspend fun incrementLeaveAttempts() {
        context.monolithDataStore.edit { prefs ->
            val current = prefs[Keys.LEAVE_ATTEMPTS] ?: 0
            prefs[Keys.LEAVE_ATTEMPTS] = current + 1
        }
    }

    suspend fun updatePreferences(
        noEmergencyEnd: Boolean? = null,
        allowMusicDuringLock: Boolean? = null,
        allowCallsDuringLock: Boolean? = null,
        overlayLockEnabled: Boolean? = null,
        pinScreenEnabled: Boolean? = null,
        keepScreenOn: Boolean? = null,
        callAllowPolicy: CallAllowPolicy? = null,
        strictnessMode: StrictnessMode? = null,
        ambientNoiseEnabled: Boolean? = null,
        selectedSoundscape: SoundscapeType? = null,
        ambientNoiseVolume: Float? = null,
        dailyTargetMinutes: Int? = null,
        batterySaverEnabled: Boolean? = null
    ) {
        context.monolithDataStore.edit { prefs ->
            noEmergencyEnd?.let { prefs[Keys.NO_EMERGENCY_END] = it }
            allowMusicDuringLock?.let { prefs[Keys.ALLOW_MUSIC_DURING_LOCK] = it }
            allowCallsDuringLock?.let { prefs[Keys.ALLOW_CALLS_DURING_LOCK] = it }
            overlayLockEnabled?.let { prefs[Keys.OVERLAY_LOCK_ENABLED] = it }
            pinScreenEnabled?.let { prefs[Keys.PIN_SCREEN_ENABLED] = it }
            keepScreenOn?.let { prefs[Keys.KEEP_SCREEN_ON] = it }
            callAllowPolicy?.let { prefs[Keys.CALL_ALLOW_POLICY] = it.name }
            strictnessMode?.let { prefs[Keys.STRICTNESS_MODE] = it.name }
            ambientNoiseEnabled?.let { prefs[Keys.AMBIENT_NOISE_ENABLED] = it }
            selectedSoundscape?.let { prefs[Keys.SELECTED_SOUNDSCAPE] = it.name }
            ambientNoiseVolume?.let { prefs[Keys.AMBIENT_NOISE_VOLUME] = it.coerceIn(0.05f, 1f) }
            dailyTargetMinutes?.let { prefs[Keys.DAILY_TARGET_MINUTES] = it.coerceIn(15, 720) }
            batterySaverEnabled?.let { prefs[Keys.BATTERY_SAVER_ENABLED] = it }
        }
    }

    suspend fun updateReminderSchedule(schedule: StudyReminderSchedule) {
        context.monolithDataStore.edit { prefs ->
            prefs[Keys.REMINDER_ENABLED] = schedule.enabled
            prefs[Keys.REMINDER_START_HOUR] = schedule.startHour.coerceIn(0, 23)
            prefs[Keys.REMINDER_START_MINUTE] = schedule.startMinute.coerceIn(0, 59)
            prefs[Keys.REMINDER_END_HOUR] = schedule.endHour.coerceIn(0, 23)
            prefs[Keys.REMINDER_END_MINUTE] = schedule.endMinute.coerceIn(0, 59)
            prefs[Keys.REMINDER_INTERVAL_MINUTES] = schedule.intervalMinutes.coerceIn(0, 480)
            prefs[Keys.REMINDER_ACTIVE_DAYS_MASK] =
                if (schedule.activeDaysMask == 0) 0b1111111 else schedule.activeDaysMask
        }
    }

    suspend fun addBonusFocusXp(delta: Int) {
        if (delta <= 0) return
        context.monolithDataStore.edit { prefs ->
            val current = (prefs[Keys.BONUS_FOCUS_XP] ?: 0).coerceAtLeast(0)
            prefs[Keys.BONUS_FOCUS_XP] = current + delta
        }
    }

    suspend fun updateFocusQuote(quote: StudyQuote) {
        context.monolithDataStore.edit { prefs ->
            prefs[Keys.FOCUS_QUOTE_TEXT] = quote.text
            prefs[Keys.FOCUS_QUOTE_AUTHOR] = quote.author
            prefs[Keys.FOCUS_QUOTE_TAG] = quote.tag
        }
    }

    suspend fun updateCustomTheme(config: CustomThemeConfig) {
        context.monolithDataStore.edit { prefs ->
            prefs[Keys.CUSTOM_THEME_ENABLED] = config.enabled
            prefs[Keys.CUSTOM_THEME_PRIMARY] = config.primaryColorArgb
            prefs[Keys.CUSTOM_THEME_SECONDARY] = config.secondaryColorArgb
            prefs[Keys.CUSTOM_THEME_CANVAS] = config.canvasColorArgb
        }
    }

    companion object {
        fun dateKeyFor(epochMillis: Long = System.currentTimeMillis()): String {
            val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
            return String.format(
                Locale.US,
                "%04d-%02d-%02d",
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH)
            )
        }
    }

    private fun serializeTasks(tasks: List<StudyTask>): String {
        return tasks.joinToString("\n") { task ->
            val cleanTitle = task.title.replace("\n", " ").replace("||", " ")
            "${task.id}||${if (task.completed) "1" else "0"}||$cleanTitle"
        }
    }

    private fun deserializeTasks(raw: String): List<StudyTask> {
        if (raw.isBlank()) return emptyList()
        return raw.lines().mapNotNull { line ->
            val parts = line.split("||")
            if (parts.size >= 3) {
                StudyTask(
                    id = parts[0],
                    completed = parts[1] == "1",
                    title = parts.drop(2).joinToString("||")
                )
            } else {
                null
            }
        }
    }
}
