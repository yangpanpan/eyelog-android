package com.eyelog.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.eyelog.app.data.db.CustomFieldEntity
import com.eyelog.app.data.model.AllergyFeeling
import com.eyelog.app.data.model.CustomFieldType
import com.eyelog.app.data.model.EyeUsageLevel
import com.eyelog.app.data.repository.EyeLogRepository
import com.eyelog.app.domain.DayRecord
import com.eyelog.app.domain.TriggerAnalysisReport
import com.eyelog.app.domain.TriggerAnalyzer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class EyeLogViewModel(
    private val repository: EyeLogRepository
) : ViewModel() {

    private val _selectedDate = MutableStateFlow(LocalDate.now())
    val selectedDate: StateFlow<LocalDate> = _selectedDate.asStateFlow()

    val selectedDayRecord: StateFlow<DayRecord> = _selectedDate
        .flatMapLatest { date ->
            repository.observeDayRecord(date.toString())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = DayRecord.empty(LocalDate.now().toString())
        )

    val allDayRecords: StateFlow<List<DayRecord>> = repository.observeAllDayRecords()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val allCustomFields: StateFlow<List<CustomFieldEntity>> = repository.observeAllCustomFields()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val activeCustomFields: StateFlow<List<CustomFieldEntity>> = repository.observeActiveCustomFields()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _analysisThreshold = MutableStateFlow(2)
    val analysisThreshold: StateFlow<Int> = _analysisThreshold.asStateFlow()

    val triggerReport: StateFlow<TriggerAnalysisReport> = combine(
        allDayRecords,
        allCustomFields,
        _analysisThreshold
    ) { records, fields, threshold ->
        TriggerAnalyzer.analyze(
            records = records,
            customFields = fields,
            severityThreshold = threshold
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TriggerAnalysisReport(2, 0, 0, emptyList())
    )

    fun selectDate(date: LocalDate) {
        _selectedDate.value = date
    }

    fun shiftSelectedDate(days: Long) {
        val next = _selectedDate.value.plusDays(days)
        val today = LocalDate.now()
        _selectedDate.value = if (next.isAfter(today)) today else next
    }

    fun jumpToToday() {
        _selectedDate.value = LocalDate.now()
    }

    fun setAnalysisThreshold(threshold: Int) {
        _analysisThreshold.value = threshold.coerceIn(1, 3)
    }

    fun incrementRestCount(delta: Int) {
        val date = _selectedDate.value.toString()
        viewModelScope.launch {
            repository.incrementRestCount(date, delta)
        }
    }

    fun setEyeUsageLevel(level: EyeUsageLevel?) {
        val date = _selectedDate.value.toString()
        viewModelScope.launch {
            repository.setEyeUsageLevel(date, level)
        }
    }

    fun setAntihistamine(took: Boolean) {
        val date = _selectedDate.value.toString()
        viewModelScope.launch {
            repository.setAntihistamine(date, took)
        }
    }

    fun setLastNightSleepTime(time: String?) {
        val date = _selectedDate.value.toString()
        viewModelScope.launch {
            repository.setLastNightSleepTime(date, time)
        }
    }

    fun saveSymptom(
        id: Long = 0L,
        time: String,
        leftItch: Int,
        rightItch: Int,
        leftPain: Int,
        rightPain: Int,
        allergyFeeling: AllergyFeeling?,
        note: String
    ) {
        val date = _selectedDate.value.toString()
        viewModelScope.launch {
            repository.saveSymptom(
                id = id,
                date = date,
                time = time,
                leftItch = leftItch,
                rightItch = rightItch,
                leftPain = leftPain,
                rightPain = rightPain,
                allergyFeeling = allergyFeeling,
                note = note
            )
        }
    }

    fun deleteSymptom(id: Long) {
        val date = _selectedDate.value.toString()
        viewModelScope.launch {
            repository.deleteSymptom(date, id)
        }
    }

    fun addCustomField(name: String, type: CustomFieldType, options: List<String>) {
        viewModelScope.launch {
            repository.addCustomField(name, type, options)
        }
    }

    fun updateCustomField(field: CustomFieldEntity, newName: String, newOptions: List<String>) {
        viewModelScope.launch {
            repository.updateCustomField(field, newName, newOptions)
        }
    }

    fun setCustomFieldActive(field: CustomFieldEntity, active: Boolean) {
        viewModelScope.launch {
            repository.setCustomFieldActive(field, active)
        }
    }

    fun setCustomFieldShowOnWidget(field: CustomFieldEntity, showOnWidget: Boolean) {
        viewModelScope.launch {
            repository.setCustomFieldShowOnWidget(field, showOnWidget)
        }
    }

    suspend fun exportBackupJson(): String = repository.exportBackupJson()

    suspend fun importBackupJson(jsonText: String) = repository.importBackupJson(jsonText)

    fun setCustomBoolValue(fieldId: Long, value: Boolean) {
        val date = _selectedDate.value.toString()
        viewModelScope.launch {
            repository.setCustomBoolValue(date, fieldId, value)
        }
    }

    fun incrementCustomCounter(fieldId: Long, delta: Int) {
        val date = _selectedDate.value.toString()
        viewModelScope.launch {
            repository.incrementCustomCounter(date, fieldId, delta)
        }
    }

    fun setCustomChoiceValue(fieldId: Long, choice: String?) {
        val date = _selectedDate.value.toString()
        viewModelScope.launch {
            repository.setCustomChoiceValue(date, fieldId, choice)
        }
    }

    class Factory(private val repository: EyeLogRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return EyeLogViewModel(repository) as T
        }
    }
}
