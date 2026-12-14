package com.example.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ActiveLockSnapshot
import com.example.data.CallAllowPolicy
import com.example.data.CaughtNotificationItem
import com.example.data.CustomThemeConfig
import com.example.data.DefaultStudyPresets
import com.example.data.DopamineEngine
import com.example.data.DopamineProfile
import com.example.data.FocusBadgeEntity
import com.example.data.LockStateStore
import com.example.data.MonolithDatabase
import com.example.data.MonolithRepository
import com.example.data.NowPlayingInfo
import com.example.data.PhoneNumberMatcher
import com.example.data.RepeatMode
import com.example.data.SecurityHashUtil
import com.example.data.SessionSummaryDialogState
import com.example.data.ShieldPermissionsStatus
import com.example.data.SoundscapeType
import com.example.data.SpotifyAccountState
import com.example.data.SpotifyApiResult
import com.example.data.SpotifyDistractionGuardMode
import com.example.data.SpotifySearchResults
import com.example.data.StrictnessMode
import com.example.data.StudyPreset
import com.example.data.StudyQuoteLibrary
import com.example.data.StudyReminderSchedule
import com.example.data.StudySessionEntity
import com.example.data.StudyTask
import com.example.data.TrustedContactEntity
import com.example.data.WeeklyStudyAggregator
import com.example.data.WeeklyStudySummary
import com.example.system.AntiBypassGuard
import com.example.system.FocusShieldController
import com.example.system.MediaPlaybackController
import com.example.system.RewardFeedbackPlayer
import com.example.system.SpotifyAuthAndApiClient
import com.example.system.StudyLockService
import com.example.system.StudyOverlayLockService
import com.example.system.StudyReminderScheduler
import com.example.system.StudyVaultRuntimeBus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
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
    val isWhitelistScreenOpen: Boolean = false,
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
    val persistedBadges: List<FocusBadgeEntity> = emptyList(),
    val weeklyStudySummary: WeeklyStudySummary = WeeklyStudyAggregator.buildSummary(
        sessions = emptyList(),
        weekOffset = 0,
        dailyTargetMinutes = 120
    ),
    val dailyTargetMinutes: Int = 120,
    val todayFocusedMinutes: Int = 0,
    val dopamineProfile: DopamineProfile = DopamineProfile(),
    val reminderSchedule: StudyReminderSchedule = StudyReminderSchedule(),
    val hasStudiedToday: Boolean = false,
    val nextReminderEpochMillis: Long? = null,
    val completedSummary: SessionSummaryDialogState? = null,
    val breakRemainingMillis: Long = 0L,
    val statusBannerMessage: String? = null,
    val customTheme: CustomThemeConfig = CustomThemeConfig(),
    val batterySaverEnabled: Boolean = false,
    val callModeCooldownSeconds: Int = 0,
    val spotifyState: SpotifyAccountState = SpotifyAccountState(),
    val jukeboxPicksRemaining: Int = StudyVaultRuntimeBus.MAX_LOCKED_JUKEBOX_PICKS,
    val jukeboxCooldownSeconds: Int = 0
)

class MonolithViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val database = MonolithDatabase.getInstance(appContext)
    private val lockStateStore = LockStateStore(appContext)
    private val repository = MonolithRepository(
        sessionDao = database.studySessionDao(),
        contactDao = database.trustedContactDao(),
        badgeDao = database.focusBadgeDao(),
        lockStateStore = lockStateStore
    )
    private val shieldController = FocusShieldController(appContext)
    private val mediaController = MediaPlaybackController(appContext)
    private val spotifyClient = SpotifyAuthAndApiClient(appContext)

    private val _uiState = MutableStateFlow(MonolithUiState())
    val uiState: StateFlow<MonolithUiState> = _uiState.asStateFlow()

    private val selectedWeekOffset = MutableStateFlow(0)
    private var breakEndEpochMillis: Long = 0L
    private var isFinalizingLock: Boolean = false
    private var clockTickerJob: Job? = null

    init {
        initializeSpotifyState()
        refreshSystemStatus()
        observeRepositoryState()
        observeRuntimeBus()
        startClockTicker()
    }

    private fun initializeSpotifyState() {
        val connected = spotifyClient.isConnected()
        val guardMode = spotifyClient.getGuardMode()
        val pinnedIds = spotifyClient.getPinnedPlaylistIds()
        _uiState.update { state ->
            state.copy(
                spotifyState = state.spotifyState.copy(
                    isClientIdConfigured = spotifyClient.isClientIdConfigured(),
                    configuredClientId = spotifyClient.getEffectiveClientId(),
                    isUsingCustomClientId = spotifyClient.isUsingCustomClientId(),
                    isConnected = connected,
                    displayName = spotifyClient.getSavedDisplayName(),
                    productTier = spotifyClient.getSavedProductTier(),
                    guardMode = guardMode,
                    pinnedPlaylistIds = pinnedIds
                )
            )
        }
        StudyVaultRuntimeBus.updateSpotifyRuntime(
            connected = connected,
            playlists = emptyList(),
            guardMode = guardMode
        )
        if (connected) {
            refreshSpotifyLibraryAndPlayback()
        }
    }

    private fun observeRepositoryState() {
        viewModelScope.launch {
            repository.activeLockFlow.collectLatest { snapshot ->
                val now = System.currentTimeMillis()
                val strictRemaining = AntiBypassGuard.remainingMillisStrict(appContext, snapshot, nowWallMillis = now)
                if (snapshot.isLocked && strictRemaining <= 0L) {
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
                    val todayKey = LockStateStore.dateKeyFor(now)
                    val todayStart = startOfTodayMillis()
                    val studiedToday = snapshot.isLocked ||
                        snapshot.reminderSchedule.lastSessionStartedDateKey == todayKey ||
                        _uiState.value.sessionHistory.any {
                            it.startedAtMillis >= todayStart || it.completedAtMillis >= todayStart
                        }
                    val nextTrigger = StudyReminderScheduler.syncSchedule(
                        context = appContext,
                        schedule = snapshot.reminderSchedule,
                        hasStudiedToday = studiedToday,
                        nowMillis = now
                    )
                    StudyVaultRuntimeBus.updateCallBypassSettings(
                        allowCalls = snapshot.allowCallsDuringLock,
                        policy = snapshot.callAllowPolicy
                    )
                    _uiState.update { state ->
                        val updatedProfile = DopamineEngine.computeProfile(
                            sessions = state.sessionHistory,
                            bonusXp = snapshot.bonusFocusXp,
                            dailyTargetMinutes = snapshot.dailyTargetMinutes,
                            persistedBadges = state.persistedBadges,
                            nowMillis = now
                        )
                        state.copy(
                            activeLock = snapshot,
                            remainingMillis = strictRemaining,
                            strictnessMode = snapshot.strictnessMode,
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
                            dailyTargetMinutes = snapshot.dailyTargetMinutes,
                            weeklyStudySummary = state.weeklyStudySummary.copy(
                                dailyTargetMinutes = snapshot.dailyTargetMinutes.coerceAtLeast(15)
                            ),
                            dopamineProfile = updatedProfile,
                            reminderSchedule = snapshot.reminderSchedule,
                            hasStudiedToday = studiedToday,
                            nextReminderEpochMillis = nextTrigger,
                            customTheme = snapshot.customTheme,
                            batterySaverEnabled = snapshot.batterySaverEnabled
                        )
                    }
                }
            }
        }

        viewModelScope.launch {
            repository.trustedContactsFlow.collectLatest { contacts ->
                StudyVaultRuntimeBus.updateWhitelistedContacts(contacts)
                _uiState.update { it.copy(trustedContacts = contacts) }
            }
        }

        viewModelScope.launch {
            repository.unlockedBadgesFlow.collectLatest { savedBadges ->
                _uiState.update { state ->
                    val updatedProfile = DopamineEngine.computeProfile(
                        sessions = state.sessionHistory,
                        bonusXp = state.activeLock.bonusFocusXp,
                        dailyTargetMinutes = state.dailyTargetMinutes,
                        persistedBadges = savedBadges
                    )
                    state.copy(
                        persistedBadges = savedBadges,
                        dopamineProfile = updatedProfile
                    )
                }
            }
        }

        viewModelScope.launch {
            repository.allSessionsFlow.collectLatest { sessions ->
                val todayStart = startOfTodayMillis()
                val focusedToday = sessions
                    .filter { it.completedAtMillis >= todayStart }
                    .sumOf { it.actualMinutes }
                val hasDbSessionToday = sessions.any {
                    it.startedAtMillis >= todayStart || it.completedAtMillis >= todayStart
                }
                val current = _uiState.value
                val studiedToday = hasDbSessionToday ||
                    current.activeLock.isLocked ||
                    current.reminderSchedule.lastSessionStartedDateKey == LockStateStore.dateKeyFor()
                val nextTrigger = StudyReminderScheduler.syncSchedule(
                    context = appContext,
                    schedule = current.reminderSchedule,
                    hasStudiedToday = studiedToday
                )
                val persistedSnapshot = repository.getUnlockedBadgesSnapshot()
                val updatedProfile = DopamineEngine.computeProfile(
                    sessions = sessions,
                    bonusXp = current.activeLock.bonusFocusXp,
                    dailyTargetMinutes = current.dailyTargetMinutes,
                    persistedBadges = persistedSnapshot
                )
                // Backfill any earned Focus Badges into Room (e.g., after upgrading from DB v1)
                if (!isFinalizingLock && sessions.isNotEmpty()) {
                    val missingBadges = DopamineEngine.collectNewlyUnlockedBadgeEntities(
                        profile = updatedProfile,
                        persistedBadges = persistedSnapshot
                    )
                    if (missingBadges.isNotEmpty()) {
                        repository.persistNewlyUnlockedBadges(missingBadges)
                    }
                }
                _uiState.update {
                    it.copy(
                        sessionHistory = sessions,
                        todayFocusedMinutes = focusedToday,
                        dopamineProfile = updatedProfile,
                        hasStudiedToday = studiedToday,
                        nextReminderEpochMillis = nextTrigger
                    )
                }
            }
        }

        // Reactive Room date-range query for the Weekly Study Summary bar chart
        @OptIn(ExperimentalCoroutinesApi::class)
        viewModelScope.launch {
            selectedWeekOffset
                .flatMapLatest { weekOffset ->
                    val (startMillis, endMillis) = WeeklyStudyAggregator.weekRangeMillis(weekOffset)
                    repository.observeSessionsInRange(startMillis, endMillis)
                        .map { weekSessions -> weekOffset to weekSessions }
                }
                .collectLatest { (weekOffset, weekSessions) ->
                    _uiState.update { state ->
                        state.copy(
                            weeklyStudySummary = WeeklyStudyAggregator.buildSummary(
                                sessions = weekSessions,
                                weekOffset = weekOffset,
                                dailyTargetMinutes = state.dailyTargetMinutes
                            )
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
        viewModelScope.launch {
            StudyVaultRuntimeBus.jukeboxPicksRemaining.collectLatest { remaining ->
                _uiState.update { it.copy(jukeboxPicksRemaining = remaining) }
            }
        }
        viewModelScope.launch {
            StudyVaultRuntimeBus.pendingSessionSummary.collectLatest { summary ->
                if (summary != null) {
                    StudyVaultRuntimeBus.clearPendingSessionSummary()
                    _uiState.update {
                        it.copy(
                            remainingMillis = 0L,
                            isDeskDimMode = false,
                            draftTasks = emptyList(),
                            completedSummary = summary,
                            permissionsStatus = shieldController.checkPermissionsStatus()
                        )
                    }
                }
            }
        }
    }

    private fun startClockTicker() {
        clockTickerJob?.cancel()
        clockTickerJob = viewModelScope.launch {
            var tickCounter = 0
            while (true) {
                val now = System.currentTimeMillis()
                val current = _uiState.value
                var nextDelayMillis = 1_000L

                if (current.activeLock.isLocked) {
                    val remaining = AntiBypassGuard.remainingMillisStrict(
                        context = appContext,
                        snapshot = current.activeLock,
                        nowWallMillis = now
                    )
                    val cooldownSec = StudyVaultRuntimeBus.getCallModeCooldownRemainingSeconds()
                    val jukeboxCooldown = StudyVaultRuntimeBus.getJukeboxCooldownRemainingSeconds()
                    if (remaining <= 0L) {
                        finalizeActiveLock(current.activeLock, endedEarly = false)
                    } else {
                        _uiState.update {
                            it.copy(
                                remainingMillis = remaining,
                                callModeCooldownSeconds = cooldownSec,
                                jukeboxCooldownSeconds = jukeboxCooldown
                            )
                        }
                    }

                    val refreshMod = if (current.batterySaverEnabled) 2 else 3
                    if (tickCounter % refreshMod == 0) {
                        mediaController.refreshNowPlaying()
                        if (spotifyClient.isConnected()) {
                            syncSpotifyPlaybackState()
                        }
                        _uiState.update {
                            it.copy(
                                mediaVolumeFraction = mediaController.getVolumeFraction(),
                                permissionsStatus = shieldController.checkPermissionsStatus()
                            )
                        }
                    } else if (!current.batterySaverEnabled) {
                        val np = StudyVaultRuntimeBus.nowPlaying.value
                        if (np.isPlaying && np.durationMillis > 0L) {
                            StudyVaultRuntimeBus.updateNowPlaying(
                                np.copy(positionMillis = (np.positionMillis + 1_000L).coerceAtMost(np.durationMillis))
                            )
                        }
                    }

                    if (current.batterySaverEnabled && remaining > 0L && cooldownSec == 0 && jukeboxCooldown == 0) {
                        // Conserve CPU & UI redraws by updating study progress bar every 15 seconds
                        nextDelayMillis = remaining.coerceIn(1_000L, 15_000L)
                    }
                } else if (breakEndEpochMillis > 0L) {
                    val breakLeft = (breakEndEpochMillis - now).coerceAtLeast(0L)
                    if (breakLeft == 0L) breakEndEpochMillis = 0L
                    _uiState.update { it.copy(breakRemainingMillis = breakLeft) }
                }

                tickCounter++
                delay(nextDelayMillis)
            }
        }
    }

    fun selectTab(tab: MainTab) {
        _uiState.update { it.copy(selectedTab = tab, isWhitelistScreenOpen = false) }
    }

    fun openWhitelistManager() {
        _uiState.update { it.copy(isWhitelistScreenOpen = true) }
    }

    fun closeWhitelistManager() {
        _uiState.update { it.copy(isWhitelistScreenOpen = false) }
    }

    fun selectPreset(preset: StudyPreset) {
        _uiState.update {
            it.copy(
                selectedPresetId = preset.id,
                selectedMinutes = preset.durationMinutes,
                selectedBreakMinutes = preset.breakMinutes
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
        var newlyCompleted = false
        val updated = currentLock.tasks.map { task ->
            if (task.id == taskId) {
                if (!task.completed) newlyCompleted = true
                task.copy(completed = !task.completed)
            } else {
                task
            }
        }
        if (newlyCompleted) {
            RewardFeedbackPlayer.playMicroWinPulse(appContext)
            showTransientBanner("+25 Focus XP • Task crushed!")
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
        _uiState.update {
            it.copy(
                dailyTargetMinutes = clamped,
                weeklyStudySummary = it.weeklyStudySummary.copy(dailyTargetMinutes = clamped)
            )
        }
        viewModelScope.launch {
            repository.updatePreferences(dailyTargetMinutes = clamped)
        }
    }

    fun shiftWeeklySummaryWeek(delta: Int) {
        selectedWeekOffset.update { current ->
            (current + delta).coerceIn(-52, 0)
        }
    }

    fun jumpToCurrentWeek() {
        selectedWeekOffset.value = 0
    }

    fun setStudyRemindersEnabled(enabled: Boolean) {
        val updated = _uiState.value.reminderSchedule.copy(enabled = enabled)
        updateStudyReminderSchedule(updated)
    }

    fun updateStudyReminderSchedule(schedule: StudyReminderSchedule) {
        val studiedToday = _uiState.value.hasStudiedToday
        val nextTrigger = if (schedule.enabled) {
            StudyReminderScheduler.syncSchedule(
                context = appContext,
                schedule = schedule,
                hasStudiedToday = studiedToday
            )
        } else {
            StudyReminderScheduler.cancelAll(appContext)
            null
        }
        _uiState.update {
            it.copy(
                reminderSchedule = schedule,
                nextReminderEpochMillis = nextTrigger
            )
        }
        viewModelScope.launch {
            repository.updateReminderSchedule(schedule)
        }
        if (schedule.enabled && nextTrigger != null) {
            val summary = StudyReminderScheduler.formatNextTriggerSummary(nextTrigger)
            showTransientBanner("Gentle reminders active • Next: $summary")
        }
    }

    fun sendTestStudyReminder() {
        val posted = StudyReminderScheduler.postGentleReminderNotification(
            context = appContext,
            dailyTargetMinutes = _uiState.value.dailyTargetMinutes,
            isTest = true
        )
        if (posted) {
            showTransientBanner("Sent a gentle study reminder notification.")
        } else {
            showTransientBanner("Allow notification permission to preview reminders.")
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
        StudyVaultRuntimeBus.updateCallBypassSettings(
            allowCalls = allowed,
            policy = _uiState.value.callAllowPolicy
        )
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

    fun setBatterySaverEnabled(enabled: Boolean) {
        _uiState.update { it.copy(batterySaverEnabled = enabled) }
        viewModelScope.launch {
            repository.updatePreferences(batterySaverEnabled = enabled)
        }
        val state = _uiState.value
        if (state.activeLock.isLocked) {
            startClockTicker()
            if (state.ambientNoiseEnabled && state.activeSoundscape != SoundscapeType.OFF) {
                StudyLockService.updateSoundscape(
                    context = appContext,
                    type = state.activeSoundscape,
                    gain = state.soundscapeGain,
                    batterySaver = enabled
                )
            }
        }
        showTransientBanner(
            if (enabled) {
                "Battery Saver ON — low-rate ambient pulse & 15s progress updates."
            } else {
                "Battery Saver OFF — full-rate ambient audio & 1s progress updates."
            }
        )
    }

    fun setCallAllowPolicy(policy: CallAllowPolicy) {
        _uiState.update { it.copy(callAllowPolicy = policy) }
        StudyVaultRuntimeBus.updateCallBypassSettings(
            allowCalls = _uiState.value.allowCallsDuringLock,
            policy = policy
        )
        viewModelScope.launch {
            repository.updatePreferences(callAllowPolicy = policy)
        }
    }

    fun activateWhitelistOnlyBypass() {
        _uiState.update {
            it.copy(
                allowCallsDuringLock = true,
                callAllowPolicy = CallAllowPolicy.WHITELIST_ONLY
            )
        }
        StudyVaultRuntimeBus.updateCallBypassSettings(
            allowCalls = true,
            policy = CallAllowPolicy.WHITELIST_ONLY
        )
        viewModelScope.launch {
            repository.updatePreferences(
                allowCallsDuringLock = true,
                callAllowPolicy = CallAllowPolicy.WHITELIST_ONLY
            )
        }
        showTransientBanner("Whitelist-Only lock bypass activated.")
    }

    fun updateCustomTheme(config: CustomThemeConfig) {
        _uiState.update { it.copy(customTheme = config) }
        viewModelScope.launch {
            repository.updateCustomTheme(config)
        }
    }

    fun startStudyLock(partnerPin: String = "") {
        val state = _uiState.value
        if (state.activeLock.isLocked) return

        val now = System.currentTimeMillis()
        val durationMillis = state.selectedMinutes * 60_000L
        val end = now + durationMillis
        val monotonicEnd = SystemClock.elapsedRealtime() + durationMillis
        val bootCount = AntiBypassGuard.currentBootCount(appContext)
        val pinHash = if (state.strictnessMode == StrictnessMode.PARTNER_PIN && partnerPin.isNotBlank()) {
            SecurityHashUtil.sha256(partnerPin)
        } else {
            ""
        }

        breakEndEpochMillis = 0L
        StudyReminderScheduler.dismissReminderNotification(appContext)
        StudyVaultRuntimeBus.resetCaughtNotifications()
        val prevDnd = shieldController.enableStudyDnd(
            callPolicy = state.callAllowPolicy,
            allowCalls = state.allowCallsDuringLock,
            allowMusic = state.allowMusicDuringLock || state.ambientNoiseEnabled
        )

        val sessionQuote = StudyQuoteLibrary.pickRandomQuote(
            excludeText = state.activeLock.focusQuoteText
        )

        viewModelScope.launch {
            repository.activateLock(
                startEpochMillis = now,
                endEpochMillis = end,
                monotonicEndRealtimeMillis = monotonicEnd,
                lockBootCount = bootCount,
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
                previousInterruptionFilter = prevDnd,
                focusQuote = sessionQuote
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
                    gain = state.soundscapeGain,
                    batterySaver = state.batterySaverEnabled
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
        if (
            !snapshot.isLocked ||
            snapshot.noEmergencyEnd ||
            snapshot.strictnessMode == StrictnessMode.IRONCLAD ||
            snapshot.partnerPinHash.isBlank()
        ) {
            return false
        }
        val matches = SecurityHashUtil.sha256(enteredPin) == snapshot.partnerPinHash
        if (matches) {
            emergencyUnlockConfirmed()
        }
        return matches
    }

    fun emergencyUnlockConfirmed() {
        val snapshot = _uiState.value.activeLock
        if (!snapshot.isLocked || snapshot.noEmergencyEnd || snapshot.strictnessMode == StrictnessMode.IRONCLAD) {
            return
        }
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

            val beforeSessions = _uiState.value.sessionHistory
            val persistedBadgesBefore = repository.getUnlockedBadgesSnapshot()
            val beforeProfile = DopamineEngine.computeProfile(
                sessions = beforeSessions,
                bonusXp = snapshot.bonusFocusXp,
                dailyTargetMinutes = snapshot.dailyTargetMinutes,
                persistedBadges = persistedBadgesBefore,
                nowMillis = now
            )

            val storedStrictness = if (snapshot.noEmergencyEnd) {
                "ZERO_ESCAPE"
            } else {
                snapshot.strictnessMode.name
            }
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
            repository.recordCompletedSession(newSession)
            repository.clearLock()

            val afterSessions = listOf(newSession) + beforeSessions
            val xpBreakdown = DopamineEngine.computeSessionXp(
                actualMinutes = actualMinutes,
                strictnessModeName = snapshot.strictnessMode.name,
                noEmergencyEnd = snapshot.noEmergencyEnd,
                tasksCompleted = tasksDone,
                completedFullSession = !endedEarly,
                streakDays = beforeProfile.currentStreakDays.coerceAtLeast(1)
            )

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
            val newlyPersistedBadges = repository.persistNewlyUnlockedBadges(newlyQualifiedBadges)
            val badgeBonusXp = newlyPersistedBadges.sumOf { it.bonusXpAwarded }

            val totalPersistedBonusDelta = xpBreakdown.streakBonusXp + badgeBonusXp
            if (totalPersistedBonusDelta > 0) {
                repository.addBonusFocusXp(totalPersistedBonusDelta)
            }

            val persistedBadgesAfter = persistedBadgesBefore + newlyPersistedBadges
            val afterProfile = DopamineEngine.computeProfile(
                sessions = afterSessions,
                bonusXp = snapshot.bonusFocusXp + totalPersistedBonusDelta,
                dailyTargetMinutes = snapshot.dailyTargetMinutes,
                persistedBadges = persistedBadgesAfter,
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
                    context = appContext,
                    isGrandReward = leveledUpTitle != null || newlyUnlockedTitles.isNotEmpty()
                )
            }

            val summary = SessionSummaryDialogState(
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

            _uiState.update {
                it.copy(
                    remainingMillis = 0L,
                    isDeskDimMode = false,
                    draftTasks = emptyList(),
                    persistedBadges = persistedBadgesAfter,
                    dopamineProfile = afterProfile,
                    completedSummary = summary,
                    permissionsStatus = shieldController.checkPermissionsStatus()
                )
            }
        } finally {
            isFinalizingLock = false
        }
    }

    fun claimMysteryFocusSpark() {
        val currentSummary = _uiState.value.completedSummary ?: return
        if (!currentSummary.canClaimMysterySpark || currentSummary.claimedSparkTier != null) return

        val beforeRank = _uiState.value.dopamineProfile.rank
        val roll = DopamineEngine.rollVariableFocusSpark(
            durationMinutes = currentSummary.durationMinutes,
            streakDays = currentSummary.streakDaysAfter
        )

        RewardFeedbackPlayer.playCelebration(
            context = appContext,
            isGrandReward = roll.isRareOrHigher
        )

        viewModelScope.launch {
            repository.addBonusFocusXp(roll.bonusXp)
            val state = _uiState.value
            val updatedBonus = state.activeLock.bonusFocusXp + roll.bonusXp
            val updatedProfile = DopamineEngine.computeProfile(
                sessions = state.sessionHistory,
                bonusXp = updatedBonus,
                dailyTargetMinutes = state.dailyTargetMinutes,
                persistedBadges = state.persistedBadges
            )
            val rankUpTitle = if (updatedProfile.rank.level > beforeRank.level) {
                "Lv.${updatedProfile.rank.level} ${updatedProfile.rank.title}"
            } else {
                currentSummary.leveledUpToRank
            }
            _uiState.update { s ->
                s.copy(
                    dopamineProfile = updatedProfile,
                    completedSummary = s.completedSummary?.copy(
                        canClaimMysterySpark = false,
                        claimedSparkTier = roll.tierLabel,
                        claimedSparkBonusXp = roll.bonusXp,
                        claimedSparkFlavor = roll.flavorText,
                        leveledUpToRank = rankUpTitle
                    )
                )
            }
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

    fun refreshActiveLockQuote() {
        val currentLock = _uiState.value.activeLock
        if (!currentLock.isLocked) return
        val nextQuote = StudyQuoteLibrary.pickRandomQuote(
            excludeText = currentLock.focusQuoteText
        )
        viewModelScope.launch {
            repository.updateFocusQuote(nextQuote)
        }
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

    private var lastBackgroundGuardRealtimeMs: Long = 0L

    fun onActivityBackgroundedWhileLocked() {
        val snapshot = _uiState.value.activeLock
        if (AntiBypassGuard.remainingMillisStrict(appContext, snapshot) <= 0L) return

        val inValidCallWindow = StudyVaultRuntimeBus.isPermittedCallActive.get() &&
            (!StudyVaultRuntimeBus.hasCallModeGraceExpired() || AntiBypassGuard.isRealPhoneCallActive(appContext))
        if (inValidCallWindow) return

        // Turning off the screen with the Power button is not an escape attempt
        val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
        if (powerManager != null && !powerManager.isInteractive) return

        // Re-enforce DND immediately in case the user tried to disable it from Quick Settings
        shieldController.ensureStudyDndEnforced(
            callPolicy = snapshot.callAllowPolicy,
            allowCalls = snapshot.allowCallsDuringLock,
            allowMusic = snapshot.allowMusicDuringLock || snapshot.ambientNoiseEnabled
        )

        // Re-assert full-screen overlay immediately so tapping a notification or leaving the
        // Activity cannot expose other apps or let the user quit the lock.
        if (snapshot.overlayLockEnabled && shieldController.canDrawOverlays()) {
            if (StudyVaultRuntimeBus.isOverlayActive.value) {
                StudyOverlayLockService.restoreFullOverlay(appContext)
            } else {
                StudyOverlayLockService.start(appContext)
            }
            // With SYSTEM_ALERT_WINDOW granted, Android permits bringing the locked vault
            // Activity right back to the foreground over whatever notification/app was tapped.
            StudyOverlayLockService.bringVaultActivityToFront(appContext)
        }

        val nowMs = SystemClock.elapsedRealtime()
        if (nowMs - lastBackgroundGuardRealtimeMs < 1_500L) return
        lastBackgroundGuardRealtimeMs = nowMs

        viewModelScope.launch {
            repository.recordLeaveAttempt()
            StudyLockService.notifyReturnToStudy(appContext)
        }
    }

    fun onMultiWindowBypassAttempt() {
        val snapshot = _uiState.value.activeLock
        if (AntiBypassGuard.remainingMillisStrict(appContext, snapshot) <= 0L) return
        if (snapshot.overlayLockEnabled && shieldController.canDrawOverlays()) {
            StudyOverlayLockService.start(appContext)
        }
        showTransientBanner("Split-screen is blocked while Study Vault is sealed.")
        viewModelScope.launch {
            repository.recordLeaveAttempt()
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

    fun openOverlayPermissionSettings() = shieldController.openOverlayPermissionSettings()

    fun launchOverlayLockNow() {
        if (shieldController.canDrawOverlays()) {
            StudyOverlayLockService.start(appContext)
        } else {
            shieldController.openOverlayPermissionSettings()
        }
    }

    // Spotify Account Bridge (OAuth 2.0 PKCE + Distraction-Free Focus Jukebox)
    fun saveSpotifyClientId(rawClientId: String) {
        when (val result = spotifyClient.saveCustomClientId(rawClientId)) {
            is SpotifyApiResult.Success -> {
                val stillConnected = spotifyClient.isConnected()
                if (!stillConnected) {
                    StudyVaultRuntimeBus.updateSpotifyRuntime(
                        connected = false,
                        playlists = emptyList(),
                        guardMode = spotifyClient.getGuardMode()
                    )
                }
                _uiState.update {
                    it.copy(
                        spotifyState = it.spotifyState.copy(
                            isClientIdConfigured = true,
                            configuredClientId = result.data,
                            isUsingCustomClientId = true,
                            isConnected = stillConnected,
                            playlists = if (stillConnected) it.spotifyState.playlists else emptyList(),
                            statusMessage = "Spotify Client ID saved. Tap Connect Spotify Account to sign in."
                        )
                    )
                }
                showTransientBanner("Spotify Client ID saved.")
            }

            is SpotifyApiResult.Error -> {
                _uiState.update {
                    it.copy(
                        spotifyState = it.spotifyState.copy(statusMessage = result.message)
                    )
                }
                showTransientBanner(result.message)
            }
        }
    }

    fun clearSpotifyClientId() {
        spotifyClient.clearCustomClientId()
        val guardMode = spotifyClient.getGuardMode()
        StudyVaultRuntimeBus.updateSpotifyRuntime(
            connected = false,
            playlists = emptyList(),
            guardMode = guardMode
        )
        StudyVaultRuntimeBus.updateNowPlaying(
            StudyVaultRuntimeBus.nowPlaying.value.copy(
                isSpotifyConnected = false,
                deviceName = ""
            )
        )
        _uiState.update {
            it.copy(
                spotifyState = it.spotifyState.copy(
                    isClientIdConfigured = spotifyClient.isClientIdConfigured(),
                    configuredClientId = spotifyClient.getEffectiveClientId(),
                    isUsingCustomClientId = false,
                    isConnected = false,
                    isAuthorizing = false,
                    displayName = "",
                    productTier = "",
                    playlists = emptyList(),
                    searchResults = SpotifySearchResults(),
                    activeDeviceName = "",
                    statusMessage = "Saved Spotify Client ID cleared."
                )
            )
        }
        showTransientBanner("Spotify Client ID cleared.")
    }

    fun startSpotifyAuth(): Intent? {
        if (!spotifyClient.isClientIdConfigured()) {
            val msg = "Paste and save your Spotify Client ID above first (tap the 2-minute setup guide if you need one)."
            _uiState.update {
                it.copy(spotifyState = it.spotifyState.copy(isClientIdConfigured = false, statusMessage = msg))
            }
            showTransientBanner(msg)
            return null
        }
        val intent = spotifyClient.buildAuthorizationIntent() ?: return null
        _uiState.update {
            it.copy(spotifyState = it.spotifyState.copy(isAuthorizing = true, statusMessage = null))
        }
        return intent
    }

    fun handleSpotifyCallback(uri: Uri) {
        if (!spotifyClient.isSpotifyCallbackUri(uri)) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(spotifyState = it.spotifyState.copy(isAuthorizing = true, statusMessage = "Finalizing Spotify connection..."))
            }
            when (val result = spotifyClient.handleCallbackUri(uri)) {
                is SpotifyApiResult.Success -> {
                    val guardMode = spotifyClient.getGuardMode()
                    _uiState.update {
                        it.copy(
                            spotifyState = it.spotifyState.copy(
                                isClientIdConfigured = true,
                                isConnected = true,
                                isAuthorizing = false,
                                displayName = result.data,
                                productTier = spotifyClient.getSavedProductTier(),
                                guardMode = guardMode,
                                pinnedPlaylistIds = spotifyClient.getPinnedPlaylistIds(),
                                statusMessage = "Spotify connected as ${result.data}."
                            )
                        )
                    }
                    StudyVaultRuntimeBus.updateSpotifyRuntime(
                        connected = true,
                        playlists = _uiState.value.spotifyState.playlists,
                        guardMode = guardMode
                    )
                    showTransientBanner("Spotify connected as ${result.data}!")
                    refreshSpotifyLibraryAndPlayback()
                }

                is SpotifyApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            spotifyState = it.spotifyState.copy(
                                isAuthorizing = false,
                                statusMessage = result.message
                            )
                        )
                    }
                    showTransientBanner(result.message)
                }
            }
        }
    }

    fun disconnectSpotify() {
        spotifyClient.disconnect()
        val guardMode = spotifyClient.getGuardMode()
        StudyVaultRuntimeBus.updateSpotifyRuntime(
            connected = false,
            playlists = emptyList(),
            guardMode = guardMode
        )
        StudyVaultRuntimeBus.updateNowPlaying(
            StudyVaultRuntimeBus.nowPlaying.value.copy(
                isSpotifyConnected = false,
                deviceName = ""
            )
        )
        _uiState.update {
            it.copy(
                spotifyState = it.spotifyState.copy(
                    isConnected = false,
                    isAuthorizing = false,
                    displayName = "",
                    productTier = "",
                    playlists = emptyList(),
                    searchResults = SpotifySearchResults(),
                    activeDeviceName = "",
                    statusMessage = "Spotify account disconnected."
                )
            )
        }
        showTransientBanner("Spotify disconnected.")
    }

    fun refreshSpotifyLibraryAndPlayback() {
        if (!spotifyClient.isConnected()) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(spotifyState = it.spotifyState.copy(isLoadingLibrary = true))
            }
            when (val playlistResult = spotifyClient.fetchUserPlaylists()) {
                is SpotifyApiResult.Success -> {
                    val guardMode = spotifyClient.getGuardMode()
                    StudyVaultRuntimeBus.updateSpotifyRuntime(
                        connected = true,
                        playlists = playlistResult.data,
                        guardMode = guardMode
                    )
                    _uiState.update {
                        it.copy(
                            spotifyState = it.spotifyState.copy(
                                isConnected = true,
                                isLoadingLibrary = false,
                                playlists = playlistResult.data,
                                pinnedPlaylistIds = spotifyClient.getPinnedPlaylistIds(),
                                statusMessage = null
                            )
                        )
                    }
                }

                is SpotifyApiResult.Error -> {
                    val stillConnected = spotifyClient.isConnected()
                    StudyVaultRuntimeBus.updateSpotifyRuntime(
                        connected = stillConnected,
                        playlists = if (stillConnected) _uiState.value.spotifyState.playlists else emptyList(),
                        guardMode = spotifyClient.getGuardMode()
                    )
                    _uiState.update {
                        it.copy(
                            spotifyState = it.spotifyState.copy(
                                isConnected = stillConnected,
                                isLoadingLibrary = false,
                                statusMessage = playlistResult.message
                            )
                        )
                    }
                }
            }
            syncSpotifyPlaybackState()
        }
    }

    private suspend fun syncSpotifyPlaybackState() {
        if (!spotifyClient.isConnected()) return
        when (val result = spotifyClient.fetchPlaybackState()) {
            is SpotifyApiResult.Success -> {
                val info = result.data
                if (info != null) {
                    StudyVaultRuntimeBus.updateNowPlaying(info)
                    _uiState.update {
                        it.copy(spotifyState = it.spotifyState.copy(activeDeviceName = info.deviceName))
                    }
                }
            }

            is SpotifyApiResult.Error -> {
                if (!spotifyClient.isConnected()) {
                    StudyVaultRuntimeBus.updateSpotifyRuntime(
                        connected = false,
                        playlists = emptyList(),
                        guardMode = spotifyClient.getGuardMode()
                    )
                    _uiState.update {
                        it.copy(
                            spotifyState = it.spotifyState.copy(
                                isConnected = false,
                                statusMessage = result.message
                            )
                        )
                    }
                }
            }
        }
    }

    fun setSpotifyGuardMode(mode: SpotifyDistractionGuardMode) {
        spotifyClient.setGuardMode(mode)
        _uiState.update {
            it.copy(spotifyState = it.spotifyState.copy(guardMode = mode))
        }
        StudyVaultRuntimeBus.updateSpotifyRuntime(
            connected = spotifyClient.isConnected(),
            playlists = _uiState.value.spotifyState.playlists,
            guardMode = mode
        )
    }

    fun togglePinSpotifyPlaylist(playlistId: String) {
        val updatedPinned = spotifyClient.togglePinnedPlaylist(playlistId)
        val resorted = _uiState.value.spotifyState.playlists
            .map { it.copy(isPinned = it.id in updatedPinned) }
            .sortedWith(
                compareByDescending<com.example.data.SpotifyPlaylistItem> { it.isPinned }
                    .thenBy { it.name.lowercase() }
            )
        _uiState.update {
            it.copy(
                spotifyState = it.spotifyState.copy(
                    playlists = resorted,
                    pinnedPlaylistIds = updatedPinned
                )
            )
        }
        StudyVaultRuntimeBus.updateSpotifyRuntime(
            connected = spotifyClient.isConnected(),
            playlists = resorted,
            guardMode = _uiState.value.spotifyState.guardMode
        )
    }

    fun searchSpotify(query: String) {
        val clean = query.trim()
        if (clean.length < 2) {
            _uiState.update {
                it.copy(
                    spotifyState = it.spotifyState.copy(
                        isSearching = false,
                        searchResults = SpotifySearchResults()
                    )
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(spotifyState = it.spotifyState.copy(isSearching = true))
            }
            when (val res = spotifyClient.searchTracksAndPlaylists(clean)) {
                is SpotifyApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            spotifyState = it.spotifyState.copy(
                                isSearching = false,
                                searchResults = res.data
                            )
                        )
                    }
                }

                is SpotifyApiResult.Error -> {
                    _uiState.update {
                        it.copy(spotifyState = it.spotifyState.copy(isSearching = false))
                    }
                    showTransientBanner(res.message)
                }
            }
        }
    }

    fun playSpotifyUri(uri: String, label: String) {
        val state = _uiState.value
        if (state.activeLock.isLocked) {
            val cooldown = StudyVaultRuntimeBus.getJukeboxCooldownRemainingSeconds()
            if (cooldown > 0) {
                showTransientBanner("Focus Jukebox settling (${cooldown}s cooldown).")
                return
            }
            if (!StudyVaultRuntimeBus.consumeLockedJukeboxPick()) {
                showTransientBanner("Focus Guard: 3/3 session picks used. Skip, shuffle & repeat stay open.")
                return
            }
            _uiState.update {
                it.copy(jukeboxCooldownSeconds = StudyVaultRuntimeBus.getJukeboxCooldownRemainingSeconds())
            }
        }

        viewModelScope.launch {
            when (val res = spotifyClient.playUri(uri)) {
                is SpotifyApiResult.Success -> {
                    showTransientBanner("Playing $label on Spotify")
                    delay(380L)
                    syncSpotifyPlaybackState()
                }

                is SpotifyApiResult.Error -> {
                    showTransientBanner(res.message)
                }
            }
        }
    }

    // Music & Focus Soundscape controls
    fun toggleMusicPlayPause() {
        val shouldPlay = !StudyVaultRuntimeBus.nowPlaying.value.isPlaying
        viewModelScope.launch {
            if (spotifyClient.isConnected()) {
                val res = spotifyClient.setPlayState(shouldPlay)
                if (res is SpotifyApiResult.Success) {
                    StudyVaultRuntimeBus.updateNowPlaying(
                        StudyVaultRuntimeBus.nowPlaying.value.copy(isPlaying = shouldPlay)
                    )
                    delay(320L)
                    syncSpotifyPlaybackState()
                    return@launch
                } else if (res is SpotifyApiResult.Error && !res.noActiveDevice) {
                    showTransientBanner(res.message)
                }
            }
            mediaController.togglePlayPause()
            delay(180L)
            mediaController.refreshNowPlaying()
        }
    }

    fun skipNextTrack() {
        viewModelScope.launch {
            if (spotifyClient.isConnected()) {
                val res = spotifyClient.skipNext()
                if (res is SpotifyApiResult.Success) {
                    delay(350L)
                    syncSpotifyPlaybackState()
                    return@launch
                }
            }
            mediaController.skipNext()
            delay(220L)
            mediaController.refreshNowPlaying()
        }
    }

    fun skipPreviousTrack() {
        viewModelScope.launch {
            if (spotifyClient.isConnected()) {
                val res = spotifyClient.skipPrevious()
                if (res is SpotifyApiResult.Success) {
                    delay(350L)
                    syncSpotifyPlaybackState()
                    return@launch
                }
            }
            mediaController.skipPrevious()
            delay(220L)
            mediaController.refreshNowPlaying()
        }
    }

    fun seekMusicTo(positionMillis: Long) {
        val clamped = positionMillis.coerceAtLeast(0L)
        StudyVaultRuntimeBus.updateNowPlaying(
            StudyVaultRuntimeBus.nowPlaying.value.copy(positionMillis = clamped)
        )
        viewModelScope.launch {
            if (spotifyClient.isConnected()) {
                val res = spotifyClient.seekTo(clamped)
                if (res is SpotifyApiResult.Success) {
                    delay(300L)
                    syncSpotifyPlaybackState()
                    return@launch
                }
            }
            mediaController.seekTo(clamped)
        }
    }

    fun seekMusicBy(deltaMillis: Long) {
        val current = StudyVaultRuntimeBus.nowPlaying.value
        val target = if (current.durationMillis > 0L) {
            (current.positionMillis + deltaMillis).coerceIn(0L, current.durationMillis)
        } else {
            (current.positionMillis + deltaMillis).coerceAtLeast(0L)
        }
        seekMusicTo(target)
    }

    fun toggleMusicShuffle() {
        val current = StudyVaultRuntimeBus.nowPlaying.value
        val nextShuffle = !current.shuffleEnabled
        viewModelScope.launch {
            if (spotifyClient.isConnected()) {
                when (val res = spotifyClient.setShuffle(nextShuffle)) {
                    is SpotifyApiResult.Success -> {
                        StudyVaultRuntimeBus.updateNowPlaying(current.copy(shuffleEnabled = nextShuffle))
                        showTransientBanner(if (nextShuffle) "Spotify Shuffle ON" else "Spotify Shuffle OFF")
                        return@launch
                    }

                    is SpotifyApiResult.Error -> {
                        if (!res.noActiveDevice) {
                            showTransientBanner(res.message)
                            return@launch
                        }
                    }
                }
            }
            val triggered = mediaController.tryTriggerSystemCustomAction("shuffle")
            StudyVaultRuntimeBus.updateNowPlaying(current.copy(shuffleEnabled = nextShuffle))
            if (!triggered) {
                showTransientBanner("Connect Spotify in Shield & Calls for full shuffle sync.")
            }
        }
    }

    fun cycleMusicRepeat() {
        val current = StudyVaultRuntimeBus.nowPlaying.value
        val nextRepeat: RepeatMode = current.repeatMode.next()
        viewModelScope.launch {
            if (spotifyClient.isConnected()) {
                when (val res = spotifyClient.setRepeat(nextRepeat)) {
                    is SpotifyApiResult.Success -> {
                        StudyVaultRuntimeBus.updateNowPlaying(current.copy(repeatMode = nextRepeat))
                        showTransientBanner("Spotify ${nextRepeat.label}")
                        return@launch
                    }

                    is SpotifyApiResult.Error -> {
                        if (!res.noActiveDevice) {
                            showTransientBanner(res.message)
                            return@launch
                        }
                    }
                }
            }
            val triggered = mediaController.tryTriggerSystemCustomAction("repeat")
            StudyVaultRuntimeBus.updateNowPlaying(current.copy(repeatMode = nextRepeat))
            if (!triggered) {
                showTransientBanner("Connect Spotify in Shield & Calls for full repeat sync.")
            }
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
                gain = gain,
                batterySaver = _uiState.value.batterySaverEnabled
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
                gain = gain,
                batterySaver = _uiState.value.batterySaverEnabled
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
            StudyLockService.updateSoundscape(
                context = appContext,
                type = state.activeSoundscape,
                gain = clamped,
                batterySaver = state.batterySaverEnabled
            )
        }
    }

    // Permitted Calls & VIP Contacts
    fun dialNumberFromVault(
        phoneNumber: String,
        onBeforeLaunchDialer: () -> Unit,
        onLaunchFailed: () -> Unit = {}
    ): Boolean {
        val state = _uiState.value
        val sanitized = phoneNumber.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
        if (sanitized.isBlank()) return false

        val isEmergency = AntiBypassGuard.isEmergencyNumber(sanitized)
        if (state.activeLock.isLocked) {
            if (!state.activeLock.allowCallsDuringLock && !isEmergency) {
                showTransientBanner("Calls are disabled for this session. Emergency 911/112 stays open.")
                return false
            }
            if (state.activeLock.callAllowPolicy == CallAllowPolicy.WHITELIST_ONLY && !isEmergency) {
                val isWhitelisted = state.trustedContacts.any { contact ->
                    contact.bypassEnabled && PhoneNumberMatcher.matchesNumber(sanitized, contact.phoneNumber)
                }
                if (!isWhitelisted) {
                    showTransientBanner("Whitelist-Only mode: only whitelisted contacts and 911/112 can be dialed.")
                    return false
                }
            }
            val cooldown = StudyVaultRuntimeBus.getCallModeCooldownRemainingSeconds()
            if (cooldown > 0 && !isEmergency) {
                showTransientBanner("Call Mode cooling down (${cooldown}s) after unused exit. 911/112 always open.")
                return false
            }
        }

        onBeforeLaunchDialer()
        val launched = shieldController.dialNumber(sanitized)
        if (!launched) {
            onLaunchFailed()
            showTransientBanner("No phone dialer app available on this device.")
        }
        return launched
    }

    fun addTrustedContact(
        name: String,
        phoneNumber: String,
        relationship: String,
        bypassEnabled: Boolean = true
    ) {
        if (name.isBlank() || phoneNumber.isBlank()) return
        viewModelScope.launch {
            repository.addTrustedContact(
                name = name,
                phoneNumber = phoneNumber,
                relationship = relationship,
                bypassEnabled = bypassEnabled
            )
        }
    }

    fun updateTrustedContact(contact: TrustedContactEntity) {
        if (contact.name.isBlank() || contact.phoneNumber.isBlank()) return
        viewModelScope.launch {
            repository.updateTrustedContact(
                id = contact.id,
                name = contact.name,
                phoneNumber = contact.phoneNumber,
                relationship = contact.relationship,
                bypassEnabled = contact.bypassEnabled,
                createdAtMillis = contact.createdAtMillis
            )
        }
    }

    fun toggleTrustedContactBypass(id: Long, enabled: Boolean) {
        viewModelScope.launch {
            repository.setTrustedContactBypassEnabled(id, enabled)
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
