package com.example.data

import kotlinx.coroutines.flow.Flow

class ShiftRepository(private val shiftDao: ShiftDao) {
    val shiftPatternFlow: Flow<ShiftPatternEntity?> = shiftDao.getShiftPatternFlow()
    val allDayOverridesFlow: Flow<List<DayOverrideEntity>> = shiftDao.getAllDayOverridesFlow()

    suspend fun getShiftPattern(): ShiftPatternEntity? {
        return shiftDao.getShiftPattern()
    }

    suspend fun saveShiftPattern(pattern: ShiftPatternEntity) {
        shiftDao.saveShiftPattern(pattern)
    }

    suspend fun getDayOverride(dateStr: String): DayOverrideEntity? {
        return shiftDao.getDayOverride(dateStr)
    }

    suspend fun saveDayOverride(override: DayOverrideEntity) {
        shiftDao.saveDayOverride(override)
    }

    suspend fun deleteDayOverrideByDate(dateStr: String) {
        shiftDao.deleteDayOverrideByDate(dateStr)
    }

    suspend fun getAllDayOverrides(): List<DayOverrideEntity> {
        return shiftDao.getAllDayOverrides()
    }
}
