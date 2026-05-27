package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "shift_pattern")
data class ShiftPatternEntity(
    @PrimaryKey val id: Int = 1,
    val anchorDateStr: String, // "YYYY-MM-DD" e.g. "2026-05-01"
    val patternJson: String    // Serialized List<ShiftConfig>
)
