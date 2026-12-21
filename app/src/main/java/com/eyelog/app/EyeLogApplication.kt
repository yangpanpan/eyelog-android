package com.eyelog.app

import android.app.Application
import com.eyelog.app.data.db.EyeLogDatabase
import com.eyelog.app.data.repository.EyeLogRepository
import com.eyelog.app.widget.EyeSymptomWidgetProvider
import com.eyelog.app.widget.LifeWidgetProvider

class EyeLogApplication : Application() {

    lateinit var database: EyeLogDatabase
        private set

    lateinit var repository: EyeLogRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = EyeLogDatabase.getInstance(this)
        repository = EyeLogRepository(
            dao = database.eyeLogDao(),
            onTodayDataChanged = {
                LifeWidgetProvider.refreshAll(this)
                EyeSymptomWidgetProvider.refreshAll(this)
            }
        )
    }
}
