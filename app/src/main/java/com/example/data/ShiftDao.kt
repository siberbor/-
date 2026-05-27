package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface ShiftDao {
    @Query("SELECT * FROM shift_pattern WHERE id = 1 LIMIT 1")
    fun getShiftPatternFlow(): Flow<ShiftPatternEntity?>

    @Query("SELECT * FROM shift_pattern WHERE id = 1 LIMIT 1")
    suspend fun getShiftPattern(): ShiftPatternEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveShiftPattern(pattern: ShiftPatternEntity)

    @Query("SELECT * FROM day_override")
    fun getAllDayOverridesFlow(): Flow<List<DayOverrideEntity>>

    @Query("SELECT * FROM day_override")
    suspend fun getAllDayOverrides(): List<DayOverrideEntity>

    @Query("SELECT * FROM day_override WHERE dateStr = :dateStr LIMIT 1")
    fun getDayOverrideFlow(dateStr: String): Flow<DayOverrideEntity?>

    @Query("SELECT * FROM day_override WHERE dateStr = :dateStr LIMIT 1")
    suspend fun getDayOverride(dateStr: String): DayOverrideEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveDayOverride(override: DayOverrideEntity)

    @Query("DELETE FROM day_override WHERE dateStr = :dateStr")
    suspend fun deleteDayOverrideByDate(dateStr: String)
}
