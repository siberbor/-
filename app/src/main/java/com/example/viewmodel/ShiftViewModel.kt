package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.alarm.AlarmScheduler
import com.example.data.Converters
import com.example.data.DayOverrideEntity
import com.example.data.ShiftConfig
import com.example.data.ShiftPatternEntity
import com.example.data.ShiftRepository
import com.example.utils.ScheduleImageExporter
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class ShiftViewModel(
    private val application: Application,
    private val repository: ShiftRepository
) : AndroidViewModel(application) {

    private val sharedPrefs = application.getSharedPreferences("shift_prefs", Context.MODE_PRIVATE)

    val isDarkTheme = MutableStateFlow(sharedPrefs.getBoolean("dark_theme", true))

    fun toggleTheme() {
        val newVal = !isDarkTheme.value
        isDarkTheme.value = newVal
        sharedPrefs.edit().putBoolean("dark_theme", newVal).apply()
    }

    val currentCalendar = MutableStateFlow<Calendar>(Calendar.getInstance())
    val selectedDateStr = MutableStateFlow<String>(
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    )

    val shiftPattern: StateFlow<ShiftPatternEntity?> = repository.shiftPatternFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val allDayOverrides: StateFlow<List<DayOverrideEntity>> = repository.allDayOverridesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _shareUri = MutableSharedFlow<Uri?>(replay = 0)
    val shareUri = _shareUri.asSharedFlow()

    init {
        // Seed default rotation on very first startup to give immediate out-of-the-box value
        viewModelScope.launch {
            val existing = repository.getShiftPattern()
            if (existing == null) {
                val converters = Converters()
                val defaultList = listOf(
                    ShiftConfig("Д", "Дневная смена", "#FF8F00", true, "08:00"),
                    ShiftConfig("Н", "Ночная смена", "#3F51B5", true, "20:00"),
                    ShiftConfig("О", "Отсыпной", "#78909C", false, "08:00"),
                    ShiftConfig("В", "Выходной", "#4E342E", false, "08:00")
                )
                val newPattern = ShiftPatternEntity(
                    id = 1,
                    anchorDateStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()),
                    patternJson = converters.fromList(defaultList)
                )
                repository.saveShiftPattern(newPattern)
                refreshAlarmsInBg()
            }
        }
    }

    fun selectDate(dateStr: String) {
        selectedDateStr.value = dateStr
    }

    fun setCalendarMonth(offset: Int) {
        val current = currentCalendar.value
        val newCal = Calendar.getInstance().apply {
            time = current.time
            add(Calendar.MONTH, offset)
        }
        currentCalendar.value = newCal
    }

    fun setAnchorDate(dateStr: String) {
        viewModelScope.launch {
            val current = repository.getShiftPattern()
            if (current != null) {
                val updated = current.copy(anchorDateStr = dateStr)
                repository.saveShiftPattern(updated)
                refreshAlarmsInBg()
            }
        }
    }

    fun savePatternList(newList: List<ShiftConfig>) {
        viewModelScope.launch {
            val current = repository.getShiftPattern()
            if (current != null) {
                val updated = current.copy(patternJson = Converters().fromList(newList))
                repository.saveShiftPattern(updated)
                refreshAlarmsInBg()
            }
        }
    }

    fun saveDayOverride(
        dateStr: String,
        shiftCode: String?,
        alarmEnabled: Boolean?,
        alarmTime: String?,
        notes: String?
    ) {
        viewModelScope.launch {
            val existing = repository.getDayOverride(dateStr)
            val updated = DayOverrideEntity(
                dateStr = dateStr,
                shiftCode = shiftCode ?: existing?.shiftCode,
                alarmEnabled = alarmEnabled ?: existing?.alarmEnabled,
                alarmTime = alarmTime ?: existing?.alarmTime,
                notes = notes ?: existing?.notes
            )
            repository.saveDayOverride(updated)
            refreshAlarmsInBg()
        }
    }

    fun deleteDayOverride(dateStr: String) {
        viewModelScope.launch {
            repository.deleteDayOverrideByDate(dateStr)
            refreshAlarmsInBg()
        }
    }

    fun exportActiveMonthImage(title: String, dates: List<String>) {
        viewModelScope.launch {
            val pattern = repository.getShiftPattern()
            val overrides = repository.getAllDayOverrides().associateBy { it.dateStr }
            val patternList = Converters().fromString(pattern?.patternJson)

            val uri = ScheduleImageExporter.exportScheduleToImage(
                application,
                title,
                dates,
                pattern,
                patternList,
                overrides
            )
            _shareUri.emit(uri)
        }
    }

    fun refreshAlarmsInBg() {
        viewModelScope.launch {
            val pattern = repository.getShiftPattern()
            val overrides = repository.getAllDayOverrides()
            AlarmScheduler.scheduleAlarmsForNext30Days(application, pattern, overrides)
        }
    }
}

class ShiftViewModelFactory(
    private val application: Application,
    private val repository: ShiftRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ShiftViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return ShiftViewModel(application, repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
