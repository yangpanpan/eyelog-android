package com.eyelog.app.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.eyelog.app.data.db.EyeLogDatabase
import com.eyelog.app.data.model.AllergyFeeling
import com.eyelog.app.data.model.CustomFieldType
import com.eyelog.app.data.model.EyeUsageLevel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EyeLogRepositoryTest {

    private lateinit var database: EyeLogDatabase
    private lateinit var repository: EyeLogRepository
    private var widgetRefreshCount = 0

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, EyeLogDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        widgetRefreshCount = 0
        repository = EyeLogRepository(
            dao = database.eyeLogDao(),
            onTodayDataChanged = { widgetRefreshCount += 1 }
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun restCount_incrementsAndNeverGoesNegative() = runTest {
        val today = repository.todayDateString()
        repository.incrementRestCount(today, -1)
        assertEquals(0, repository.observeDayRecord(today).first().dailyLife?.restCount)

        repository.incrementRestCount(today, 1)
        repository.incrementRestCount(today, 1)
        assertEquals(2, repository.observeDayRecord(today).first().dailyLife?.restCount)

        repository.incrementRestCount(today, -1)
        assertEquals(1, repository.observeDayRecord(today).first().dailyLife?.restCount)
        assertTrue(widgetRefreshCount >= 3)
    }

    @Test
    fun symptomsAndLifeState_persistAndAggregateCorrectly() = runTest {
        val date = "2026-12-19"
        repository.setEyeUsageLevel(date, EyeUsageLevel.HOURS_8_TO_12)
        repository.setLastNightSleepTime(date, "00:30")
        assertTrue(repository.toggleAntihistamine(date))

        repository.saveSymptom(
            date = date,
            time = "10:00",
            leftItch = 1,
            rightItch = 2,
            leftPain = 0,
            rightPain = 0,
            allergyFeeling = AllergyFeeling.SUSPECTED,
            note = "上午眼痒"
        )
        repository.saveSymptom(
            date = date,
            time = "16:00",
            leftItch = 3,
            rightItch = 1,
            leftPain = 2,
            rightPain = 1,
            allergyFeeling = null,
            note = "下午加重"
        )

        val record = repository.observeDayRecord(date).first()
        assertEquals(2, record.symptomCount)
        assertEquals(3, record.maxLeftItch)
        assertEquals(2, record.maxRightItch)
        assertEquals(2, record.maxLeftPain)
        assertEquals(1, record.maxRightPain)
        assertEquals("00:30", record.dailyLife?.lastNightSleepTime)
        assertEquals(EyeUsageLevel.HOURS_8_TO_12.name, record.dailyLife?.eyeUsageLevel)
        assertEquals(true, record.dailyLife?.tookAntihistamine)
    }

    @Test
    fun customFields_supportAllThreeTypesAndDeactivation() = runTest {
        val date = "2026-12-20"
        val boolId = repository.addCustomField("戴隐形眼镜", CustomFieldType.BOOLEAN)
        val counterId = repository.addCustomField("滴眼药水", CustomFieldType.COUNTER)
        val choiceId = repository.addCustomField(
            "空气湿度",
            CustomFieldType.CHOICE,
            listOf("湿润", "正常", "干燥")
        )

        repository.setCustomBoolValue(date, boolId, true)
        repository.incrementCustomCounter(date, counterId, 1)
        repository.incrementCustomCounter(date, counterId, 1)
        repository.setCustomChoiceValue(date, choiceId, "干燥")

        val record = repository.observeDayRecord(date).first()
        assertEquals(true, record.customValues[boolId]?.boolValue)
        assertEquals(2, record.customValues[counterId]?.intValue)
        assertEquals("干燥", record.customValues[choiceId]?.choiceValue)

        // 停用后活跃列表不再显示，但历史值仍然保留
        val allFields = repository.observeAllCustomFields().first()
        val boolField = allFields.first { it.id == boolId }
        repository.setCustomFieldActive(boolField, false)

        val activeFields = repository.observeActiveCustomFields().first()
        assertFalse(activeFields.any { it.id == boolId })
        assertEquals(true, repository.observeDayRecord(date).first().customValues[boolId]?.boolValue)
    }

    @Test
    fun backupExportAndImport_restoresDataWithoutDuplicating() = runTest {
        val date = "2026-12-21"
        repository.incrementRestCount(date, 4)
        repository.setLastNightSleepTime(date, "00:30")
        repository.setEyeUsageLevel(date, EyeUsageLevel.HOURS_8_TO_12)
        repository.saveSymptom(
            date = date,
            time = "14:20",
            leftItch = 3,
            rightItch = 2,
            leftPain = 0,
            rightPain = 0,
            allergyFeeling = AllergyFeeling.SUSPECTED,
            note = "下午发痒"
        )
        val fieldId = repository.addCustomField("滴眼药水", CustomFieldType.COUNTER)
        repository.incrementCustomCounter(date, fieldId, 2)

        val json = repository.exportBackupJson()

        // 在全新的内存数据库中导入
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db2 = Room.inMemoryDatabaseBuilder(context, EyeLogDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo2 = EyeLogRepository(db2.eyeLogDao())
            val res1 = repo2.importBackupJson(json)
            assertEquals(1, res1.dailyLifeCount)
            assertEquals(1, res1.symptomCount)
            assertEquals(1, res1.customFieldCount)
            assertEquals(1, res1.customValueCount)

            // 再次导入同一份备份不应产生重复症状
            val res2 = repo2.importBackupJson(json)
            assertEquals(0, res2.symptomCount)

            val restored = repo2.observeDayRecord(date).first()
            assertEquals(4, restored.dailyLife?.restCount)
            assertEquals("00:30", restored.dailyLife?.lastNightSleepTime)
            assertEquals(3, restored.maxLeftItch)
            assertEquals(1, restored.symptomCount)
            assertEquals(2, restored.customValues.values.first().intValue)
        } finally {
            db2.close()
        }
    }
}
