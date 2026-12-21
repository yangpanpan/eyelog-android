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
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class EyeSymptomWidgetProvider : AppWidgetProvider() {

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
        val handled = setOf(
            ACTION_SET_LEFT_ITCH,
            ACTION_SET_RIGHT_ITCH,
            ACTION_CYCLE_LEFT_PAIN,
            ACTION_CYCLE_RIGHT_PAIN,
            ACTION_SAVE,
            ACTION_REFRESH
        )
        if (action in handled) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    when (action) {
                        ACTION_SET_LEFT_ITCH -> {
                            val lv = intent.getIntExtra(EXTRA_LEVEL, 0).coerceIn(0, 3)
                            prefs.edit().putInt(KEY_LEFT_ITCH, lv).apply()
                        }
                        ACTION_SET_RIGHT_ITCH -> {
                            val lv = intent.getIntExtra(EXTRA_LEVEL, 0).coerceIn(0, 3)
                            prefs.edit().putInt(KEY_RIGHT_ITCH, lv).apply()
                        }
                        ACTION_CYCLE_LEFT_PAIN -> {
                            val cur = prefs.getInt(KEY_LEFT_PAIN, 0)
                            prefs.edit().putInt(KEY_LEFT_PAIN, (cur + 1) % 4).apply()
                        }
                        ACTION_CYCLE_RIGHT_PAIN -> {
                            val cur = prefs.getInt(KEY_RIGHT_PAIN, 0)
                            prefs.edit().putInt(KEY_RIGHT_PAIN, (cur + 1) % 4).apply()
                        }
                        ACTION_SAVE -> {
                            val li = prefs.getInt(KEY_LEFT_ITCH, 0)
                            val ri = prefs.getInt(KEY_RIGHT_ITCH, 0)
                            val lp = prefs.getInt(KEY_LEFT_PAIN, 0)
                            val rp = prefs.getInt(KEY_RIGHT_PAIN, 0)
                            val dao = EyeLogDatabase.getInstance(context).eyeLogDao()
                            val repo = EyeLogRepository(dao)
                            val nowTime = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
                            repo.saveSymptom(
                                date = repo.todayDateString(),
                                time = nowTime,
                                leftItch = li,
                                rightItch = ri,
                                leftPain = lp,
                                rightPain = rp,
                                allergyFeeling = null,
                                note = ""
                            )
                            // 保存后自动归零草稿
                            prefs.edit()
                                .putInt(KEY_LEFT_ITCH, 0)
                                .putInt(KEY_RIGHT_ITCH, 0)
                                .putInt(KEY_LEFT_PAIN, 0)
                                .putInt(KEY_RIGHT_PAIN, 0)
                                .apply()
                        }
                    }
                    val manager = AppWidgetManager.getInstance(context)
                    val ids = manager.getAppWidgetIds(
                        ComponentName(context, EyeSymptomWidgetProvider::class.java)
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

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val li = prefs.getInt(KEY_LEFT_ITCH, 0)
        val ri = prefs.getInt(KEY_RIGHT_ITCH, 0)
        val lp = prefs.getInt(KEY_LEFT_PAIN, 0)
        val rp = prefs.getInt(KEY_RIGHT_PAIN, 0)

        val peakText = if (summary.symptomCount == 0) {
            "今日暂无不适"
        } else {
            "峰值 痒L${summary.maxLeftItch}/R${summary.maxRightItch} 痛L${summary.maxLeftPain}/R${summary.maxRightPain} (${summary.symptomCount}条)"
        }

        val openAppPi = PendingIntent.getActivity(
            context,
            400,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val leftItchIds = listOf(R.id.eye_li_0, R.id.eye_li_1, R.id.eye_li_2, R.id.eye_li_3)
        val rightItchIds = listOf(R.id.eye_ri_0, R.id.eye_ri_1, R.id.eye_ri_2, R.id.eye_ri_3)

        for (appWidgetId in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_eye_symptom).apply {
                setOnClickPendingIntent(R.id.eye_title, openAppPi)
                setOnClickPendingIntent(R.id.eye_peak_summary, openAppPi)
                setTextViewText(R.id.eye_peak_summary, peakText)

                leftItchIds.forEachIndexed { level, viewId ->
                    applySeverityStyle(this, viewId, level, selected = (li == level))
                    setOnClickPendingIntent(
                        viewId,
                        levelBroadcastPi(context, ACTION_SET_LEFT_ITCH, level, 410 + level)
                    )
                }

                rightItchIds.forEachIndexed { level, viewId ->
                    applySeverityStyle(this, viewId, level, selected = (ri == level))
                    setOnClickPendingIntent(
                        viewId,
                        levelBroadcastPi(context, ACTION_SET_RIGHT_ITCH, level, 420 + level)
                    )
                }

                setTextViewText(R.id.eye_btn_lp, "左痛 $lp")
                applySeverityStyle(this, R.id.eye_btn_lp, lp, selected = lp > 0)
                setOnClickPendingIntent(
                    R.id.eye_btn_lp,
                    simpleBroadcastPi(context, ACTION_CYCLE_LEFT_PAIN, 430)
                )

                setTextViewText(R.id.eye_btn_rp, "右痛 $rp")
                applySeverityStyle(this, R.id.eye_btn_rp, rp, selected = rp > 0)
                setOnClickPendingIntent(
                    R.id.eye_btn_rp,
                    simpleBroadcastPi(context, ACTION_CYCLE_RIGHT_PAIN, 431)
                )

                setOnClickPendingIntent(
                    R.id.eye_btn_save,
                    simpleBroadcastPi(context, ACTION_SAVE, 440)
                )
            }
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    private fun applySeverityStyle(views: RemoteViews, viewId: Int, level: Int, selected: Boolean) {
        val bgRes = when (level.coerceIn(0, 3)) {
            0 -> if (selected) R.drawable.widget_sev0_selected else R.drawable.widget_sev0_normal
            1 -> if (selected) R.drawable.widget_sev1_selected else R.drawable.widget_sev1_normal
            2 -> if (selected) R.drawable.widget_sev2_selected else R.drawable.widget_sev2_normal
            else -> if (selected) R.drawable.widget_sev3_selected else R.drawable.widget_sev3_normal
        }
        val textColor = if (selected) {
            0xFFFFFFFF.toInt()
        } else {
            when (level.coerceIn(0, 3)) {
                0 -> 0xFF6B7B76.toInt()
                1 -> 0xFF8C6200.toInt()
                2 -> 0xFFB84A00.toInt()
                else -> 0xFFB31B1B.toInt()
            }
        }
        views.setInt(viewId, "setBackgroundResource", bgRes)
        views.setTextColor(viewId, textColor)
    }

    private fun levelBroadcastPi(
        context: Context,
        action: String,
        level: Int,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, EyeSymptomWidgetProvider::class.java).apply {
            this.action = action
            putExtra(EXTRA_LEVEL, level)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun simpleBroadcastPi(
        context: Context,
        action: String,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, EyeSymptomWidgetProvider::class.java).apply {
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
        private const val PREFS_NAME = "eye_symptom_widget_draft"
        private const val KEY_LEFT_ITCH = "li"
        private const val KEY_RIGHT_ITCH = "ri"
        private const val KEY_LEFT_PAIN = "lp"
        private const val KEY_RIGHT_PAIN = "rp"

        const val ACTION_SET_LEFT_ITCH = "com.eyelog.app.widget.EYE_SET_LI"
        const val ACTION_SET_RIGHT_ITCH = "com.eyelog.app.widget.EYE_SET_RI"
        const val ACTION_CYCLE_LEFT_PAIN = "com.eyelog.app.widget.EYE_CYCLE_LP"
        const val ACTION_CYCLE_RIGHT_PAIN = "com.eyelog.app.widget.EYE_CYCLE_RP"
        const val ACTION_SAVE = "com.eyelog.app.widget.EYE_SAVE"
        const val ACTION_REFRESH = "com.eyelog.app.widget.EYE_REFRESH"
        const val EXTRA_LEVEL = "extra_level"

        fun refreshAll(context: Context) {
            val intent = Intent(context, EyeSymptomWidgetProvider::class.java).apply {
                action = ACTION_REFRESH
            }
            context.sendBroadcast(intent)
        }
    }
}
