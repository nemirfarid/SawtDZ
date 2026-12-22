package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.AudioClipEntity
import com.example.data.model.SavedHookEntity

@Database(
    entities = [AudioClipEntity::class, SavedHookEntity::class],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun audioClipDao(): AudioClipDao
    abstract fun savedHookDao(): SavedHookDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE audio_clips ADD COLUMN sourceKind TEXT NOT NULL DEFAULT 'ai_tts'"
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE audio_clips ADD COLUMN isFavorite INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE audio_clips ADD COLUMN category TEXT NOT NULL DEFAULT 'reels'"
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS saved_hooks (
                        id TEXT NOT NULL PRIMARY KEY,
                        triggerLabel TEXT NOT NULL,
                        viralScore INTEGER NOT NULL,
                        estimatedReadSeconds REAL NOT NULL,
                        visualHeadlineAr TEXT NOT NULL,
                        spokenOpenerAr TEXT NOT NULL,
                        arabizi TEXT NOT NULL,
                        meaningFr TEXT NOT NULL,
                        visualCueFr TEXT NOT NULL,
                        whyItWorksFr TEXT NOT NULL,
                        ctaIdeaFr TEXT NOT NULL,
                        topic TEXT NOT NULL,
                        platformId TEXT NOT NULL,
                        dialectId TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "sawtdz_clips.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
