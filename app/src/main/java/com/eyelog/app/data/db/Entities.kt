package com.eyelog.app.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.eyelog.app.data.model.CustomFieldType

@Entity(tableName = "daily_life")
data class DailyLifeEntity(
    @PrimaryKey
    val date: String, // yyyy-MM-dd
    val eyeUsageLevel: String? = null,
    val restCount: Int = 0,
    val tookAntihistamine: Boolean = false,
    val lastNightSleepTime: String? = null, // HH:mm
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "eye_symptoms",
    indices = [Index(value = ["date"])]
)
data class EyeSymptomEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val date: String, // yyyy-MM-dd
    val time: String, // HH:mm
    val leftItch: Int = 0,
    val rightItch: Int = 0,
    val leftPain: Int = 0,
    val rightPain: Int = 0,
    val allergyFeeling: String? = null,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_fields")
data class CustomFieldEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val type: String, // CustomFieldType.name
    val optionsSerialized: String = "", // 选项以 "\n" 分隔
    val isActive: Boolean = true,
    val showOnWidget: Boolean = true,
    val sortOrder: Int = 0
) {
    val fieldType: CustomFieldType
        get() = CustomFieldType.fromName(type)

    val options: List<String>
        get() = optionsSerialized
            .split("\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
}

@Entity(
    tableName = "custom_field_values",
    primaryKeys = ["date", "fieldId"],
    indices = [Index(value = ["fieldId"])]
)
data class CustomFieldValueEntity(
    val date: String, // yyyy-MM-dd
    val fieldId: Long,
    val boolValue: Boolean? = null,
    val intValue: Int? = null,
    val choiceValue: String? = null
)
