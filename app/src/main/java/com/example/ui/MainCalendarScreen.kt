package com.example.ui

import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.Converters
import com.example.data.DayOverrideEntity
import com.example.data.ShiftConfig
import com.example.data.ShiftPatternEntity
import com.example.utils.ShiftCalculator
import com.example.viewmodel.ShiftViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainCalendarScreen(viewModel: ShiftViewModel) {
    val context = LocalContext.current
    val currentCalendarState by viewModel.currentCalendar.collectAsState()
    val selectedDateStr by viewModel.selectedDateStr.collectAsState()
    val shiftPattern by viewModel.shiftPattern.collectAsState()
    val allOverrides by viewModel.allDayOverrides.collectAsState()
    val isDarkTheme by viewModel.isDarkTheme.collectAsState()

    val converters = remember { Converters() }
    val patternList = remember(shiftPattern) {
        converters.fromString(shiftPattern?.patternJson)
    }
    val overridesMap = remember(allOverrides) {
        allOverrides.associateBy { it.dateStr }
    }

    // Capture share Uri from shared flow
    LaunchedEffect(Unit) {
        viewModel.shareUri.collect { uri ->
            if (uri != null) {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Поделиться графиком смен"))
            } else {
                Toast.makeText(context, "Ошибка подготовки изображения", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Control parameters for secondary setting dialogs
    var showPatternSettings by remember { mutableStateOf(false) }
    var showDayEditor by remember { mutableStateOf(false) }

    // Standard year calendar calculations
    val datesOfGrid = remember(currentCalendarState) {
        getDatesForMonth(currentCalendarState)
    }

    val monthName = remember(currentCalendarState) {
        val sdf = SimpleDateFormat("LLLL yyyy", Locale("ru"))
        sdf.format(currentCalendarState.time).replaceFirstChar { it.uppercase() }
    }

    // Determine current month integer (0..11) for off-month color tint fade
    val activeMonthInt = currentCalendarState.get(Calendar.MONTH)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Календарь Смен",
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    )
                },
                actions = {
                    // Export to Image button
                    IconButton(
                        onClick = {
                            // Extract dates that correspond strictly to the currently viewed month
                            val activeMonthDates = getDatesForStrictMonth(currentCalendarState)
                            viewModel.exportActiveMonthImage(
                                title = "График смен: $monthName",
                                dates = activeMonthDates
                            )
                        },
                        modifier = Modifier.testTag("export_schedule_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Экспортировать график в изображение"
                        )
                    }

                    // Night/Light Comfort Toggle
                    IconButton(
                        onClick = { viewModel.toggleTheme() },
                        modifier = Modifier.testTag("toggle_theme_button")
                    ) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = "Сменить тему"
                        )
                    }

                    // Edit pattern settings
                    IconButton(
                        onClick = { showPatternSettings = true },
                        modifier = Modifier.testTag("show_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Настройки графика"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Month Navigation controls
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { viewModel.setCalendarMonth(-1) },
                        modifier = Modifier.testTag("prev_month_button")
                    ) {
                        Icon(Icons.Default.ArrowBackIosNew, contentDescription = "Прошлый месяц")
                    }

                    Text(
                        text = monthName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )

                    // Reset today button
                    TextButton(
                        onClick = {
                            viewModel.currentCalendar.value = Calendar.getInstance()
                            viewModel.selectDate(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()))
                        },
                        modifier = Modifier.testTag("today_button")
                    ) {
                        Text("Сегодня", fontWeight = FontWeight.SemiBold)
                    }

                    IconButton(
                        onClick = { viewModel.setCalendarMonth(1) },
                        modifier = Modifier.testTag("next_month_button")
                    ) {
                        Icon(Icons.Default.ArrowForwardIos, contentDescription = "Следующий месяц")
                    }
                }
            }

            // Weekdays Headers row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                val weekDays = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
                weekDays.forEach { day ->
                    Text(
                        text = day,
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 4.dp),
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                    )
                }
            }

            // Calendar Grid Container (with 48dp cells touch compliance)
            LazyVerticalGrid(
                columns = GridCells.Fixed(7),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1.2f)
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                items(datesOfGrid) { dateStr ->
                    val isSelected = dateStr == selectedDateStr
                    val parsedDate = remember(dateStr) { ShiftCalculator.parseDate(dateStr) }
                    val cal = remember(parsedDate) {
                        Calendar.getInstance().apply {
                            if (parsedDate != null) time = parsedDate
                        }
                    }
                    val isCurrentMonth = cal.get(Calendar.MONTH) == activeMonthInt
                    val dayOfMonth = cal.get(Calendar.DAY_OF_MONTH).toString()

                    val shift = remember(dateStr, shiftPattern, patternList, overridesMap) {
                        ShiftCalculator.getShiftForDate(dateStr, shiftPattern, patternList, overridesMap[dateStr])
                    }
                    val dayOverride = overridesMap[dateStr]

                    Column(
                        modifier = Modifier
                            .aspectRatio(0.85f)
                            .padding(2.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f)
                                else Color.Transparent
                            )
                            .clickable {
                                viewModel.selectDate(dateStr)
                                showDayEditor = true
                            }
                            .border(
                                width = if (isSelected) 1.5.dp else 0.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .testTag("calendar_cell_$dateStr"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Date label representation
                        Text(
                            text = dayOfMonth,
                            fontSize = 14.sp,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                            color = if (isCurrentMonth) {
                                MaterialTheme.colorScheme.onBackground
                            } else {
                                MaterialTheme.colorScheme.onBackground.copy(alpha = 0.35f)
                            },
                            modifier = Modifier.padding(top = 4.dp)
                        )

                        // Visual shift config circle badge
                        if (shift != null) {
                            val badgeColor = remember(shift.colorHex) {
                                try {
                                    Color(android.graphics.Color.parseColor(shift.colorHex))
                                } catch (e: Exception) {
                                    Color.Gray
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(badgeColor),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = shift.code,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.size(24.dp))
                        }

                        // Bottom symbols row: alarms and note alerts
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(12.dp)
                                .padding(bottom = 2.dp)
                        ) {
                            if (dayOverride != null && !dayOverride.notes.isNullOrEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                            }
                            if (shift != null && shift.alarmEnabled) {
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "⏰",
                                    fontSize = 8.sp
                                )
                            }
                        }
                    }
                }
            }

            // Display Brief card about selected day at the bottom
            val focusedOverride = overridesMap[selectedDateStr]
            val focusedShift = remember(selectedDateStr, shiftPattern, patternList, overridesMap) {
                ShiftCalculator.getShiftForDate(selectedDateStr, shiftPattern, patternList, focusedOverride)
            }
            val formattedSelectedDate = remember(selectedDateStr) {
                val parsed = ShiftCalculator.parseDate(selectedDateStr)
                if (parsed != null) {
                    SimpleDateFormat("EEEE, d MMMM yyyy", Locale("ru")).format(parsed)
                        .replaceFirstChar { it.uppercase() }
                } else selectedDateStr
            }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp)
                    .clickable { showDayEditor = true }
                    .testTag("focused_day_info_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = formattedSelectedDate,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (focusedShift != null) "Смена: ${focusedShift.name} (${focusedShift.code})" else "График не настроен",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                            )
                        }

                        if (focusedShift != null && focusedShift.alarmEnabled) {
                            Badge(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            ) {
                                Text("⏰ Будильник: ${focusedShift.alarmTime}", fontSize = 11.sp, modifier = Modifier.padding(4.dp))
                            }
                        }
                    }

                    if (focusedOverride != null && !focusedOverride.notes.isNullOrEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(
                                imageVector = Icons.Outlined.EditNote,
                                contentDescription = "Заметка",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = focusedOverride.notes,
                                fontSize = 13.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                                style = androidx.compose.ui.text.TextStyle(lineHeight = 16.sp)
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "+ Нажмите, чтобы добавить заметки или изменить будильник",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }

    // Modal popup Day Override & Notes Editor Dialog
    if (showDayEditor) {
        val focusedOverride = overridesMap[selectedDateStr]
        val focusedShift = remember(selectedDateStr, shiftPattern, patternList, overridesMap) {
            ShiftCalculator.getShiftForDate(selectedDateStr, shiftPattern, patternList, focusedOverride)
        }
        val textDateHeader = remember(selectedDateStr) {
            val parsed = ShiftCalculator.parseDate(selectedDateStr)
            if (parsed != null) {
                SimpleDateFormat("d MMMM yyyy", Locale("ru")).format(parsed)
            } else selectedDateStr
        }

        DayDetailsEditorDialog(
            dateStr = selectedDateStr,
            dateHeaderStr = textDateHeader,
            currentOverride = focusedOverride,
            currentCalculatedShift = focusedShift,
            patternShifts = patternList,
            onDismiss = { showDayEditor = false },
            onSave = { shiftCode, alarmOn, alarmTime, noteText ->
                viewModel.saveDayOverride(selectedDateStr, shiftCode, alarmOn, alarmTime, noteText)
                showDayEditor = false
            },
            onResetToPattern = {
                viewModel.deleteDayOverride(selectedDateStr)
                showDayEditor = false
            }
        )
    }

    // Modal Shift Rotation Setup Panel
    if (showPatternSettings) {
        PatternSettingsDialog(
            currentPattern = shiftPattern,
            patternShifts = patternList,
            onDismiss = { showPatternSettings = false },
            onSavePattern = { dateStr, newList ->
                viewModel.saveDayOverride(dateStr, null, null, null, null) // ensure anchor is active
                viewModel.setAnchorDate(dateStr)
                viewModel.savePatternList(newList)
                showPatternSettings = false
            }
        )
    }
}

// Dialog to edit individual day shift details, write notes, and toggling alarms
@Composable
fun DayDetailsEditorDialog(
    dateStr: String,
    dateHeaderStr: String,
    currentOverride: DayOverrideEntity?,
    currentCalculatedShift: ShiftConfig?,
    patternShifts: List<ShiftConfig>,
    onDismiss: () -> Unit,
    onSave: (shiftCode: String?, alarmOn: Boolean?, alarmTime: String?, note: String?) -> Unit,
    onResetToPattern: () -> Unit
) {
    val context = LocalContext.current
    var notes by remember { mutableStateOf(currentOverride?.notes ?: "") }
    var alarmOn by remember { mutableStateOf(currentCalculatedShift?.alarmEnabled ?: false) }
    var alarmTime by remember { mutableStateOf(currentCalculatedShift?.alarmTime ?: "07:00") }

    // Active shift code tracking (either standard or overridden)
    var selectedShiftCode by remember {
        mutableStateOf<String?>(currentOverride?.shiftCode)
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
                .testTag("day_editor_dialog"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Column {
                        Text(
                            text = dateHeaderStr,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Настройка смены и заметок на день",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                        )
                    }
                }

                // Part 1: Shift type selection (including special nodes for vacation / sick days!)
                item {
                    Text(
                        text = "Смена на этот день (Переопределить):",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Options: Pattern shifts + special holiday/sick shifts
                        val listAvailableOptions = patternShifts.map { it.code } + listOf("ОТП", "БОЛ")
                        listAvailableOptions.forEach { code ->
                            val isChosen = if (selectedShiftCode == null && code == currentCalculatedShift?.code && currentOverride?.shiftCode == null) {
                                true
                            } else {
                                selectedShiftCode == code
                            }

                            val matchedColor = when (code) {
                                "ОТП" -> Color(0xFF4CAF50)
                                "БОЛ" -> Color(0xFFF44336)
                                else -> {
                                    val match = patternShifts.find { it.code == code }
                                    if (match != null) Color(android.graphics.Color.parseColor(match.colorHex)) else Color.Gray
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(if (isChosen) matchedColor else matchedColor.copy(alpha = 0.25f))
                                    .border(
                                        width = if (isChosen) 2.dp else 0.dp,
                                        color = if (isChosen) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        selectedShiftCode = code
                                        // Auto load preset alarms if code matches pattern shifts for fluid UX
                                        patternShifts.find { it.code == code }?.let {
                                            alarmOn = it.alarmEnabled
                                            alarmTime = it.alarmTime
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = code,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isChosen) Color.White else matchedColor
                                )
                            }
                        }
                    }
                }

                // Part 2: Working smart alarm configuration
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                RoundedCornerShape(12.dp)
                            )
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Alarm,
                                    contentDescription = "Будильник",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Будильник в смену",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                            Switch(
                                checked = alarmOn,
                                onCheckedChange = { alarmOn = it },
                                modifier = Modifier.testTag("alarm_switch")
                            )
                        }

                        if (alarmOn) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        // Show Material Standard Time Picker
                                        val initialParts = alarmTime.split(":")
                                        val pHour = initialParts.getOrNull(0)?.toIntOrNull() ?: 7
                                        val pMin = initialParts.getOrNull(1)?.toIntOrNull() ?: 0

                                        TimePickerDialog(
                                            context,
                                            { _, hour, minute ->
                                                alarmTime = String.format(Locale.US, "%02d:%02d", hour, minute)
                                            },
                                            pHour,
                                            pMin,
                                            true
                                        ).show()
                                    }
                                    .border(
                                        width = 1.dp,
                                        color = MaterialTheme.colorScheme.outline,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .padding(vertical = 12.dp, horizontal = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Время звонка:", fontSize = 13.sp)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = alarmTime,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Black,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Калибровать время",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Part 3: Writing Shift/Date Notes
                item {
                    Column {
                        Text(
                            text = "Заметка на день:",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            placeholder = { Text("Напишите дела, контакты, часы...") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(90.dp)
                                .testTag("note_input_field"),
                            maxLines = 3,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent
                            )
                        )
                    }
                }

                // Actions buttons
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Reset Day Override
                        TextButton(
                            onClick = onResetToPattern,
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.testTag("reset_override_button")
                        ) {
                            Text("Сбросить")
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        TextButton(onClick = onDismiss) {
                            Text("Отмена")
                        }

                        Button(
                            onClick = {
                                onSave(selectedShiftCode, alarmOn, alarmTime, notes)
                            },
                            modifier = Modifier.testTag("save_override_button")
                        ) {
                            Text("Сохранить")
                        }
                    }
                }
            }
        }
    }
}

// Dialog to edit global Shift Rotation patterns & anchor date
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PatternSettingsDialog(
    currentPattern: ShiftPatternEntity?,
    patternShifts: List<ShiftConfig>,
    onDismiss: () -> Unit,
    onSavePattern: (anchorDate: String, items: List<ShiftConfig>) -> Unit
) {
    var anchorDateStr by remember {
        mutableStateOf(currentPattern?.anchorDateStr ?: SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()))
    }

    // Copy editable list state
    val listState = remember { mutableStateListOf<ShiftConfig>().apply { addAll(patternShifts) } }

    // Dialog state for editing specific shift in rotation sequence
    var editingShiftIndex by remember { mutableStateOf<Int?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp)
                .testTag("pattern_settings_dialog"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                Text(
                    text = "Шаблон Графика",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Рассчитывает график смен на весь год вперед",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Anchor Date Selection (the seed of propagation)
                Text(
                    text = "Дата отсчета (Базовая дата):",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = anchorDateStr,
                    onValueChange = { anchorDateStr = it },
                    label = { Text("Дата в формате ГГГГ-ММ-ДД") },
                    placeholder = { Text("Например: 2026-05-01") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("anchor_date_input"),
                    singleLine = true,
                    leadingIcon = {
                        Icon(Icons.Default.CalendarToday, contentDescription = "Календарь")
                    }
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Sequence layout header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Чередование смен в цикле:",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyLarge
                    )

                    TextButton(
                        onClick = {
                            val hexArray = listOf("#FF5722", "#3F51B5", "#607D8B", "#FFC107", "#009688")
                            val randomHex = hexArray.random()
                            listState.add(
                                ShiftConfig(
                                    code = "С${listState.size + 1}",
                                    name = "Новая смена",
                                    colorHex = randomHex,
                                    alarmEnabled = false,
                                    alarmTime = "08:00"
                                )
                            )
                        },
                        modifier = Modifier.testTag("add_shift_pattern_button")
                    ) {
                        Text("+ Добавить")
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Scrollable editable shift items
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 240.dp)
                ) {
                    itemsIndexed(listState) { idx, item ->
                        val itemColor = remember(item.colorHex) {
                            try {
                                Color(android.graphics.Color.parseColor(item.colorHex))
                            } catch (e: Exception) {
                                Color.Gray
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .background(
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                                    RoundedCornerShape(8.dp)
                                )
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(itemColor),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = item.code,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = item.name,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        text = if (item.alarmEnabled) "Будильник: ${item.alarmTime}" else "Без будильника",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                                    )
                                }
                            }

                            Row {
                                IconButton(
                                    onClick = { editingShiftIndex = idx },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Редактировать смену",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                if (listState.size > 2) {
                                    IconButton(
                                        onClick = { listState.removeAt(idx) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Улить смену из шаблона",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Отмена")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (anchorDateStr.trim().isEmpty()) {
                                return@Button
                            }
                            onSavePattern(anchorDateStr, listState.toList())
                        },
                        modifier = Modifier.testTag("save_pattern_button")
                    ) {
                        Text("Применить")
                    }
                }
            }
        }
    }

    // Secondary sub-dialog for editing item inside sequence
    if (editingShiftIndex != null) {
        val targetIdx = editingShiftIndex!!
        val shiftItem = listState[targetIdx]

        ShiftItemDetailEditorDialog(
            shiftConfig = shiftItem,
            onDismiss = { editingShiftIndex = null },
            onSave = { updated ->
                listState[targetIdx] = updated
                editingShiftIndex = null
            }
        )
    }
}

// Nested Editor dialog for specific shift config settings (code, name, hex color, default alarms)
@Composable
fun ShiftItemDetailEditorDialog(
    shiftConfig: ShiftConfig,
    onDismiss: () -> Unit,
    onSave: (ShiftConfig) -> Unit
) {
    val context = LocalContext.current
    var code by remember { mutableStateOf(shiftConfig.code) }
    var name by remember { mutableStateOf(shiftConfig.name) }
    var colorHex by remember { mutableStateOf(shiftConfig.colorHex) }
    var alarmEnabled by remember { mutableStateOf(shiftConfig.alarmEnabled) }
    var alarmTime by remember { mutableStateOf(shiftConfig.alarmTime) }

    val presetColors = listOf("#FF5722", "#3F51B5", "#607D8B", "#FFC107", "#009688", "#E91E63", "#9C27B0", "#03A9F4", "#4CAF50")

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
                .testTag("shift_detail_dialog"),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Параметры смены",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = code,
                        onValueChange = { if (it.length <= 4) code = it },
                        label = { Text("Код") },
                        placeholder = { Text("Д") },
                        modifier = Modifier
                            .width(80.dp)
                            .testTag("shift_code_input"),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Название смены") },
                        placeholder = { Text("Дневная") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("shift_name_input"),
                        singleLine = true
                    )
                }

                // Palette selection
                Text("Цветовой маркер:", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    presetColors.forEach { hex ->
                        val isChosen = colorHex.uppercase() == hex.uppercase()
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(android.graphics.Color.parseColor(hex)))
                                .border(
                                    width = if (isChosen) 2.5.dp else 0.dp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    shape = CircleShape
                                )
                                .clickable { colorHex = hex }
                        )
                    }
                }

                // Alarm defaults toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Будильник по умолчанию:", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Switch(checked = alarmEnabled, onCheckedChange = { alarmEnabled = it })
                }

                if (alarmEnabled) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val parts = alarmTime.split(":")
                                val hour = parts.getOrNull(0)?.toIntOrNull() ?: 7
                                val minute = parts.getOrNull(1)?.toIntOrNull() ?: 0

                                TimePickerDialog(
                                    context,
                                    { _, hr, min ->
                                        alarmTime = String.format(Locale.US, "%02d:%02d", hr, min)
                                    },
                                    hour,
                                    minute,
                                    true
                                ).show()
                            }
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Время будильника:", fontSize = 12.sp)
                        Text(
                            text = alarmTime,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) {
                        Text("Отмена")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (code.trim().isEmpty() || name.trim().isEmpty()) return@Button
                            onSave(
                                ShiftConfig(
                                    code = code.trim().uppercase(),
                                    name = name.trim(),
                                    colorHex = colorHex,
                                    alarmEnabled = alarmEnabled,
                                    alarmTime = alarmTime
                                )
                            )
                        },
                        modifier = Modifier.testTag("save_shift_detail_button")
                    ) {
                        Text("ОК")
                    }
                }
            }
        }
    }
}

// Mathematical Helper classes for compiling Grid Views and Strict Month date lists
fun getDatesForMonth(calendar: Calendar): List<String> {
    val tempCal = Calendar.getInstance().apply {
        time = calendar.time
        set(Calendar.DAY_OF_MONTH, 1)
    }

    val dayOfWeek1st = tempCal.get(Calendar.DAY_OF_WEEK)
    val prefixEmptyDays = when (dayOfWeek1st) {
        Calendar.MONDAY -> 0
        Calendar.TUESDAY -> 1
        Calendar.WEDNESDAY -> 2
        Calendar.THURSDAY -> 3
        Calendar.FRIDAY -> 4
        Calendar.SATURDAY -> 5
        Calendar.SUNDAY -> 6
        else -> 0
    }

    val startCal = Calendar.getInstance().apply {
        time = tempCal.time
        add(Calendar.DAY_OF_MONTH, -prefixEmptyDays)
    }

    val datesList = mutableListOf<String>()
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    for (i in 0 until 42) {
        datesList.add(sdf.format(startCal.time))
        startCal.add(Calendar.DAY_OF_MONTH, 1)
    }
    return datesList
}

// Strict Month date calculator to draw printable schedules restricted to maximum 31 days
fun getDatesForStrictMonth(calendar: Calendar): List<String> {
    val tempCal = Calendar.getInstance().apply {
        time = calendar.time
        set(Calendar.DAY_OF_MONTH, 1)
    }
    val totalDays = tempCal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val datesList = mutableListOf<String>()
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    for (i in 1..totalDays) {
        tempCal.set(Calendar.DAY_OF_MONTH, i)
        datesList.add(sdf.format(tempCal.time))
    }
    return datesList
}

private fun isColorDark(color: Color): Boolean {
    // Basic luminance check
    val darkness = 1 - (0.299 * color.red + 0.587 * color.green + 0.114 * color.blue)
    return darkness >= 0.5
}
