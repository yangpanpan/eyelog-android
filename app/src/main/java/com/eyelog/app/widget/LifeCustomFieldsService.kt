package com.eyelog.app.widget

import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.eyelog.app.R
import com.eyelog.app.data.db.CustomFieldEntity
import com.eyelog.app.data.db.CustomFieldValueEntity
import com.eyelog.app.data.db.EyeLogDatabase
import com.eyelog.app.data.model.CustomFieldType
import com.eyelog.app.data.repository.EyeLogRepository
import kotlinx.coroutines.runBlocking

class LifeCustomFieldsService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        return LifeCustomFieldsFactory(applicationContext)
    }
}

private class LifeCustomFieldsFactory(
    private val context: Context
) : RemoteViewsService.RemoteViewsFactory {

    private var items: List<Pair<CustomFieldEntity, CustomFieldValueEntity?>> = emptyList()

    override fun onCreate() {}

    override fun onDataSetChanged() {
        items = runBlocking {
            val dao = EyeLogDatabase.getInstance(context).eyeLogDao()
            val repo = EyeLogRepository(dao)
            repo.getWidgetCustomFieldItems()
        }
    }

    override fun onDestroy() {
        items = emptyList()
    }

    override fun getCount(): Int = items.size

    override fun getViewAt(position: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_life_custom_item)
        if (position !in items.indices) return views

        val (field, value) = items[position]
        views.setTextViewText(R.id.custom_item_name, field.name)

        val (valueText, isHighlighted) = when (field.fieldType) {
            CustomFieldType.BOOLEAN -> {
                val checked = value?.boolValue == true
                (if (checked) "✓ 是" else "否") to checked
            }
            CustomFieldType.COUNTER -> {
                val count = value?.intValue ?: 0
                ("${count} 次  +1") to (count > 0)
            }
            CustomFieldType.CHOICE -> {
                val selected = value?.choiceValue
                (selected ?: "点此选择") to (selected != null)
            }
        }

        views.setTextViewText(R.id.custom_item_value, valueText)
        views.setInt(
            R.id.custom_item_root,
            "setBackgroundResource",
            if (isHighlighted) R.drawable.widget_btn_active else R.drawable.widget_btn_secondary
        )

        val fillInIntent = Intent().apply {
            putExtra(LifeWidgetProvider.EXTRA_CUSTOM_FIELD_ID, field.id)
            putExtra(LifeWidgetProvider.EXTRA_CUSTOM_FIELD_TYPE, field.type)
        }
        views.setOnClickFillInIntent(R.id.custom_item_root, fillInIntent)
        return views
    }

    override fun getLoadingView(): RemoteViews? = null
    override fun getViewTypeCount(): Int = 1
    override fun getItemId(position: Int): Long = items.getOrNull(position)?.first?.id ?: position.toLong()
    override fun hasStableIds(): Boolean = true
}
