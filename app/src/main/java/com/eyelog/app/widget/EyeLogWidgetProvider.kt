package com.eyelog.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.eyelog.app.MainActivity
import com.eyelog.app.R
import com.eyelog.app.data.db.EyeLogDatabase
import com.eyelog.app.data.repository.EyeLogRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class EyeLogWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateWidgetsInternal(context, appWidgetManager, appWidgetIds)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (action == ACTION_ADD_REST || action == ACTION_TOGGLE_ANTIHISTAMINE || action == ACTION_REFRESH) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val dao = EyeLogDatabase.getInstance(context).eyeLogDao()
                    val repo = EyeLogRepository(dao)
                    val today = repo.todayDateString()
                    when (action) {
                        ACTION_ADD_REST -> repo.incrementRestCount(today, 1)
                        ACTION_TOGGLE_ANTIHISTAMINE -> repo.toggleAntihistamine(today)
                    }
                    val manager = AppWidgetManager.getInstance(context)
                    val ids = manager.getAppWidgetIds(
                        ComponentName(context, EyeLogWidgetProvider::class.java)
                    )
                    updateWidgetsInternal(context, manager, ids)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    private suspend fun updateWidgetsInternal(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (appWidgetIds.isEmpty()) return
        val dao = EyeLogDatabase.getInstance(context).eyeLogDao()
        val repo = EyeLogRepository(dao)
        val summary = repo.getDaySummaryForWidget()

        val restCount = summary.dailyLife?.restCount ?: 0
        val tookAntihistamine = summary.dailyLife?.tookAntihistamine ?: false
        val statusText = if (summary.symptomCount == 0) {
            "今日暂无不适记录"
        } else {
            "今日峰值：痒 L${summary.maxLeftItch}/R${summary.maxRightItch} · 痛 L${summary.maxLeftPain}/R${summary.maxRightPain}（${summary.symptomCount}条）"
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPi = PendingIntent.getActivity(
            context,
            100,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val logSymptomIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_SYMPTOM_DIALOG, true)
        }
        val logSymptomPi = PendingIntent.getActivity(
            context,
            101,
            logSymptomIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val addRestPi = broadcastPendingIntent(context, ACTION_ADD_REST, 201)
        val toggleAllergyPi = broadcastPendingIntent(context, ACTION_TOGGLE_ANTIHISTAMINE, 202)

        for (appWidgetId in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_eyelog).apply {
                setTextViewText(R.id.widget_rest_badge, "休息 $restCount 次")
                setTextViewText(R.id.widget_status_line, statusText)
                setTextViewText(
                    R.id.widget_btn_antihistamine,
                    if (tookAntihistamine) "抗过敏药: 已吃" else "抗过敏药: 未吃"
                )
                setInt(
                    R.id.widget_btn_antihistamine,
                    "setBackgroundResource",
                    if (tookAntihistamine) R.drawable.widget_btn_active else R.drawable.widget_btn_secondary
                )
                setOnClickPendingIntent(R.id.widget_root, openAppPi)
                setOnClickPendingIntent(R.id.widget_btn_rest_plus, addRestPi)
                setOnClickPendingIntent(R.id.widget_btn_antihistamine, toggleAllergyPi)
                setOnClickPendingIntent(R.id.widget_btn_log_symptom, logSymptomPi)
            }
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    private fun broadcastPendingIntent(
        context: Context,
        action: String,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, EyeLogWidgetProvider::class.java).apply {
            this.action = action
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val ACTION_ADD_REST = "com.eyelog.app.widget.ACTION_ADD_REST"
        const val ACTION_TOGGLE_ANTIHISTAMINE = "com.eyelog.app.widget.ACTION_TOGGLE_ANTIHISTAMINE"
        const val ACTION_REFRESH = "com.eyelog.app.widget.ACTION_REFRESH"

        fun refreshAll(context: Context) {
            val intent = Intent(context, EyeLogWidgetProvider::class.java).apply {
                action = ACTION_REFRESH
            }
            context.sendBroadcast(intent)
        }
    }
}
