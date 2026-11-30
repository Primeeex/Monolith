package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        StudySessionEntity::class,
        TrustedContactEntity::class,
        FocusBadgeEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class MonolithDatabase : RoomDatabase() {
    abstract fun studySessionDao(): StudySessionDao
    abstract fun trustedContactDao(): TrustedContactDao
    abstract fun focusBadgeDao(): FocusBadgeDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `focus_badges` (
                        `badgeId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `rarity` TEXT NOT NULL,
                        `unlockedAtMillis` INTEGER NOT NULL,
                        `unlockedStreakDays` INTEGER NOT NULL,
                        `bonusXpAwarded` INTEGER NOT NULL,
                        PRIMARY KEY(`badgeId`)
                    )
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var INSTANCE: MonolithDatabase? = null

        fun getInstance(context: Context): MonolithDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MonolithDatabase::class.java,
                    "monolith_study_vault.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
