package com.example.data

data class ShiftConfig(
    val code: String,       // e.g., "Д", "Н", "О", "В"
    val name: String,       // e.g., "День", "Ночь", "Отсыпной", "Выходной"
    val colorHex: String,   // #RRGGBB hex color code
    val alarmEnabled: Boolean,
    val alarmTime: String   // "HH:mm" e.g., "06:30"
)
