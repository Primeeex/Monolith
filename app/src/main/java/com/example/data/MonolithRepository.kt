package com.example.data

import kotlinx.coroutines.flow.Flow

class MonolithRepository(
    private val sessionDao: StudySessionDao,
    private val contactDao: TrustedContactDao,
    private val badgeDao: FocusBadgeDao,
    private val lockStateStore: LockStateStore
) {
    val activeLockFlow: Flow<ActiveLockSnapshot> = lockStateStore.snapshotFlow
    val allSessionsFlow: Flow<List<StudySessionEntity>> = sessionDao.getAllSessions()
    val trustedContactsFlow: Flow<List<TrustedContactEntity>> = contactDao.getAllContacts()
    val unlockedBadgesFlow: Flow<List<FocusBadgeEntity>> = badgeDao.getAllUnlockedBadges()

    fun observeSessionsInRange(startMillis: Long, endMillis: Long): Flow<List<StudySessionEntity>> =
        sessionDao.getSessionsInRange(startMillis, endMillis)

    suspend fun getLockSnapshot(): ActiveLockSnapshot = lockStateStore.getSnapshot()

    suspend fun getUnlockedBadgesSnapshot(): List<FocusBadgeEntity> =
        badgeDao.getUnlockedBadgesSnapshot()

    /**
     * Inserts newly earned Focus Badges using IGNORE conflict resolution and returns
     * only the badges that were genuinely persisted for the first time (rowId != -1L),
     * preventing duplicate XP awards across concurrent completion paths.
     */
    suspend fun persistNewlyUnlockedBadges(badges: List<FocusBadgeEntity>): List<FocusBadgeEntity> {
        if (badges.isEmpty()) return emptyList()
        val rowIds = badgeDao.insertUnlockedBadges(badges)
        return badges.filterIndexed { index, _ ->
            rowIds.getOrElse(index) { -1L } != -1L
        }
    }

    suspend fun activateLock(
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
        lockStateStore.saveActiveLock(
            startEpochMillis = startEpochMillis,
            endEpochMillis = endEpochMillis,
            plannedMinutes = plannedMinutes,
            breakMinutes = breakMinutes,
            intention = intention,
            tasks = tasks,
            strictnessMode = strictnessMode,
            partnerPinHash = partnerPinHash,
            noEmergencyEnd = noEmergencyEnd,
            allowMusicDuringLock = allowMusicDuringLock,
            allowCallsDuringLock = allowCallsDuringLock,
            ambientNoiseEnabled = ambientNoiseEnabled,
            selectedSoundscape = selectedSoundscape,
            ambientNoiseVolume = ambientNoiseVolume,
            previousInterruptionFilter = previousInterruptionFilter,
            focusQuote = focusQuote,
            monotonicEndRealtimeMillis = monotonicEndRealtimeMillis,
            lockBootCount = lockBootCount
        )
    }

    suspend fun clearLock() = lockStateStore.clearActiveLock()

    suspend fun updateTasks(tasks: List<StudyTask>) = lockStateStore.updateTasks(tasks)

    suspend fun recordLeaveAttempt() = lockStateStore.incrementLeaveAttempts()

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
        lockStateStore.updatePreferences(
            noEmergencyEnd = noEmergencyEnd,
            allowMusicDuringLock = allowMusicDuringLock,
            allowCallsDuringLock = allowCallsDuringLock,
            overlayLockEnabled = overlayLockEnabled,
            pinScreenEnabled = pinScreenEnabled,
            keepScreenOn = keepScreenOn,
            callAllowPolicy = callAllowPolicy,
            strictnessMode = strictnessMode,
            ambientNoiseEnabled = ambientNoiseEnabled,
            selectedSoundscape = selectedSoundscape,
            ambientNoiseVolume = ambientNoiseVolume,
            dailyTargetMinutes = dailyTargetMinutes,
            batterySaverEnabled = batterySaverEnabled
        )
    }

    suspend fun updateReminderSchedule(schedule: StudyReminderSchedule) {
        lockStateStore.updateReminderSchedule(schedule)
    }

    suspend fun addBonusFocusXp(delta: Int) {
        lockStateStore.addBonusFocusXp(delta)
    }

    suspend fun updateFocusQuote(quote: StudyQuote) {
        lockStateStore.updateFocusQuote(quote)
    }

    suspend fun updateCustomTheme(config: CustomThemeConfig) {
        lockStateStore.updateCustomTheme(config)
    }

    suspend fun hasSessionSince(sinceMillis: Long): Boolean {
        return sessionDao.countSessionsSince(sinceMillis) > 0
    }

    suspend fun recordCompletedSession(session: StudySessionEntity): Long {
        return sessionDao.insertSession(session)
    }

    suspend fun deleteSession(id: Long) = sessionDao.deleteSessionById(id)

    suspend fun addTrustedContact(
        name: String,
        phoneNumber: String,
        relationship: String,
        bypassEnabled: Boolean = true
    ): Long {
        return contactDao.insertContact(
            TrustedContactEntity(
                name = name.trim(),
                phoneNumber = phoneNumber.trim(),
                relationship = relationship.trim().ifBlank { "Trusted" },
                bypassEnabled = bypassEnabled
            )
        )
    }

    suspend fun updateTrustedContact(
        id: Long,
        name: String,
        phoneNumber: String,
        relationship: String,
        bypassEnabled: Boolean,
        createdAtMillis: Long
    ) {
        contactDao.updateContact(
            TrustedContactEntity(
                id = id,
                name = name.trim(),
                phoneNumber = phoneNumber.trim(),
                relationship = relationship.trim().ifBlank { "Trusted" },
                createdAtMillis = createdAtMillis,
                bypassEnabled = bypassEnabled
            )
        )
    }

    suspend fun setTrustedContactBypassEnabled(id: Long, enabled: Boolean) {
        contactDao.setBypassEnabled(id, enabled)
    }

    suspend fun deleteTrustedContact(id: Long) = contactDao.deleteContactById(id)
}
