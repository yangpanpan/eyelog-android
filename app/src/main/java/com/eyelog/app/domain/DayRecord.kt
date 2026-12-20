package com.eyelog.app.domain

import com.eyelog.app.data.db.CustomFieldValueEntity
import com.eyelog.app.data.db.DailyLifeEntity
import com.eyelog.app.data.db.EyeSymptomEntity
import java.time.LocalDate

data class DayRecord(
    val date: String,
    val dailyLife: DailyLifeEntity?,
    val symptoms: List<EyeSymptomEntity>,
    val customValues: Map<Long, CustomFieldValueEntity>
) {
    val localDate: LocalDate
        get() = LocalDate.parse(date)

    val maxLeftItch: Int
        get() = symptoms.maxOfOrNull { it.leftItch } ?: 0

    val maxRightItch: Int
        get() = symptoms.maxOfOrNull { it.rightItch } ?: 0

    val maxLeftPain: Int
        get() = symptoms.maxOfOrNull { it.leftPain } ?: 0

    val maxRightPain: Int
        get() = symptoms.maxOfOrNull { it.rightPain } ?: 0

    val maxItch: Int
        get() = maxOf(maxLeftItch, maxRightItch)

    val maxPain: Int
        get() = maxOf(maxLeftPain, maxRightPain)

    val maxSeverity: Int
        get() = maxOf(maxItch, maxPain)

    val symptomCount: Int
        get() = symptoms.size

    val hasAnyData: Boolean
        get() = dailyLife != null || symptoms.isNotEmpty() || customValues.isNotEmpty()

    companion object {
        fun empty(date: String): DayRecord = DayRecord(
            date = date,
            dailyLife = null,
            symptoms = emptyList(),
            customValues = emptyMap()
        )
    }
}
