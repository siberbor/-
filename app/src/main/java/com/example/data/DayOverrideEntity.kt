package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "day_override")
data class DayOverrideEntity(
    @PrimaryKey val dateStr: String, // "YYYY-MM-DD" e.g., "2026-05-27"
    val shiftCode: String?,          // custom override code (e.g. "О", "Отпуск", "Больничный") or null if standard pattern
    val alarmEnabled: Boolean?,      // null if using pattern setting
    val alarmTime: String?,          // null if using pattern setting (HH:mm)
    val notes: String?               // notes for this day
)
