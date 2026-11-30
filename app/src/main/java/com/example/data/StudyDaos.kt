package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface StudySessionDao {
    @Query("SELECT * FROM study_sessions ORDER BY completedAtMillis DESC")
    fun getAllSessions(): Flow<List<StudySessionEntity>>

    @Query(
        "SELECT * FROM study_sessions " +
            "WHERE completedAtMillis >= :startMillis AND completedAtMillis < :endMillis " +
            "ORDER BY completedAtMillis ASC"
    )
    fun getSessionsInRange(startMillis: Long, endMillis: Long): Flow<List<StudySessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: StudySessionEntity): Long

    @Query("SELECT COUNT(*) FROM study_sessions WHERE startedAtMillis >= :sinceMillis OR completedAtMillis >= :sinceMillis")
    suspend fun countSessionsSince(sinceMillis: Long): Int

    @Query("DELETE FROM study_sessions WHERE id = :id")
    suspend fun deleteSessionById(id: Long)
}

@Dao
interface TrustedContactDao {
    @Query("SELECT * FROM trusted_contacts ORDER BY name ASC")
    fun getAllContacts(): Flow<List<TrustedContactEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContact(contact: TrustedContactEntity): Long

    @Query("DELETE FROM trusted_contacts WHERE id = :id")
    suspend fun deleteContactById(id: Long)
}

@Dao
interface FocusBadgeDao {
    @Query("SELECT * FROM focus_badges ORDER BY unlockedAtMillis DESC")
    fun getAllUnlockedBadges(): Flow<List<FocusBadgeEntity>>

    @Query("SELECT * FROM focus_badges")
    suspend fun getUnlockedBadgesSnapshot(): List<FocusBadgeEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertUnlockedBadges(badges: List<FocusBadgeEntity>): List<Long>

    @Query("SELECT COUNT(*) FROM focus_badges")
    fun observeUnlockedCount(): Flow<Int>
}
