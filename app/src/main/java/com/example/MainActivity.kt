package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.example.data.AppDatabase
import com.example.data.ShiftRepository
import com.example.ui.MainCalendarScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.ShiftViewModel
import com.example.viewmodel.ShiftViewModelFactory

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Initialize SQLite Room database structures
        val database = AppDatabase.getDatabase(applicationContext)
        val repository = ShiftRepository(database.shiftDao())

        // Instantiate primary calendar controller via factory injection
        val viewModel: ShiftViewModel by viewModels {
            ShiftViewModelFactory(application, repository)
        }

        enableEdgeToEdge()
        setContent {
            val isDarkTheme by viewModel.isDarkTheme.collectAsState()

            MyApplicationTheme(darkTheme = isDarkTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainCalendarScreen(viewModel)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Proactively refresh scheduled alarms in background thread on app resume
        try {
            val database = AppDatabase.getDatabase(applicationContext)
            val repository = ShiftRepository(database.shiftDao())
            val viewModel: ShiftViewModel by viewModels {
                ShiftViewModelFactory(application, repository)
            }
            viewModel.refreshAlarmsInBg()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
