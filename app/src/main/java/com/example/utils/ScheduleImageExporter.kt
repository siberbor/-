package com.example.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.DayOverrideEntity
import com.example.data.ShiftConfig
import com.example.data.ShiftPatternEntity
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ScheduleImageExporter {

    fun exportScheduleToImage(
        context: Context,
        title: String,
        datesList: List<String>,
        pattern: ShiftPatternEntity?,
        patternList: List<ShiftConfig>,
        overrides: Map<String, DayOverrideEntity>
    ): Uri? {
        val width = 1080
        val rowHeight = 120
        val headerHeight = 220
        val footerHeight = 120
        val height = headerHeight + (datesList.size * rowHeight) + footerHeight

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Draw background
        val bgPaint = Paint().apply {
            color = Color.parseColor("#121212") // Rich twilight primary dark
            style = Paint.Style.FILL
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // Draw header container
        val headerPaint = Paint().apply {
            color = Color.parseColor("#1F1F1F") // Card dark background
            style = Paint.Style.FILL
        }
        canvas.drawRect(0f, 0f, width.toFloat(), headerHeight.toFloat(), headerPaint)

        // Draw Title
        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 44f
            isAntiAlias = true
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(title, 50f, 100f, titlePaint)

        // Draw Subtitle / Export Time
        val subtitlePaint = Paint().apply {
            color = Color.parseColor("#888888")
            textSize = 26f
            isAntiAlias = true
        }
        val exportTime = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date())
        canvas.drawText("Экспорт графика от $exportTime (макс. 31 день)", 50f, 160f, subtitlePaint)

        // Divider
        val separatorPaint = Paint().apply {
            color = Color.parseColor("#2C2C2C")
            strokeWidth = 2f
            style = Paint.Style.STROKE
        }
        canvas.drawLine(0f, headerHeight.toFloat(), width.toFloat(), headerHeight.toFloat(), separatorPaint)

        val textPaint = Paint().apply {
            color = Color.WHITE
            textSize = 34f
            isAntiAlias = true
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtextPaint = Paint().apply {
            color = Color.parseColor("#888888")
            textSize = 24f
            isAntiAlias = true
        }
        val notesPaint = Paint().apply {
            color = Color.parseColor("#B0BEC5") // Soft slate notes
            textSize = 28f
            isAntiAlias = true
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
        }
        val badgeTextPaint = Paint().apply {
            textSize = 28f
            isAntiAlias = true
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val badgeBgPaint = Paint().apply {
            style = Paint.Style.FILL
            isAntiAlias = true
        }

        val sdfIn = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val sdfOutDate = SimpleDateFormat("d MMMM", Locale("ru"))
        val sdfOutDay = SimpleDateFormat("EEEE", Locale("ru"))

        var currentY = headerHeight.toFloat()

        for (dateStr in datesList) {
            val dayIndex = datesList.indexOf(dateStr)
            if (dayIndex % 2 == 1) {
                val rowBgPaint = Paint().apply {
                    color = Color.parseColor("#181818")
                    style = Paint.Style.FILL
                }
                canvas.drawRect(0f, currentY, width.toFloat(), currentY + rowHeight, rowBgPaint)
            }

            canvas.drawLine(0f, currentY + rowHeight, width.toFloat(), currentY + rowHeight, separatorPaint)

            // Date processing
            val parsedDate = sdfIn.parse(dateStr)
            val dateLabel = if (parsedDate != null) sdfOutDate.format(parsedDate) else dateStr
            val dayOfWeekLabel = if (parsedDate != null) sdfOutDay.format(parsedDate).replaceFirstChar { it.uppercase() } else ""

            canvas.drawText(dateLabel, 50f, currentY + 52f, textPaint)
            canvas.drawText(dayOfWeekLabel, 50f, currentY + 92f, subtextPaint)

            // Dynamic calculated shift type
            val shift = ShiftCalculator.getShiftForDate(dateStr, pattern, patternList, overrides[dateStr])
            if (shift != null) {
                // Background badge color
                val parsedColor = try {
                    Color.parseColor(shift.colorHex)
                } catch (e: Exception) {
                    Color.DKGRAY
                }
                badgeBgPaint.color = parsedColor

                val badgeX = 420f
                val badgeY = currentY + (rowHeight / 2f)
                val radius = 35f
                canvas.drawCircle(badgeX, badgeY, radius, badgeBgPaint)

                // Render matching inner text inside badge colored circle
                val isDarkBg = isColorDark(parsedColor)
                badgeTextPaint.color = if (isDarkBg) Color.WHITE else Color.BLACK
                val textBaselineY = badgeY - (badgeTextPaint.descent() + badgeTextPaint.ascent()) / 2
                canvas.drawText(shift.code, badgeX, textBaselineY, badgeTextPaint)

                // Render Shift full label next to circle
                val shiftNamePaint = Paint().apply {
                    color = Color.WHITE
                    textSize = 32f
                    isAntiAlias = true
                }
                canvas.drawText(shift.name, badgeX + 55f, currentY + (rowHeight / 2f) + 11f, shiftNamePaint)

                // Render daily notes if present
                val override = overrides[dateStr]
                val note = override?.notes ?: ""
                if (note.isNotEmpty()) {
                    val maxLen = 22
                    val displayNote = if (note.length > maxLen) note.take(maxLen - 3) + "..." else note
                    canvas.drawText(displayNote, width - 420f, currentY + (rowHeight / 2f) + 10f, notesPaint)
                }

                // Render Alarm bell if active
                if (shift.alarmEnabled) {
                    val labelAlarmPaint = Paint().apply {
                        color = Color.parseColor("#FFCA28") // Beautiful deep gold
                        textSize = 28f
                        isAntiAlias = true
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    }
                    canvas.drawText("⏰ ${shift.alarmTime}", width - 160f, currentY + (rowHeight / 2f) + 10f, labelAlarmPaint)
                }
            }

            currentY += rowHeight
        }

        // Draw footer brand credits
        val footerPaint = Paint().apply {
            color = Color.parseColor("#444444")
            textSize = 24f
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Создано в приложении 'Календарь Рабочих Смен'", (width / 2).toFloat(), height - 50f, footerPaint)

        // Compress and save to the shared Directory within App Cache
        return try {
            val cacheDir = File(context.cacheDir, "shared")
            if (!cacheDir.exists()) {
                cacheDir.mkdirs()
            }
            // Clear prior temporary shared prints
            cacheDir.listFiles()?.forEach { it.delete() }

            val file = File(cacheDir, "shift_schedule_${System.currentTimeMillis()}.png")
            val outputStream = FileOutputStream(file)
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, outputStream)
            outputStream.flush()
            outputStream.close()

            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun isColorDark(color: Int): Boolean {
        val darkness = 1 - (0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color)) / 255
        return darkness >= 0.5
    }
}
