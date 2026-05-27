package com.example.data

import androidx.room.TypeConverter
import org.json.JSONArray
import org.json.JSONObject

class Converters {
    @TypeConverter
    fun fromString(value: String?): List<ShiftConfig> {
        if (value.isNullOrEmpty()) return emptyList()
        val list = mutableListOf<ShiftConfig>()
        try {
            val array = JSONArray(value)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    ShiftConfig(
                        code = obj.optString("code", ""),
                        name = obj.optString("name", ""),
                        colorHex = obj.optString("colorHex", "#CCCCCC"),
                        alarmEnabled = obj.optBoolean("alarmEnabled", false),
                        alarmTime = obj.optString("alarmTime", "08:00")
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return list
    }

    @TypeConverter
    fun fromList(list: List<ShiftConfig>?): String {
        if (list == null) return "[]"
        val array = JSONArray()
        for (item in list) {
            val obj = JSONObject()
            obj.put("code", item.code)
            obj.put("name", item.name)
            obj.put("colorHex", item.colorHex)
            obj.put("alarmEnabled", item.alarmEnabled)
            obj.put("alarmTime", item.alarmTime)
            array.put(obj)
        }
        return array.toString()
    }
}
