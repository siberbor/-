package com.example.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.AppDatabase
import com.example.data.ShiftRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val db = AppDatabase.getDatabase(context)
            val repository = ShiftRepository(db.shiftDao())

            CoroutineScope(Dispatchers.IO).launch {
                val pattern = repository.getShiftPattern()
                val overridesList = repository.getAllDayOverrides()
                AlarmScheduler.scheduleAlarmsForNext30Days(context, pattern, overridesList)
            }
        }
    }
}
