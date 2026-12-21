package com.eyelog.app.data.backup

import com.eyelog.app.data.db.CustomFieldEntity
import com.eyelog.app.data.db.CustomFieldValueEntity
import com.eyelog.app.data.db.DailyLifeEntity
import com.eyelog.app.data.db.EyeLogDao
import com.eyelog.app.data.db.EyeSymptomEntity
import org.json.JSONArray
import org.json.JSONObject

data class BackupImportResult(
    val dailyLifeCount: Int,
    val symptomCount: Int,
    val customFieldCount: Int,
    val customValueCount: Int
)

class BackupManager(private val dao: EyeLogDao) {

    suspend fun exportToJson(): String {
        val dailyLife = dao.getAllDailyLifeOnce()
        val symptoms = dao.getAllSymptomsOnce()
        val customFields = dao.getAllCustomFieldsOnce()
        val customValues = dao.getAllCustomValuesOnce()

        val root = JSONObject().apply {
            put("schemaVersion", 2)
            put("exportedAt", System.currentTimeMillis())

            put("dailyLife", JSONArray().apply {
                dailyLife.forEach { item ->
                    put(JSONObject().apply {
                        put("date", item.date)
                        put("eyeUsageLevel", item.eyeUsageLevel ?: JSONObject.NULL)
                        put("restCount", item.restCount)
                        put("tookAntihistamine", item.tookAntihistamine)
                        put("lastNightSleepTime", item.lastNightSleepTime ?: JSONObject.NULL)
                        put("updatedAt", item.updatedAt)
                    })
                }
            })

            put("eyeSymptoms", JSONArray().apply {
                symptoms.forEach { item ->
                    put(JSONObject().apply {
                        put("date", item.date)
                        put("time", item.time)
                        put("leftItch", item.leftItch)
                        put("rightItch", item.rightItch)
                        put("leftPain", item.leftPain)
                        put("rightPain", item.rightPain)
                        put("allergyFeeling", item.allergyFeeling ?: JSONObject.NULL)
                        put("note", item.note)
                        put("createdAt", item.createdAt)
                    })
                }
            })

            put("customFields", JSONArray().apply {
                customFields.forEach { item ->
                    put(JSONObject().apply {
                        put("id", item.id)
                        put("name", item.name)
                        put("type", item.type)
                        put("optionsSerialized", item.optionsSerialized)
                        put("isActive", item.isActive)
                        put("showOnWidget", item.showOnWidget)
                        put("sortOrder", item.sortOrder)
                    })
                }
            })

            put("customFieldValues", JSONArray().apply {
                customValues.forEach { item ->
                    put(JSONObject().apply {
                        put("date", item.date)
                        put("fieldId", item.fieldId)
                        put("boolValue", item.boolValue ?: JSONObject.NULL)
                        put("intValue", item.intValue ?: JSONObject.NULL)
                        put("choiceValue", item.choiceValue ?: JSONObject.NULL)
                    })
                }
            })
        }

        return root.toString(2)
    }

    suspend fun importFromJson(jsonText: String): BackupImportResult {
        val root = JSONObject(jsonText)

        // 1. 导入自定义字段并建立 oldId -> newId 映射（同名同类型自动复用，避免重复创建）
        val existingFields = dao.getAllCustomFieldsOnce()
        val fieldIdMap = mutableMapOf<Long, Long>()
        val fieldsArray = root.optJSONArray("customFields") ?: JSONArray()
        var importedFieldCount = 0

        for (i in 0 until fieldsArray.length()) {
            val obj = fieldsArray.getJSONObject(i)
            val oldId = obj.optLong("id", -1L)
            val name = obj.optString("name", "").trim()
            val type = obj.optString("type", "BOOLEAN")
            if (name.isEmpty()) continue

            val existing = existingFields.firstOrNull { it.name == name && it.type == type }
            val newId = if (existing != null) {
                existing.id
            } else {
                dao.insertCustomField(
                    CustomFieldEntity(
                        name = name,
                        type = type,
                        optionsSerialized = obj.optString("optionsSerialized", ""),
                        isActive = obj.optBoolean("isActive", true),
                        showOnWidget = obj.optBoolean("showOnWidget", true),
                        sortOrder = obj.optInt("sortOrder", dao.getNextSortOrder())
                    )
                )
            }
            if (oldId > 0) fieldIdMap[oldId] = newId
            importedFieldCount++
        }

        // 2. 导入每日生活状态
        val lifeArray = root.optJSONArray("dailyLife") ?: JSONArray()
        var importedLifeCount = 0
        for (i in 0 until lifeArray.length()) {
            val obj = lifeArray.getJSONObject(i)
            val date = obj.optString("date", "").trim()
            if (date.isEmpty()) continue
            dao.upsertDailyLife(
                DailyLifeEntity(
                    date = date,
                    eyeUsageLevel = obj.optNullableString("eyeUsageLevel"),
                    restCount = obj.optInt("restCount", 0).coerceAtLeast(0),
                    tookAntihistamine = obj.optBoolean("tookAntihistamine", false),
                    lastNightSleepTime = obj.optNullableString("lastNightSleepTime"),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                )
            )
            importedLifeCount++
        }

        // 3. 导入眼睛症状（按 date+time+4项等级+note 去重，避免重复导入产生重复条）
        val existingSymptoms = dao.getAllSymptomsOnce()
        val existingKeys = existingSymptoms.map {
            "${it.date}|${it.time}|${it.leftItch}|${it.rightItch}|${it.leftPain}|${it.rightPain}|${it.note}"
        }.toMutableSet()

        val symptomsArray = root.optJSONArray("eyeSymptoms") ?: JSONArray()
        var importedSymptomCount = 0
        for (i in 0 until symptomsArray.length()) {
            val obj = symptomsArray.getJSONObject(i)
            val date = obj.optString("date", "").trim()
            val time = obj.optString("time", "00:00").trim()
            if (date.isEmpty()) continue
            val li = obj.optInt("leftItch", 0).coerceIn(0, 3)
            val ri = obj.optInt("rightItch", 0).coerceIn(0, 3)
            val lp = obj.optInt("leftPain", 0).coerceIn(0, 3)
            val rp = obj.optInt("rightPain", 0).coerceIn(0, 3)
            val note = obj.optString("note", "")
            val key = "$date|$time|$li|$ri|$lp|$rp|$note"
            if (existingKeys.add(key)) {
                dao.upsertSymptom(
                    EyeSymptomEntity(
                        date = date,
                        time = time,
                        leftItch = li,
                        rightItch = ri,
                        leftPain = lp,
                        rightPain = rp,
                        allergyFeeling = obj.optNullableString("allergyFeeling"),
                        note = note,
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                    )
                )
                importedSymptomCount++
            }
        }

        // 4. 导入自定义字段值
        val valuesArray = root.optJSONArray("customFieldValues") ?: JSONArray()
        var importedValueCount = 0
        for (i in 0 until valuesArray.length()) {
            val obj = valuesArray.getJSONObject(i)
            val date = obj.optString("date", "").trim()
            val oldFieldId = obj.optLong("fieldId", -1L)
            val mappedFieldId = fieldIdMap[oldFieldId] ?: continue
            if (date.isEmpty()) continue
            dao.upsertCustomValue(
                CustomFieldValueEntity(
                    date = date,
                    fieldId = mappedFieldId,
                    boolValue = if (obj.isNull("boolValue")) null else obj.optBoolean("boolValue"),
                    intValue = if (obj.isNull("intValue")) null else obj.optInt("intValue"),
                    choiceValue = obj.optNullableString("choiceValue")
                )
            )
            importedValueCount++
        }

        return BackupImportResult(
            dailyLifeCount = importedLifeCount,
            symptomCount = importedSymptomCount,
            customFieldCount = importedFieldCount,
            customValueCount = importedValueCount
        )
    }

    private fun JSONObject.optNullableString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        val v = optString(key, "")
        return v.ifBlank { null }
    }
}
