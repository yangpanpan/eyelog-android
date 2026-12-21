package com.eyelog.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import com.eyelog.app.MainActivity
import com.eyelog.app.R
import com.eyelog.app.data.db.EyeLogDatabase
import com.eyelog.app.data.model.CustomFieldType
import com.eyelog.app.data.model.EyeUsageLevel
import com.eyelog.app.data.repository.EyeLogRepository
import com.eyelog.app.domain.TriggerAnalyzer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class LifeWidgetProvider : AppWidgetProvider() {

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
        val handledActions = setOf(
            ACTION_ADD_REST,
            ACTION_MINUS_REST,
            ACTION_TOGGLE_ANTIHISTAMINE,
            ACTION_SET_USAGE,
            ACTION_CUSTOM_ITEM_CLICK,
            ACTION_REFRESH
        )
        if (action in handledActions) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val dao = EyeLogDatabase.getInstance(context).eyeLogDao()
                    val repo = EyeLogRepository(dao)
                    val today = repo.todayDateString()
                    when (action) {
                        ACTION_ADD_REST -> repo.incrementRestCount(today, 1)
                        ACTION_MINUS_REST -> repo.incrementRestCount(today, -1)
                        ACTION_TOGGLE_ANTIHISTAMINE -> repo.toggleAntihistamine(today)
                        ACTION_SET_USAGE -> {
                            val levelName = intent.getStringExtra(EXTRA_USAGE_LEVEL)
                            val target = EyeUsageLevel.fromName(levelName)
                            val current = EyeUsageLevel.fromName(dao.getDailyLife(today)?.eyeUsageLevel)
                            repo.setEyeUsageLevel(today, if (current == target) null else target)
                        }
                        ACTION_CUSTOM_ITEM_CLICK -> {
                            val fieldId = intent.getLongExtra(EXTRA_CUSTOM_FIELD_ID, -1L)
                            val type = CustomFieldType.fromName(intent.getStringExtra(EXTRA_CUSTOM_FIELD_TYPE))
                            if (fieldId > 0) {
                                when (type) {
                                    CustomFieldType.BOOLEAN -> repo.toggleCustomBool(today, fieldId)
                                    CustomFieldType.COUNTER -> repo.incrementCustomCounter(today, fieldId, 1)
                                    CustomFieldType.CHOICE -> repo.cycleCustomChoice(today, fieldId)
                                }
                            }
                        }
                    }
                    val manager = AppWidgetManager.getInstance(context)
                    val ids = manager.getAppWidgetIds(
                        ComponentName(context, LifeWidgetProvider::class.java)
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

        val life = summary.dailyLife
        val restCount = life?.restCount ?: 0
        val tookAntihistamine = life?.tookAntihistamine ?: false
        val usage = EyeUsageLevel.fromName(life?.eyeUsageLevel)
        val sleepTime = life?.lastNightSleepTime
        val isLateSleep = TriggerAnalyzer.isLateSleep(sleepTime) == true

        val openAppPi = PendingIntent.getActivity(
            context,
            300,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val openSleepPickerPi = PendingIntent.getActivity(
            context,
            301,
            Intent(context, SleepQuickPickerActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val addRestPi = broadcastPi(context, ACTION_ADD_REST, 310)
        val minusRestPi = broadcastPi(context, ACTION_MINUS_REST, 311)
        val toggleAllergyPi = broadcastPi(context, ACTION_TOGGLE_ANTIHISTAMINE, 312)

        val usageButtons = listOf(
            R.id.life_btn_usage_1 to EyeUsageLevel.UNDER_4H,
            R.id.life_btn_usage_2 to EyeUsageLevel.HOURS_4_TO_8,
            R.id.life_btn_usage_3 to EyeUsageLevel.HOURS_8_TO_12,
            R.id.life_btn_usage_4 to EyeUsageLevel.OVER_12H
        )

        val customClickTemplatePi = PendingIntent.getBroadcast(
            context,
            320,
            Intent(context, LifeWidgetProvider::class.java).apply {
                action = ACTION_CUSTOM_ITEM_CLICK
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )

        for (appWidgetId in appWidgetIds) {
            val serviceIntent = Intent(context, LifeCustomFieldsService::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
            }

            val views = RemoteViews(context.packageName, R.layout.widget_life).apply {
                setOnClickPendingIntent(R.id.life_title, openAppPi)
                setOnClickPendingIntent(R.id.life_btn_sleep, openSleepPickerPi)
                setTextViewText(
                    R.id.life_btn_sleep,
                    when {
                        sleepTime == null -> "昨晚入睡: 未记"
                        isLateSleep -> "入睡 $sleepTime 熬夜"
                        else -> "入睡 $sleepTime"
                    }
                )
                setInt(
                    R.id.life_btn_sleep,
                    "setBackgroundResource",
                    if (isLateSleep) R.drawable.widget_btn_active else R.drawable.widget_btn_secondary
                )

                setTextViewText(R.id.life_btn_rest_plus, "休息 $restCount 次  +1")
                setOnClickPendingIntent(R.id.life_btn_rest_plus, addRestPi)
                setOnClickPendingIntent(R.id.life_btn_rest_minus, minusRestPi)

                setTextViewText(
                    R.id.life_btn_antihistamine,
                    if (tookAntihistamine) "抗过敏药: 已吃" else "抗过敏药: 未吃"
                )
                setInt(
                    R.id.life_btn_antihistamine,
                    "setBackgroundResource",
                    if (tookAntihistamine) R.drawable.widget_btn_active else R.drawable.widget_btn_secondary
                )
                setOnClickPendingIntent(R.id.life_btn_antihistamine, toggleAllergyPi)

                usageButtons.forEachIndexed { idx, (viewId, level) ->
                    val selected = usage == level
                    setInt(
                        viewId,
                        "setBackgroundResource",
                        if (selected) R.drawable.widget_btn_primary else R.drawable.widget_btn_secondary
                    )
                    setTextColor(viewId, if (selected) 0xFFFFFFFF.toInt() else 0xFF192421.toInt())
                    val pi = PendingIntent.getBroadcast(
                        context,
                        330 + idx,
                        Intent(context, LifeWidgetProvider::class.java).apply {
                            action = ACTION_SET_USAGE
                            putExtra(EXTRA_USAGE_LEVEL, level.name)
                        },
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    setOnClickPendingIntent(viewId, pi)
                }

                setRemoteAdapter(R.id.life_custom_list, serviceIntent)
                setEmptyView(R.id.life_custom_list, R.id.life_custom_empty)
                setPendingIntentTemplate(R.id.life_custom_list, customClickTemplatePi)
            }

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
        @Suppress("DEPRECATION")
        appWidgetManager.notifyAppWidgetViewDataChanged(appWidgetIds, R.id.life_custom_list)
    }

    private fun broadcastPi(context: Context, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, LifeWidgetProvider::class.java).apply {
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
        const val ACTION_ADD_REST = "com.eyelog.app.widget.LIFE_ADD_REST"
        const val ACTION_MINUS_REST = "com.eyelog.app.widget.LIFE_MINUS_REST"
        const val ACTION_TOGGLE_ANTIHISTAMINE = "com.eyelog.app.widget.LIFE_TOGGLE_ANTIHISTAMINE"
        const val ACTION_SET_USAGE = "com.eyelog.app.widget.LIFE_SET_USAGE"
        const val ACTION_CUSTOM_ITEM_CLICK = "com.eyelog.app.widget.LIFE_CUSTOM_ITEM_CLICK"
        const val ACTION_REFRESH = "com.eyelog.app.widget.LIFE_REFRESH"

        const val EXTRA_USAGE_LEVEL = "extra_usage_level"
        const val EXTRA_CUSTOM_FIELD_ID = "extra_custom_field_id"
        const val EXTRA_CUSTOM_FIELD_TYPE = "extra_custom_field_type"

        fun refreshAll(context: Context) {
            val intent = Intent(context, LifeWidgetProvider::class.java).apply {
                action = ACTION_REFRESH
            }
            context.sendBroadcast(intent)
        }
    }
}
