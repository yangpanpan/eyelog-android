package com.eyelog.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        DailyLifeEntity::class,
        EyeSymptomEntity::class,
        CustomFieldEntity::class,
        CustomFieldValueEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class EyeLogDatabase : RoomDatabase() {
    abstract fun eyeLogDao(): EyeLogDao

    companion object {
        @Volatile
        private var INSTANCE: EyeLogDatabase? = null

        fun getInstance(context: Context): EyeLogDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    EyeLogDatabase::class.java,
                    "eyelog.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
