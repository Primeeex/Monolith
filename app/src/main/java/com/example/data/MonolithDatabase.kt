package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [StudySessionEntity::class, TrustedContactEntity::class],
    version = 1,
    exportSchema = false
)
abstract class MonolithDatabase : RoomDatabase() {
    abstract fun studySessionDao(): StudySessionDao
    abstract fun trustedContactDao(): TrustedContactDao

    companion object {
        @Volatile
        private var INSTANCE: MonolithDatabase? = null

        fun getInstance(context: Context): MonolithDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MonolithDatabase::class.java,
                    "monolith_study_vault.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
