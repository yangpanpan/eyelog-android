package com.eyelog.app.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface EyeLogDao {

    // --- Daily Life ---
    @Query("SELECT * FROM daily_life WHERE date = :date LIMIT 1")
    fun observeDailyLife(date: String): Flow<DailyLifeEntity?>

    @Query("SELECT * FROM daily_life WHERE date = :date LIMIT 1")
    suspend fun getDailyLife(date: String): DailyLifeEntity?

    @Query("SELECT * FROM daily_life ORDER BY date DESC")
    fun observeAllDailyLife(): Flow<List<DailyLifeEntity>>

    @Query("SELECT * FROM daily_life ORDER BY date ASC")
    suspend fun getAllDailyLifeOnce(): List<DailyLifeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyLife(entity: DailyLifeEntity)

    // --- Eye Symptoms ---
    @Query("SELECT * FROM eye_symptoms WHERE date = :date ORDER BY time ASC, id ASC")
    fun observeSymptomsForDate(date: String): Flow<List<EyeSymptomEntity>>

    @Query("SELECT * FROM eye_symptoms WHERE date = :date ORDER BY time ASC, id ASC")
    suspend fun getSymptomsForDate(date: String): List<EyeSymptomEntity>

    @Query("SELECT * FROM eye_symptoms ORDER BY date DESC, time DESC, id DESC")
    fun observeAllSymptoms(): Flow<List<EyeSymptomEntity>>

    @Query("SELECT * FROM eye_symptoms ORDER BY date ASC, time ASC, id ASC")
    suspend fun getAllSymptomsOnce(): List<EyeSymptomEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSymptom(entity: EyeSymptomEntity): Long

    @Delete
    suspend fun deleteSymptom(entity: EyeSymptomEntity)

    @Query("DELETE FROM eye_symptoms WHERE id = :id")
    suspend fun deleteSymptomById(id: Long)

    // --- Custom Fields ---
    @Query("SELECT * FROM custom_fields ORDER BY isActive DESC, sortOrder ASC, id ASC")
    fun observeAllCustomFields(): Flow<List<CustomFieldEntity>>

    @Query("SELECT * FROM custom_fields WHERE isActive = 1 ORDER BY sortOrder ASC, id ASC")
    fun observeActiveCustomFields(): Flow<List<CustomFieldEntity>>

    @Query("SELECT * FROM custom_fields ORDER BY sortOrder ASC, id ASC")
    suspend fun getAllCustomFieldsOnce(): List<CustomFieldEntity>

    @Query("SELECT * FROM custom_fields WHERE isActive = 1 AND showOnWidget = 1 ORDER BY sortOrder ASC, id ASC")
    suspend fun getWidgetCustomFieldsOnce(): List<CustomFieldEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomField(entity: CustomFieldEntity): Long

    @Update
    suspend fun updateCustomField(entity: CustomFieldEntity)

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM custom_fields")
    suspend fun getNextSortOrder(): Int

    // --- Custom Field Values ---
    @Query("SELECT * FROM custom_field_values WHERE date = :date")
    fun observeCustomValuesForDate(date: String): Flow<List<CustomFieldValueEntity>>

    @Query("SELECT * FROM custom_field_values WHERE date = :date")
    suspend fun getCustomValuesForDateOnce(date: String): List<CustomFieldValueEntity>

    @Query("SELECT * FROM custom_field_values")
    fun observeAllCustomValues(): Flow<List<CustomFieldValueEntity>>

    @Query("SELECT * FROM custom_field_values")
    suspend fun getAllCustomValuesOnce(): List<CustomFieldValueEntity>

    @Query("SELECT * FROM custom_field_values WHERE date = :date AND fieldId = :fieldId LIMIT 1")
    suspend fun getCustomValue(date: String, fieldId: Long): CustomFieldValueEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomValue(entity: CustomFieldValueEntity)

    @Query("DELETE FROM custom_field_values WHERE date = :date AND fieldId = :fieldId")
    suspend fun deleteCustomValue(date: String, fieldId: Long)
}
