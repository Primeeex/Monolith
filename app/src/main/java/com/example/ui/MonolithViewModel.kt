package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ActiveLockSnapshot
import com.example.data.CallAllowPolicy
import com.example.data.CaughtNotificationItem
import com.example.data.DefaultStudyPresets
import com.example.data.LockStateStore
import com.example.data.MonolithDatabase
import com.example.data.MonolithRepository
import com.example.data.NowPlayingInfo
import com.example.data.SecurityHashUtil
import com.example.data.SessionSummaryDialogState
import com.example.data.ShieldPermissionsStatus
import com.example.data.SoundscapeType
import com.example.data.StrictnessMode
import com.example.data.StudyPreset
import com.example.data.StudySessionEntity
import com.example.data.StudyTask
import com.example.data.TrustedContactEntity
import com.example.system.FocusShieldController
import com.example.system.MediaPlaybackController
import com.example.system.StudyLockService
import com.example.system.StudyOverlayLockService
import com.example.system.StudyVaultRuntimeBus
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.UUID
import kotlin.math.ceil

enum class MainTab {
    VAULT,
    SHIELD,
    INSIGHTS
}

data class MonolithUiState(
    val selectedTab: MainTab = MainTab.VAULT,
    val selectedPresetId: String = DefaultStudyPresets.first().id,
    val selectedMinutes: Int = 25,
    val selectedBreakMinutes: Int = 5,
    val draftIntention: String = "",
    val draftTasks: List<StudyTask> = emptyList(),
    val strictnessMode: StrictnessMode = StrictnessMode.IRONCLAD,
    val noEmergencyEnd: Boolean = false,
    val allowMusicDuringLock: Boolean = true,
    val allowCallsDuringLock: Boolean = true,
    val overlayLockEnabled: Boolean = true,
    val isOverlayActive: Boolean = false,
    val pinScreenEnabled: Boolean = true,
    val keepScreenOn: Boolean = true,
    val callAllowPolicy: CallAllowPolicy = CallAllowPolicy.ALL_CALLS,
    val activeLock: ActiveLockSnapshot = ActiveLockSnapshot(),
    val remainingMillis: Long = 0L,
    val isDeskDimMode: Boolean = false,
    val ambientNoiseEnabled: Boolean = false,
    val activeSoundscape: SoundscapeType = SoundscapeType.RAIN,
    val soundscapeGain: Float = 0.55f,
    val mediaVolumeFraction: Float = 0.6f,
    val nowPlaying: NowPlayingInfo = NowPlayingInfo(),
    val blockedCount: Int = 0,
    val caughtNotifications: List<CaughtNotificationItem> = emptyList(),
    val permissionsStatus: ShieldPermissionsStatus = ShieldPermissionsStatus(),
    val trustedContacts: List<TrustedContactEntity> = emptyList(),
    val sessionHistory: List<StudySessionEntity> = emptyList(),
    val dailyTargetMinutes: Int = 120,
    val todayFocusedMinutes: Int = 0,
    val completedSummary: SessionSummaryDialogState? = null,
    val breakRemainingMillis: Long = 0L,
    val statusBannerMessage: String? = null
)

class MonolithViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val database = MonolithDatabase.getInstance(appContext)
    private val lockStateStore = LockStateStore(appContext)
    private val repository = MonolithRepository(
        sessionDao = database.studySessionDao(),
        contactDao = database.trustedContactDao(),
        lockStateStore = lockStateStore
    )
    private val shieldController = FocusShieldController(appContext)
    private val mediaController = MediaPlaybackController(appContext)

    private val _uiState = MutableStateFlow(MonolithUiState())
    val uiState: StateFlow<MonolithUiState> = _uiState.asStateFlow()

    private var breakEndEpochMillis: Long = 0L
    private var isFinalizingLock: Boolean = false

    init {
        refreshSystemStatus()
        observeRepositoryState()
        observeRuntimeBus()
        startClockTicker()
    }

    private fun observeRepositoryState() {
        viewModelScope.launch {
            repository.activeLockFlow.collectLatest { snapshot ->
                val now = System.currentTimeMillis()
                if (snapshot.isLocked && snapshot.endEpochMillis <= now) {
                    finalizeActiveLock(snapshot = snapshot, endedEarly = false)
                } else {
                    if (snapshot.isLocked) {
                        StudyVaultRuntimeBus.setLockActive(true)
                        StudyLockService.start(
                            context = appContext,
                            endEpochMillis = snapshot.endEpochMillis,
                            intention = snapshot.intention
                        )
                        if (snapshot.overlayLockEnabled && shieldController.canDrawOverlays()) {
                            StudyOverlayLockService.start(appContext)
                        }
                    } else {
                        StudyOverlayLockService.stop(appContext)
                    }
                    _uiState.update { state ->
                        state.copy(
                            activeLock = snapshot,
                            remainingMillis = snapshot.remainingMillis(now),
                            strictnessMode = if (snapshot.isLocked) snapshot.strictnessMode else state.strictnessMode,
                            noEmergencyEnd = snapshot.noEmergencyEnd,
                            allowMusicDuringLock = snapshot.allowMusicDuringLock,
                            allowCallsDuringLock = snapshot.allowCallsDuringLock,
                            overlayLockEnabled = snapshot.overlayLockEnabled,
                            pinScreenEnabled = snapshot.pinScreenEnabled,
                            keepScreenOn = snapshot.keepScreenOn,
                            callAllowPolicy = snapshot.callAllowPolicy,
                            ambientNoiseEnabled = snapshot.ambientNoiseEnabled,
                            activeSoundscape = snapshot.selectedSoundscape,
                            soundscapeGain = snapshot.ambientNoiseVolume,
                            dailyTargetMinutes = snapshot.dailyTargetMinutes
                        )
                    }
                }
            }
        }

        viewModelScope.launch {
            repository.trustedContactsFlow.collectLatest { contacts ->
                _uiState.update { it.copy(trustedContacts = contacts) }
            }
        }

        viewModelScope.launch {
            repository.allSessionsFlow.collectLatest { sessions ->
                val todayStart = startOfTodayMillis()
                val focusedToday = sessions
                    .filter { it.completedAtMillis >= todayStart }
                    .sumOf { it.actualMinutes }
                _uiState.update {
                    it.copy(
                        sessionHistory = sessions,
                        todayFocusedMinutes = focusedToday
                    )
                }
            }
        }
    }

    private fun observeRuntimeBus() {
        viewModelScope.launch {
            StudyVaultRuntimeBus.nowPlaying.collectLatest { np ->
                _uiState.update { it.copy(nowPlaying = np) }
            }
        }
        viewModelScope.launch {
            StudyVaultRuntimeBus.totalBlockedCount.collectLatest { count ->
                _uiState.update { it.copy(blockedCount = count) }
            }
        }
        viewModelScope.launch {
            StudyVaultRuntimeBus.caughtNotifications.collectLatest { list ->
                _uiState.update { it.copy(caughtNotifications = list) }
            }
        }
        viewModelScope.launch {
            StudyVaultRuntimeBus.isOverlayActive.collectLatest { active ->
                _uiState.update { it.copy(isOverlayActive = active) }
            }
        }
    }

    private fun startClockTicker() {
        viewModelScope.launch {
            var tickCounter = 0
            while (true) {
                val now = System.currentTimeMillis()
                val current = _uiState.value

                if (current.activeLock.isLocked) {
                    val remaining = current.activeLock.remainingMillis(now)
                    if (remaining <= 0L) {
                        finalizeActiveLock(current.activeLock, endedEarly = false)
                    } else {
                        _uiState.update { it.copy(remainingMillis = remaining) }
                    }
                    if (tickCounter % 3 == 0) {
                        mediaController.refreshNowPlaying()
                        _uiState.update {
                            it.copy(
                                mediaVolumeFraction = mediaController.getVolumeFraction(),
                                permissionsStatus = shieldController.checkPermissionsStatus()
                            )
                        }
                    }
                } else if (breakEndEpochMillis > 0L) {
                    val breakLeft = (breakEndEpochMillis - now).coerceAtLeast(0L)
                    if (breakLeft == 0L) breakEndEpochMillis = 0L
                    _uiState.update { it.copy(breakRemainingMillis = breakLeft) }
                }

                tickCounter++
                delay(1000L)
            }
        }
    }

    fun selectTab(tab: MainTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun selectPreset(preset: StudyPreset) {
        _uiState.update {
            it.copy(
                selectedPresetId = preset.id,
                selectedMinutes = preset.durationMinutes,
                selectedBreakMinutes = preset.breakMinutes,
                strictnessMode = preset.suggestedMode
            )
        }
    }

    fun updateDurationMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(5, 240)
        val matchingPreset = DefaultStudyPresets.firstOrNull { it.durationMinutes == clamped }
        _uiState.update {
            it.copy(
                selectedMinutes = clamped,
                selectedPresetId = matchingPreset?.id ?: "custom",
                selectedBreakMinutes = matchingPreset?.breakMinutes ?: (clamped / 5).coerceIn(5, 20)
            )
        }
    }

    fun updateDraftIntention(text: String) {
        _uiState.update { it.copy(draftIntention = text.take(80)) }
    }

    fun addDraftTask(title: String) {
        val clean = title.trim().take(60)
        if (clean.isBlank()) return
        _uiState.update { state ->
            if (state.draftTasks.size >= 4) state
            else state.copy(
                draftTasks = state.draftTasks + StudyTask(
                    id = UUID.randomUUID().toString(),
                    title = clean,
                    completed = false
                )
            )
        }
    }

    fun removeDraftTask(taskId: String) {
        _uiState.update { state ->
            state.copy(draftTasks = state.draftTasks.filterNot { it.id == taskId })
        }
    }

    fun toggleActiveTask(taskId: String) {
        val currentLock = _uiState.value.activeLock
        if (!currentLock.isLocked) return
        val updated = currentLock.tasks.map { task ->
            if (task.id == taskId) task.copy(completed = !task.completed) else task
        }
        viewModelScope.launch {
            repository.updateTasks(updated)
        }
    }

    fun selectStrictnessMode(mode: StrictnessMode) {
        _uiState.update { it.copy(strictnessMode = mode) }
        viewModelScope.launch {
            repository.updatePreferences(strictnessMode = mode)
        }
    }

    fun setDailyTargetMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(15, 720)
        _uiState.update { it.copy(dailyTargetMinutes = clamped) }
        viewModelScope.launch {
            repository.updatePreferences(dailyTargetMinutes = clamped)
        }
    }

    fun setNoEmergencyEnd(enabled: Boolean) {
        _uiState.update { it.copy(noEmergencyEnd = enabled) }
        viewModelScope.launch {
            repository.updatePreferences(noEmergencyEnd = enabled)
        }
    }

    fun setAllowMusicDuringLock(allowed: Boolean) {
        _uiState.update { it.copy(allowMusicDuringLock = allowed) }
        viewModelScope.launch {
            repository.updatePreferences(allowMusicDuringLock = allowed)
        }
    }

    fun setAllowCallsDuringLock(allowed: Boolean) {
        _uiState.update { it.copy(allowCallsDuringLock = allowed) }
        viewModelScope.launch {
            repository.updatePreferences(allowCallsDuringLock = allowed)
        }
    }

    fun setOverlayLockEnabled(enabled: Boolean) {
        _uiState.update { it.copy(overlayLockEnabled = enabled) }
        viewModelScope.launch {
            repository.updatePreferences(overlayLockEnabled = enabled)
        }
    }

    fun setPinScreenEnabled(enabled: Boolean) {
        _uiState.update { it.copy(pinScreenEnabled = enabled) }
        viewModelScope.launch {
            repository.updatePreferences(pinScreenEnabled = enabled)
        }
    }

    fun setKeepScreenOn(enabled: Boolean) {
        _uiState.update { it.copy(keepScreenOn = enabled) }
        viewModelScope.launch {
            repository.updatePreferences(keepScreenOn = enabled)
        }
    }

    fun setCallAllowPolicy(policy: CallAllowPolicy) {
        _uiState.update { it.copy(callAllowPolicy = policy) }
        viewModelScope.launch {
            repository.updatePreferences(callAllowPolicy = policy)
        }
    }

    fun startStudyLock(partnerPin: String = "") {
        val state = _uiState.value
        if (state.activeLock.isLocked) return

        val now = System.currentTimeMillis()
        val end = now + (state.selectedMinutes * 60_000L)
        val pinHash = if (state.strictnessMode == StrictnessMode.PARTNER_PIN && partnerPin.isNotBlank()) {
            SecurityHashUtil.sha256(partnerPin)
        } else {
            ""
        }

        breakEndEpochMillis = 0L
        StudyVaultRuntimeBus.resetCaughtNotifications()
        val prevDnd = shieldController.enableStudyDnd(
            callPolicy = state.callAllowPolicy,
            allowCalls = state.allowCallsDuringLock,
            allowMusic = state.allowMusicDuringLock || state.ambientNoiseEnabled
        )

        viewModelScope.launch {
            repository.activateLock(
                startEpochMillis = now,
                endEpochMillis = end,
                plannedMinutes = state.selectedMinutes,
                breakMinutes = state.selectedBreakMinutes,
                intention = state.draftIntention.trim(),
                tasks = state.draftTasks,
                strictnessMode = state.strictnessMode,
                partnerPinHash = pinHash,
                noEmergencyEnd = state.noEmergencyEnd,
                allowMusicDuringLock = state.allowMusicDuringLock,
                allowCallsDuringLock = state.allowCallsDuringLock,
                ambientNoiseEnabled = state.ambientNoiseEnabled,
                selectedSoundscape = state.activeSoundscape,
                ambientNoiseVolume = state.soundscapeGain,
                previousInterruptionFilter = prevDnd
            )
            StudyVaultRuntimeBus.setLockActive(true)
            StudyLockService.start(
                context = appContext,
                endEpochMillis = end,
                intention = state.draftIntention.trim()
            )
            if (state.overlayLockEnabled && shieldController.canDrawOverlays()) {
                StudyOverlayLockService.start(appContext)
            }
            if (state.ambientNoiseEnabled && state.activeSoundscape != SoundscapeType.OFF) {
                StudyLockService.updateSoundscape(
                    context = appContext,
                    type = state.activeSoundscape,
                    gain = state.soundscapeGain
                )
            }
            mediaController.refreshNowPlaying()
            _uiState.update {
                it.copy(
                    breakRemainingMillis = 0L,
                    isDeskDimMode = false,
                    mediaVolumeFraction = mediaController.getVolumeFraction(),
                    permissionsStatus = shieldController.checkPermissionsStatus()
                )
            }
        }
    }

    fun verifyPartnerPinAndUnlock(enteredPin: String): Boolean {
        val snapshot = _uiState.value.activeLock
        if (!snapshot.isLocked || snapshot.noEmergencyEnd || snapshot.partnerPinHash.isBlank()) return false
        val matches = SecurityHashUtil.sha256(enteredPin) == snapshot.partnerPinHash
        if (matches) {
            emergencyUnlockConfirmed()
        }
        return matches
    }

    fun emergencyUnlockConfirmed() {
        val snapshot = _uiState.value.activeLock
        if (!snapshot.isLocked || snapshot.noEmergencyEnd) return
        viewModelScope.launch {
            finalizeActiveLock(snapshot = snapshot, endedEarly = true)
        }
    }

    private suspend fun finalizeActiveLock(snapshot: ActiveLockSnapshot, endedEarly: Boolean) {
        if (isFinalizingLock) return
        isFinalizingLock = true
        try {
            shieldController.restoreDnd(snapshot.previousInterruptionFilter)
            StudyVaultRuntimeBus.setLockActive(false)
            StudyLockService.stop(appContext)
            StudyOverlayLockService.stop(appContext)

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

            repository.recordCompletedSession(
                StudySessionEntity(
                    intention = snapshot.intention.ifBlank { "${snapshot.plannedMinutes}m Study Vault" },
                    startedAtMillis = snapshot.startEpochMillis,
                    completedAtMillis = now,
                    plannedMinutes = snapshot.plannedMinutes,
                    actualMinutes = actualMinutes,
                    strictnessMode = snapshot.strictnessMode.name,
                    blockedNotificationsCount = blockedTotal,
                    leaveAttempts = snapshot.leaveAttempts,
                    completed = !endedEarly,
                    tasksCompleted = tasksDone,
                    tasksTotal = tasksTotal
                )
            )
            repository.clearLock()

            val summary = SessionSummaryDialogState(
                intention = snapshot.intention.ifBlank { "Focused Study Session" },
                durationMinutes = actualMinutes,
                blockedCount = blockedTotal,
                caughtApps = caughtList,
                tasksCompleted = tasksDone,
                tasksTotal = tasksTotal,
                leaveAttempts = snapshot.leaveAttempts,
                endedEarly = endedEarly,
                suggestedBreakMinutes = snapshot.breakMinutes
            )

            _uiState.update {
                it.copy(
                    remainingMillis = 0L,
                    isDeskDimMode = false,
                    draftTasks = emptyList(),
                    completedSummary = summary,
                    permissionsStatus = shieldController.checkPermissionsStatus()
                )
            }
        } finally {
            isFinalizingLock = false
        }
    }

    fun dismissCompletedSummary(startBreakTimer: Boolean) {
        val summary = _uiState.value.completedSummary
        if (startBreakTimer && summary != null && summary.suggestedBreakMinutes > 0) {
            breakEndEpochMillis = System.currentTimeMillis() + (summary.suggestedBreakMinutes * 60_000L)
            _uiState.update {
                it.copy(
                    completedSummary = null,
                    breakRemainingMillis = summary.suggestedBreakMinutes * 60_000L
                )
            }
        } else {
            _uiState.update { it.copy(completedSummary = null) }
        }
    }

    fun cancelBreakTimer() {
        breakEndEpochMillis = 0L
        _uiState.update { it.copy(breakRemainingMillis = 0L) }
    }

    fun toggleDeskDimMode() {
        _uiState.update { it.copy(isDeskDimMode = !it.isDeskDimMode) }
    }

    fun showTransientBanner(message: String) {
        _uiState.update { it.copy(statusBannerMessage = message) }
        viewModelScope.launch {
            delay(2800L)
            _uiState.update { current ->
                if (current.statusBannerMessage == message) {
                    current.copy(statusBannerMessage = null)
                } else {
                    current
                }
            }
        }
    }

    fun onActivityBackgroundedWhileLocked() {
        val snapshot = _uiState.value.activeLock
        if (!snapshot.isStillActive()) return
        if (StudyVaultRuntimeBus.isPermittedCallActive.get()) return

        viewModelScope.launch {
            repository.recordLeaveAttempt()
            StudyLockService.notifyReturnToStudy(appContext)
        }
    }

    fun refreshSystemStatus() {
        val status = shieldController.checkPermissionsStatus()
        mediaController.refreshNowPlaying()
        _uiState.update {
            it.copy(
                permissionsStatus = status,
                mediaVolumeFraction = mediaController.getVolumeFraction()
            )
        }
    }

    fun openDndSettings() = shieldController.openDndSettings()

    fun openNotificationListenerSettings() = shieldController.openNotificationListenerSettings()

    fun openOverlayPermissionSettings() = shieldController.openOverlayPermissionSettings()

    fun launchOverlayLockNow() {
        if (shieldController.canDrawOverlays()) {
            StudyOverlayLockService.start(appContext)
        } else {
            shieldController.openOverlayPermissionSettings()
        }
    }

    // Music & Focus Soundscape controls
    fun toggleMusicPlayPause() {
        mediaController.togglePlayPause()
        viewModelScope.launch {
            delay(180L)
            mediaController.refreshNowPlaying()
        }
    }

    fun skipNextTrack() {
        mediaController.skipNext()
        viewModelScope.launch {
            delay(220L)
            mediaController.refreshNowPlaying()
        }
    }

    fun skipPreviousTrack() {
        mediaController.skipPrevious()
        viewModelScope.launch {
            delay(220L)
            mediaController.refreshNowPlaying()
        }
    }

    fun updateMediaVolume(fraction: Float) {
        mediaController.setVolumeFraction(fraction)
        _uiState.update { it.copy(mediaVolumeFraction = fraction.coerceIn(0f, 1f)) }
    }

    fun setAmbientNoiseEnabled(enabled: Boolean) {
        val currentType = _uiState.value.activeSoundscape.let {
            if (it == SoundscapeType.OFF) SoundscapeType.RAIN else it
        }
        val gain = _uiState.value.soundscapeGain
        _uiState.update {
            it.copy(
                ambientNoiseEnabled = enabled,
                activeSoundscape = currentType
            )
        }
        viewModelScope.launch {
            repository.updatePreferences(
                ambientNoiseEnabled = enabled,
                selectedSoundscape = currentType
            )
        }
        if (_uiState.value.activeLock.isLocked) {
            StudyLockService.updateSoundscape(
                context = appContext,
                type = if (enabled) currentType else SoundscapeType.OFF,
                gain = gain
            )
        }
    }

    fun selectSoundscape(type: SoundscapeType) {
        val enabled = type != SoundscapeType.OFF
        val effectiveType = if (type == SoundscapeType.OFF) _uiState.value.activeSoundscape else type
        val gain = _uiState.value.soundscapeGain
        _uiState.update {
            it.copy(
                ambientNoiseEnabled = enabled,
                activeSoundscape = effectiveType
            )
        }
        viewModelScope.launch {
            repository.updatePreferences(
                ambientNoiseEnabled = enabled,
                selectedSoundscape = effectiveType
            )
        }
        if (_uiState.value.activeLock.isLocked) {
            StudyLockService.updateSoundscape(
                context = appContext,
                type = if (enabled) effectiveType else SoundscapeType.OFF,
                gain = gain
            )
        }
    }

    fun updateSoundscapeGain(gain: Float) {
        val clamped = gain.coerceIn(0.05f, 1f)
        _uiState.update { it.copy(soundscapeGain = clamped) }
        viewModelScope.launch {
            repository.updatePreferences(ambientNoiseVolume = clamped)
        }
        val state = _uiState.value
        if (state.activeLock.isLocked && state.ambientNoiseEnabled) {
            StudyLockService.updateSoundscape(appContext, state.activeSoundscape, clamped)
        }
    }

    // Permitted Calls & VIP Contacts
    fun dialNumberFromVault(phoneNumber: String, onBeforeLaunchDialer: () -> Unit): Boolean {
        onBeforeLaunchDialer()
        val launched = shieldController.dialNumber(phoneNumber)
        if (!launched) {
            showTransientBanner("No phone dialer app available on this device.")
        }
        return launched
    }

    fun addTrustedContact(name: String, phoneNumber: String, relationship: String) {
        if (name.isBlank() || phoneNumber.isBlank()) return
        viewModelScope.launch {
            repository.addTrustedContact(name, phoneNumber, relationship)
        }
    }

    fun deleteTrustedContact(id: Long) {
        viewModelScope.launch {
            repository.deleteTrustedContact(id)
        }
    }

    private fun startOfTodayMillis(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }
}
