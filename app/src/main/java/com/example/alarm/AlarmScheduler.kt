package com.example.alarm

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.data.Converters
import com.example.data.DayOverrideEntity
import com.example.data.ShiftPatternEntity
import com.example.data.ShiftRepository
import com.example.utils.ShiftCalculator
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object AlarmScheduler {
    private const val TAG = "AlarmScheduler"

    fun dateStrToId(dateStr: String): Int {
        return try {
            dateStr.replace("-", "").toInt()
        } catch (e: Exception) {
            0
        }
    }

    @SuppressLint("ScheduleExactAlarm")
    fun scheduleAlarmsForNext30Days(
        context: Context,
        pattern: ShiftPatternEntity?,
        overridesList: List<DayOverrideEntity>
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        val patternList = Converters().fromString(pattern?.patternJson)
        val overrideMap = overridesList.associateBy { it.dateStr }

        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val today = Calendar.getInstance()

        for (i in 0 until 30) {
            val cal = Calendar.getInstance().apply {
                time = today.time
                add(Calendar.DAY_OF_YEAR, i)
            }
            val dateStr = sdf.format(cal.time)
            val shift = ShiftCalculator.getShiftForDate(dateStr, pattern, patternList, overrideMap[dateStr])

            val intentId = dateStrToId(dateStr)
            val intent = Intent(context, AlarmReceiver::class.java).apply {
                putExtra("date", dateStr)
                putExtra("shiftCode", shift?.code ?: "")
                putExtra("shiftName", shift?.name ?: "")
            }

            val pendingIntent = PendingIntent.getBroadcast(
                context,
                intentId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            // Cancel any previous alarm
            alarmManager.cancel(pendingIntent)

            if (shift != null && shift.alarmEnabled) {
                val timeParts = shift.alarmTime.split(":")
                if (timeParts.size == 2) {
                    val hour = timeParts[0].toIntOrNull() ?: 0
                    val minute = timeParts[1].toIntOrNull() ?: 0

                    val alarmTimeCal = Calendar.getInstance().apply {
                        time = cal.time
                        set(Calendar.HOUR_OF_DAY, hour)
                        set(Calendar.MINUTE, minute)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }

                    // Only set alarm if it is in the future
                    if (alarmTimeCal.timeInMillis > System.currentTimeMillis()) {
                        try {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                alarmManager.setExactAndAllowWhileIdle(
                                    AlarmManager.RTC_WAKEUP,
                                    alarmTimeCal.timeInMillis,
                                    pendingIntent
                                )
                            } else {
                                alarmManager.setExact(
                                    AlarmManager.RTC_WAKEUP,
                                    alarmTimeCal.timeInMillis,
                                    pendingIntent
                                )
                            }
                            Log.d(TAG, "Scheduled alarm for $dateStr at ${shift.alarmTime}")
                        } catch (e: SecurityException) {
                            Log.e(TAG, "Cannot schedule exact alarm: SecurityException", e)
                        }
                    }
                }
            }
        }
    }

    fun cancelAlarmForDay(context: Context, dateStr: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intentId = dateStrToId(dateStr)
        val intent = Intent(context, AlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            intentId,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }
}
