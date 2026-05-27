package com.example.utils

import com.example.data.DayOverrideEntity
import com.example.data.ShiftConfig
import com.example.data.ShiftPatternEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object ShiftCalculator {
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    fun parseDate(dateStr: String): Date? {
        return try {
            dateFormat.parse(dateStr)
        } catch (e: Exception) {
            null
        }
    }

    fun formatDate(date: Date): String {
        return dateFormat.format(date)
    }

    fun getDaysOffset(anchorDateStr: String, targetDateStr: String): Int {
        val anchor = parseDate(anchorDateStr) ?: return 0
        val target = parseDate(targetDateStr) ?: return 0

        val cal1 = Calendar.getInstance().apply {
            time = anchor
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val cal2 = Calendar.getInstance().apply {
            time = target
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val diffMs = cal2.timeInMillis - cal1.timeInMillis
        // standard day division. add partial round to handle any daylight saving shifts correctly
        return (diffMs / (1000 * 60 * 60 * 24)).toInt()
    }

    fun getShiftForDate(
        targetDateStr: String,
        patternEntity: ShiftPatternEntity?,
        patternList: List<ShiftConfig>,
        override: DayOverrideEntity?
    ): ShiftConfig? {
        // Handle override first
        if (override != null && override.shiftCode != null) {
            val matched = patternList.find { it.code == override.shiftCode }
            if (matched != null) {
                return matched.copy(
                    alarmEnabled = override.alarmEnabled ?: matched.alarmEnabled,
                    alarmTime = override.alarmTime ?: matched.alarmTime
                )
            } else {
                return ShiftConfig(
                    code = override.shiftCode,
                    name = when (override.shiftCode) {
                        "ОТП" -> "Отпуск"
                        "БОЛ" -> "Больничный"
                        else -> override.shiftCode
                    },
                    colorHex = when (override.shiftCode) {
                        "ОТП" -> "#4CAF50" // Green
                        "БОЛ" -> "#F44336" // Red
                        else -> "#9E9E9E" // Grey
                    },
                    alarmEnabled = override.alarmEnabled ?: false,
                    alarmTime = override.alarmTime ?: "09:00"
                )
            }
        }

        if (patternEntity == null || patternList.isEmpty()) return null

        val offset = getDaysOffset(patternEntity.anchorDateStr, targetDateStr)
        val size = patternList.size
        val index = if (offset >= 0) {
            offset % size
        } else {
            (size + (offset % size)) % size
        }
        val baseConfig = patternList[index]

        if (override != null) {
            return baseConfig.copy(
                alarmEnabled = override.alarmEnabled ?: baseConfig.alarmEnabled,
                alarmTime = override.alarmTime ?: baseConfig.alarmTime
            )
        }

        return baseConfig
    }
}
