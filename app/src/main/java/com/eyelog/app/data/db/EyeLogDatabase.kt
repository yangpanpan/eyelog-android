package com.eyelog.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        DailyLifeEntity::class,
        EyeSymptomEntity::class,
        CustomFieldEntity::class,
        CustomFieldValueEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class EyeLogDatabase : RoomDatabase() {
    abstract fun eyeLogDao(): EyeLogDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE custom_fields ADD COLUMN showOnWidget INTEGER NOT NULL DEFAULT 1")
            }
        }

        @Volatile
        private var INSTANCE: EyeLogDatabase? = null

        fun getInstance(context: Context): EyeLogDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    EyeLogDatabase::class.java,
                    "eyelog.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
