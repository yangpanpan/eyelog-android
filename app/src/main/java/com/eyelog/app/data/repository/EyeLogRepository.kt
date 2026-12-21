package com.eyelog.app.data.repository

import com.eyelog.app.data.backup.BackupImportResult
import com.eyelog.app.data.backup.BackupManager
import com.eyelog.app.data.db.CustomFieldEntity
import com.eyelog.app.data.db.CustomFieldValueEntity
import com.eyelog.app.data.db.DailyLifeEntity
import com.eyelog.app.data.db.EyeLogDao
import com.eyelog.app.data.db.EyeSymptomEntity
import com.eyelog.app.data.model.AllergyFeeling
import com.eyelog.app.data.model.CustomFieldType
import com.eyelog.app.data.model.EyeUsageLevel
import com.eyelog.app.domain.DayRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate

class EyeLogRepository(
    private val dao: EyeLogDao,
    private val onTodayDataChanged: () -> Unit = {}
) {

    fun todayDateString(): String = LocalDate.now().toString()

    fun observeDayRecord(date: String): Flow<DayRecord> {
        return combine(
            dao.observeDailyLife(date),
            dao.observeSymptomsForDate(date),
            dao.observeCustomValuesForDate(date)
        ) { life, symptoms, customVals ->
            DayRecord(
                date = date,
                dailyLife = life,
                symptoms = symptoms,
                customValues = customVals.associateBy { it.fieldId }
            )
        }
    }

    fun observeAllDayRecords(): Flow<List<DayRecord>> {
        return combine(
            dao.observeAllDailyLife(),
            dao.observeAllSymptoms(),
            dao.observeAllCustomValues()
        ) { lifeList, symptomsList, customValuesList ->
            val lifeMap = lifeList.associateBy { it.date }
            val symptomMap = symptomsList.groupBy { it.date }
            val customMap = customValuesList.groupBy { it.date }

            val allDates = (lifeMap.keys + symptomMap.keys + customMap.keys)
                .distinct()
                .sortedDescending()

            allDates.map { date ->
                DayRecord(
                    date = date,
                    dailyLife = lifeMap[date],
                    symptoms = symptomMap[date].orEmpty().sortedWith(compareBy({ it.time }, { it.id })),
                    customValues = customMap[date].orEmpty().associateBy { it.fieldId }
                )
            }
        }
    }

    fun observeAllCustomFields(): Flow<List<CustomFieldEntity>> = dao.observeAllCustomFields()

    fun observeActiveCustomFields(): Flow<List<CustomFieldEntity>> = dao.observeActiveCustomFields()

    suspend fun getDaySummaryForWidget(date: String = todayDateString()): DayRecord {
        val life = dao.getDailyLife(date)
        val symptoms = dao.getSymptomsForDate(date)
        return DayRecord(
            date = date,
            dailyLife = life,
            symptoms = symptoms,
            customValues = emptyMap()
        )
    }

    private fun notifyIfToday(date: String) {
        if (date == todayDateString()) {
            onTodayDataChanged()
        }
    }

    suspend fun incrementRestCount(date: String, delta: Int) {
        val current = dao.getDailyLife(date) ?: DailyLifeEntity(date = date)
        val nextCount = (current.restCount + delta).coerceAtLeast(0)
        dao.upsertDailyLife(
            current.copy(
                restCount = nextCount,
                updatedAt = System.currentTimeMillis()
            )
        )
        notifyIfToday(date)
    }

    suspend fun setEyeUsageLevel(date: String, level: EyeUsageLevel?) {
        val current = dao.getDailyLife(date) ?: DailyLifeEntity(date = date)
        dao.upsertDailyLife(
            current.copy(
                eyeUsageLevel = level?.name,
                updatedAt = System.currentTimeMillis()
            )
        )
        notifyIfToday(date)
    }

    suspend fun setAntihistamine(date: String, took: Boolean) {
        val current = dao.getDailyLife(date) ?: DailyLifeEntity(date = date)
        dao.upsertDailyLife(
            current.copy(
                tookAntihistamine = took,
                updatedAt = System.currentTimeMillis()
            )
        )
        notifyIfToday(date)
    }

    suspend fun toggleAntihistamine(date: String): Boolean {
        val current = dao.getDailyLife(date) ?: DailyLifeEntity(date = date)
        val next = !current.tookAntihistamine
        dao.upsertDailyLife(
            current.copy(
                tookAntihistamine = next,
                updatedAt = System.currentTimeMillis()
            )
        )
        notifyIfToday(date)
        return next
    }

    suspend fun setLastNightSleepTime(date: String, time: String?) {
        val current = dao.getDailyLife(date) ?: DailyLifeEntity(date = date)
        dao.upsertDailyLife(
            current.copy(
                lastNightSleepTime = time,
                updatedAt = System.currentTimeMillis()
            )
        )
        notifyIfToday(date)
    }

    suspend fun saveSymptom(
        id: Long = 0L,
        date: String,
        time: String,
        leftItch: Int,
        rightItch: Int,
        leftPain: Int,
        rightPain: Int,
        allergyFeeling: AllergyFeeling?,
        note: String
    ): Long {
        val entity = EyeSymptomEntity(
            id = id,
            date = date,
            time = time,
            leftItch = leftItch.coerceIn(0, 3),
            rightItch = rightItch.coerceIn(0, 3),
            leftPain = leftPain.coerceIn(0, 3),
            rightPain = rightPain.coerceIn(0, 3),
            allergyFeeling = allergyFeeling?.name,
            note = note.trim(),
            createdAt = System.currentTimeMillis()
        )
        val savedId = dao.upsertSymptom(entity)
        // 确保 daily_life 表也有当天记录，方便统一统计
        if (dao.getDailyLife(date) == null) {
            dao.upsertDailyLife(DailyLifeEntity(date = date))
        }
        notifyIfToday(date)
        return savedId
    }

    suspend fun deleteSymptom(date: String, id: Long) {
        dao.deleteSymptomById(id)
        notifyIfToday(date)
    }

    suspend fun addCustomField(
        name: String,
        type: CustomFieldType,
        options: List<String> = emptyList()
    ): Long {
        val cleanedName = name.trim()
        require(cleanedName.isNotEmpty()) { "状态名称不能为空" }
        val cleanedOptions = if (type == CustomFieldType.CHOICE) {
            options.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        } else {
            emptyList()
        }
        val order = dao.getNextSortOrder()
        return dao.insertCustomField(
            CustomFieldEntity(
                name = cleanedName,
                type = type.name,
                optionsSerialized = cleanedOptions.joinToString("\n"),
                isActive = true,
                sortOrder = order
            )
        )
    }

    suspend fun updateCustomField(
        field: CustomFieldEntity,
        newName: String,
        newOptions: List<String>
    ) {
        val cleanedName = newName.trim()
        if (cleanedName.isEmpty()) return
        val cleanedOptions = if (field.fieldType == CustomFieldType.CHOICE) {
            newOptions.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        } else {
            emptyList()
        }
        dao.updateCustomField(
            field.copy(
                name = cleanedName,
                optionsSerialized = cleanedOptions.joinToString("\n")
            )
        )
    }

    suspend fun setCustomFieldActive(field: CustomFieldEntity, active: Boolean) {
        dao.updateCustomField(field.copy(isActive = active))
        onTodayDataChanged()
    }

    suspend fun setCustomFieldShowOnWidget(field: CustomFieldEntity, showOnWidget: Boolean) {
        dao.updateCustomField(field.copy(showOnWidget = showOnWidget))
        onTodayDataChanged()
    }

    suspend fun setCustomBoolValue(date: String, fieldId: Long, value: Boolean) {
        dao.upsertCustomValue(
            CustomFieldValueEntity(
                date = date,
                fieldId = fieldId,
                boolValue = value
            )
        )
        notifyIfToday(date)
    }

    suspend fun toggleCustomBool(date: String, fieldId: Long): Boolean {
        val current = dao.getCustomValue(date, fieldId)?.boolValue ?: false
        val next = !current
        setCustomBoolValue(date, fieldId, next)
        return next
    }

    suspend fun incrementCustomCounter(date: String, fieldId: Long, delta: Int) {
        val current = dao.getCustomValue(date, fieldId)?.intValue ?: 0
        val next = (current + delta).coerceAtLeast(0)
        dao.upsertCustomValue(
            CustomFieldValueEntity(
                date = date,
                fieldId = fieldId,
                intValue = next
            )
        )
        notifyIfToday(date)
    }

    suspend fun setCustomChoiceValue(date: String, fieldId: Long, choice: String?) {
        if (choice == null) {
            dao.deleteCustomValue(date, fieldId)
        } else {
            dao.upsertCustomValue(
                CustomFieldValueEntity(
                    date = date,
                    fieldId = fieldId,
                    choiceValue = choice
                )
            )
        }
        notifyIfToday(date)
    }

    suspend fun cycleCustomChoice(date: String, fieldId: Long) {
        val field = dao.getAllCustomFieldsOnce().firstOrNull { it.id == fieldId } ?: return
        val options = field.options
        if (options.isEmpty()) return
        val current = dao.getCustomValue(date, fieldId)?.choiceValue
        val idx = options.indexOf(current)
        val next = if (idx < 0) options.first() else if (idx + 1 < options.size) options[idx + 1] else null
        setCustomChoiceValue(date, fieldId, next)
    }

    suspend fun getWidgetCustomFieldItems(date: String = todayDateString()): List<Pair<CustomFieldEntity, CustomFieldValueEntity?>> {
        val fields = dao.getWidgetCustomFieldsOnce()
        val values = dao.getCustomValuesForDateOnce(date).associateBy { it.fieldId }
        return fields.map { it to values[it.id] }
    }

    suspend fun exportBackupJson(): String {
        return BackupManager(dao).exportToJson()
    }

    suspend fun importBackupJson(jsonText: String): BackupImportResult {
        val result = BackupManager(dao).importFromJson(jsonText)
        onTodayDataChanged()
        return result
    }
}
