package com.example.data

import kotlinx.coroutines.flow.Flow

class MonolithRepository(
    private val sessionDao: StudySessionDao,
    private val contactDao: TrustedContactDao,
    private val lockStateStore: LockStateStore
) {
    val activeLockFlow: Flow<ActiveLockSnapshot> = lockStateStore.snapshotFlow
    val allSessionsFlow: Flow<List<StudySessionEntity>> = sessionDao.getAllSessions()
    val trustedContactsFlow: Flow<List<TrustedContactEntity>> = contactDao.getAllContacts()

    suspend fun getLockSnapshot(): ActiveLockSnapshot = lockStateStore.getSnapshot()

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
        focusQuote: StudyQuote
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
            focusQuote = focusQuote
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
        dailyTargetMinutes: Int? = null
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
            dailyTargetMinutes = dailyTargetMinutes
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

    suspend fun hasSessionSince(sinceMillis: Long): Boolean {
        return sessionDao.countSessionsSince(sinceMillis) > 0
    }

    suspend fun recordCompletedSession(session: StudySessionEntity): Long {
        return sessionDao.insertSession(session)
    }

    suspend fun deleteSession(id: Long) = sessionDao.deleteSessionById(id)

    suspend fun addTrustedContact(name: String, phoneNumber: String, relationship: String): Long {
        return contactDao.insertContact(
            TrustedContactEntity(
                name = name.trim(),
                phoneNumber = phoneNumber.trim(),
                relationship = relationship.trim().ifBlank { "Trusted" }
            )
        )
    }

    suspend fun deleteTrustedContact(id: Long) = contactDao.deleteContactById(id)
}
