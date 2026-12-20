package com.eyelog.app.domain

import com.eyelog.app.data.db.CustomFieldEntity
import com.eyelog.app.data.db.CustomFieldValueEntity
import com.eyelog.app.data.db.DailyLifeEntity
import com.eyelog.app.data.db.EyeSymptomEntity
import com.eyelog.app.data.model.CustomFieldType
import com.eyelog.app.data.model.EyeUsageLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TriggerAnalyzerTest {

    @Test
    fun isLateSleep_recognizesAfterMidnight() {
        assertEquals(true, TriggerAnalyzer.isLateSleep("00:00"))
        assertEquals(true, TriggerAnalyzer.isLateSleep("01:30"))
        assertEquals(true, TriggerAnalyzer.isLateSleep("04:15"))
        assertEquals(false, TriggerAnalyzer.isLateSleep("22:30"))
        assertEquals(false, TriggerAnalyzer.isLateSleep("23:59"))
        assertNull(TriggerAnalyzer.isLateSleep(null))
        assertNull(TriggerAnalyzer.isLateSleep(""))
    }

    @Test
    fun dayRecord_aggregatesMultipleSymptomsUsingPeakSeverity() {
        val record = DayRecord(
            date = "2026-12-20",
            dailyLife = DailyLifeEntity(date = "2026-12-20", restCount = 3),
            symptoms = listOf(
                EyeSymptomEntity(
                    id = 1,
                    date = "2026-12-20",
                    time = "09:00",
                    leftItch = 1,
                    rightItch = 0,
                    leftPain = 0,
                    rightPain = 1
                ),
                EyeSymptomEntity(
                    id = 2,
                    date = "2026-12-20",
                    time = "15:30",
                    leftItch = 3,
                    rightItch = 2,
                    leftPain = 1,
                    rightPain = 0
                )
            ),
            customValues = emptyMap()
        )

        assertEquals(3, record.maxLeftItch)
        assertEquals(2, record.maxRightItch)
        assertEquals(1, record.maxLeftPain)
        assertEquals(1, record.maxRightPain)
        assertEquals(3, record.maxItch)
        assertEquals(1, record.maxPain)
        assertEquals(3, record.maxSeverity)
        assertEquals(2, record.symptomCount)
    }

    @Test
    fun analyze_ranksStrongestTriggersFirstIncludingCustomFields() {
        val contactLensField = CustomFieldEntity(
            id = 10L,
            name = "戴隐形眼镜",
            type = CustomFieldType.BOOLEAN.name
        )
        val airDryField = CustomFieldEntity(
            id = 11L,
            name = "空气干燥度",
            type = CustomFieldType.CHOICE.name,
            optionsSerialized = "正常\n偏干\n很干"
        )

        val records = listOf(
            // 2天不适日：都熬夜、都戴隐形、空气很干、休息少
            DayRecord(
                date = "2026-12-10",
                dailyLife = DailyLifeEntity(
                    date = "2026-12-10",
                    eyeUsageLevel = EyeUsageLevel.HOURS_8_TO_12.name,
                    restCount = 1,
                    tookAntihistamine = true,
                    lastNightSleepTime = "01:00"
                ),
                symptoms = listOf(
                    EyeSymptomEntity(date = "2026-12-10", time = "14:00", leftItch = 3, rightItch = 2)
                ),
                customValues = mapOf(
                    10L to CustomFieldValueEntity("2026-12-10", 10L, boolValue = true),
                    11L to CustomFieldValueEntity("2026-12-10", 11L, choiceValue = "很干")
                )
            ),
            DayRecord(
                date = "2026-12-11",
                dailyLife = DailyLifeEntity(
                    date = "2026-12-11",
                    eyeUsageLevel = EyeUsageLevel.OVER_12H.name,
                    restCount = 1,
                    tookAntihistamine = false,
                    lastNightSleepTime = "00:40"
                ),
                symptoms = listOf(
                    EyeSymptomEntity(date = "2026-12-11", time = "18:00", leftPain = 2, rightPain = 2)
                ),
                customValues = mapOf(
                    10L to CustomFieldValueEntity("2026-12-11", 10L, boolValue = true),
                    11L to CustomFieldValueEntity("2026-12-11", 11L, choiceValue = "很干")
                )
            ),
            // 2天正常日：早睡、不戴隐形、空气正常、休息多
            DayRecord(
                date = "2026-12-12",
                dailyLife = DailyLifeEntity(
                    date = "2026-12-12",
                    eyeUsageLevel = EyeUsageLevel.HOURS_4_TO_8.name,
                    restCount = 5,
                    tookAntihistamine = false,
                    lastNightSleepTime = "23:00"
                ),
                symptoms = emptyList(),
                customValues = mapOf(
                    10L to CustomFieldValueEntity("2026-12-12", 10L, boolValue = false),
                    11L to CustomFieldValueEntity("2026-12-12", 11L, choiceValue = "正常")
                )
            ),
            DayRecord(
                date = "2026-12-13",
                dailyLife = DailyLifeEntity(
                    date = "2026-12-13",
                    eyeUsageLevel = EyeUsageLevel.UNDER_4H.name,
                    restCount = 4,
                    tookAntihistamine = false,
                    lastNightSleepTime = "22:45"
                ),
                symptoms = listOf(
                    EyeSymptomEntity(date = "2026-12-13", time = "11:00", leftItch = 1, rightItch = 0)
                ),
                customValues = mapOf(
                    10L to CustomFieldValueEntity("2026-12-13", 10L, boolValue = false),
                    11L to CustomFieldValueEntity("2026-12-13", 11L, choiceValue = "正常")
                )
            )
        )

        val report = TriggerAnalyzer.analyze(
            records = records,
            customFields = listOf(contactLensField, airDryField),
            severityThreshold = 2
        )

        assertEquals(2, report.badDayCount)
        assertEquals(2, report.normalDayCount)
        assertTrue(report.insights.isNotEmpty())

        val lateSleep = report.insights.first { it.title == "昨晚 00:00 后入睡" }
        assertEquals("100%", lateSleep.badDaySummary)
        assertEquals("0%", lateSleep.normalDaySummary)

        val contactLens = report.insights.first { it.title == "戴隐形眼镜" }
        assertEquals("100%", contactLens.badDaySummary)
        assertEquals("0%", contactLens.normalDaySummary)

        val restInsight = report.insights.first { it.title == "用眼休息次数" }
        assertEquals("均 1.0 次", restInsight.badDaySummary)
        assertEquals("均 4.5 次", restInsight.normalDaySummary)
    }

    @Test
    fun analyze_returnsEmptyInsightsWhenOnlyOneGroupExists() {
        val records = listOf(
            DayRecord(
                date = "2026-12-20",
                dailyLife = DailyLifeEntity(date = "2026-12-20", restCount = 2),
                symptoms = emptyList(),
                customValues = emptyMap()
            )
        )
        val report = TriggerAnalyzer.analyze(records, emptyList(), severityThreshold = 2)
        assertEquals(0, report.badDayCount)
        assertEquals(1, report.normalDayCount)
        assertFalse(report.insights.isNotEmpty())
    }
}
