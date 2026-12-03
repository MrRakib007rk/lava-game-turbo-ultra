package com.rk.lavadashboard.benchmark

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.rk.lavadashboard.ui.ThemeManager
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.max

/**
 * Pure-Canvas 1080x640 PNG telemetry report card generator & Gallery/Share exporter.
 */
object BenchmarkCardRenderer {

    private const val CARD_W = 1080
    private const val CARD_H = 640
    private const val BG_OBSIDIAN = 0xFF090B0E.toInt()
    private const val TILE_SURFACE = 0xFF12161E.toInt()
    private const val TILE_BORDER = 0xFF232A38.toInt()
    private const val TEXT_PRIMARY = 0xFFF4F6FA.toInt()
    private const val TEXT_SECONDARY = 0xFF94A3B8.toInt()
    private const val COLOR_GOOD = 0xFF00E676.toInt()
    private const val COLOR_WARN = 0xFFFFB300.toInt()
    private const val COLOR_LOW = 0xFFFF1744.toInt()

    @JvmStatic
    fun renderAndSavePng(context: Context, summary: SessionBenchmarkRecorder.SessionSummary): File? {
        val accent = ThemeManager.getAccentColor(context)
        val bitmap = Bitmap.createBitmap(CARD_W, CARD_H, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            drawCard(context, canvas, summary, accent)

            val reportsDir = File(context.cacheDir, "reports")
            if (!reportsDir.exists()) reportsDir.mkdirs()
            val fileName = "GameTurbo_Report_${System.currentTimeMillis()}.png"
            val cacheFile = File(reportsDir, fileName)
            FileOutputStream(cacheFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }

            saveToPicturesGallery(context, bitmap, fileName)
            return cacheFile
        } catch (_: Throwable) {
            return null
        } finally {
            bitmap.recycle()
        }
    }

    @JvmStatic
    fun shareReportCard(context: Context, pngFile: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pngFile
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Game Turbo Ultra Match Telemetry")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, "Share Match Telemetry Card").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    @JvmStatic
    fun shareLastMatchCard(context: Context) {
        val summary = SessionBenchmarkRecorder.getLastSummary()
        if (summary == null) {
            android.widget.Toast.makeText(
                context,
                "No recorded match session with FPS data yet.",
                android.widget.Toast.LENGTH_SHORT
            ).show()
            return
        }
        val png = renderAndSavePng(context, summary)
        if (png == null) {
            android.widget.Toast.makeText(
                context,
                "Failed to render match telemetry card.",
                android.widget.Toast.LENGTH_SHORT
            ).show()
            return
        }
        shareReportCard(context, png)
    }

    private fun drawCard(
        context: Context,
        canvas: Canvas,
        summary: SessionBenchmarkRecorder.SessionSummary,
        accent: Int
    ) {
        val boldFont = ThemeManager.getTypeface(context, Typeface.BOLD)
        val regFont = ThemeManager.getTypeface(context, Typeface.NORMAL)

        // Matte Obsidian Base & Accent Border
        canvas.drawColor(BG_OBSIDIAN)
        val outerBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = accent
        }
        canvas.drawRoundRect(RectF(8f, 8f, CARD_W - 8f, CARD_H - 8f), 22f, 22f, outerBorder)

        // Top Header
        val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textSize = 20f
            typeface = boldFont
            letterSpacing = 0.08f
        }
        canvas.drawText("GAME TURBO ULTRA // MATCH TELEMETRY", 44f, 54f, tagPaint)

        val gamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_PRIMARY
            textSize = 36f
            typeface = boldFont
        }
        canvas.drawText(summary.gameLabel, 44f, 98f, gamePaint)

        val mins = summary.durationSec / 60
        val secs = summary.durationSec % 60
        val durationStr = String.format(Locale.US, "%02d:%02d", mins, secs)
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_SECONDARY
            textSize = 20f
            typeface = regFont
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("DURATION $durationStr  |  ${resolveDeviceAndSocLabel()}", CARD_W - 44f, 54f, metaPaint)
        canvas.drawText("${summary.sampleCount} FPS SAMPLES  |  MIN ${summary.minFps}  MAX ${summary.maxFps}", CARD_W - 44f, 94f, metaPaint)

        // 4 KPI Tiles
        val tileTop = 130f
        val tileBottom = 276f
        val tileGap = 20f
        val totalW = CARD_W - 88f
        val tileW = (totalW - tileGap * 3f) / 4f

        val drain = (summary.startBatteryPct - summary.endBatteryPct).coerceAtLeast(0)
        val drainText = if (summary.avgPowerWatts > 0f) {
            String.format(Locale.US, "-%d%% / %.1fW", drain, summary.avgPowerWatts)
        } else {
            "-${drain}%"
        }
        val tempText = if (summary.peakTempC > 0f) {
            String.format(Locale.US, "%.1f °C", summary.peakTempC)
        } else {
            "-- °C"
        }

        val kpiLabels = arrayOf("AVG FPS", "1% LOW FPS", "PEAK TEMP", "BATTERY DRAIN")
        val kpiValues = arrayOf(
            String.format(Locale.US, "%.1f", summary.avgFps),
            summary.onePercentLowFps.toString(),
            tempText,
            drainText
        )
        val kpiColors = intArrayOf(
            if (summary.avgFps >= 55f) COLOR_GOOD else if (summary.avgFps >= 35f) COLOR_WARN else COLOR_LOW,
            if (summary.onePercentLowFps >= 45) COLOR_GOOD else if (summary.onePercentLowFps >= 30) COLOR_WARN else COLOR_LOW,
            if (summary.peakTempC >= 43f) COLOR_LOW else if (summary.peakTempC >= 40f) COLOR_WARN else accent,
            TEXT_PRIMARY
        )

        val tileFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = TILE_SURFACE
        }
        val tileStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = TILE_BORDER
        }
        val kpiLblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_SECONDARY
            textSize = 18f
            typeface = boldFont
            letterSpacing = 0.06f
        }
        val kpiValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 40f
            typeface = boldFont
            fontFeatureSettings = "tnum"
        }

        for (i in 0 until 4) {
            val left = 44f + i * (tileW + tileGap)
            val rect = RectF(left, tileTop, left + tileW, tileBottom)
            canvas.drawRoundRect(rect, 16f, 16f, tileFillPaint)
            canvas.drawRoundRect(rect, 16f, 16f, tileStrokePaint)
            canvas.drawText(kpiLabels[i], left + 20f, tileTop + 38f, kpiLblPaint)
            kpiValPaint.color = kpiColors[i]
            kpiValPaint.textSize = if (i == 3 && drainText.length > 8) 32f else 42f
            canvas.drawText(kpiValues[i], left + 20f, tileBottom - 32f, kpiValPaint)
        }

        // Bottom Half: 120-Point FPS Stability Line Chart
        val chartRect = RectF(44f, 304f, CARD_W - 44f, CARD_H - 34f)
        canvas.drawRoundRect(chartRect, 18f, 18f, tileFillPaint)
        canvas.drawRoundRect(chartRect, 18f, 18f, tileStrokePaint)

        canvas.drawText("FPS STABILITY TIMELINE (120-POINT)", chartRect.left + 24f, chartRect.top + 36f, kpiLblPaint)

        val plotLeft = chartRect.left + 68f
        val plotRight = chartRect.right - 28f
        val plotTop = chartRect.top + 58f
        val plotBottom = chartRect.bottom - 26f
        val plotW = plotRight - plotLeft
        val plotH = plotBottom - plotTop

        var maxPoint = 0f
        for (i in 0 until summary.timelineCount) {
            if (summary.timelinePoints[i] > maxPoint) maxPoint = summary.timelinePoints[i]
        }
        val maxScale = max(120f, maxPoint)

        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
            color = 0x26FFFFFF
        }
        val axisTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_SECONDARY
            textSize = 16f
            typeface = regFont
            textAlign = Paint.Align.RIGHT
            fontFeatureSettings = "tnum"
        }
        val refs = intArrayOf(60, 90, 120)
        for (ref in refs) {
            val y = plotBottom - plotH * (ref / maxScale).coerceIn(0f, 1f)
            canvas.drawLine(plotLeft, y, plotRight, y, gridPaint)
            canvas.drawText("$ref", plotLeft - 12f, y + 6f, axisTextPaint)
        }

        if (summary.timelineCount >= 2) {
            val segPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 4.5f
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            val stepX = plotW / (summary.timelineCount - 1)
            var prevX = plotLeft
            var prevY = plotBottom - plotH * (summary.timelinePoints[0] / maxScale).coerceIn(0f, 1f)
            for (i in 1 until summary.timelineCount) {
                val fps = summary.timelinePoints[i]
                val currX = plotLeft + i * stepX
                val currY = plotBottom - plotH * (fps / maxScale).coerceIn(0f, 1f)
                segPaint.color = when {
                    fps >= 55f -> COLOR_GOOD
                    fps >= 35f -> COLOR_WARN
                    else -> COLOR_LOW
                }
                canvas.drawLine(prevX, prevY, currX, currY, segPaint)
                prevX = currX
                prevY = currY
            }
        }
    }

    private fun saveToPicturesGallery(context: Context, bitmap: Bitmap, fileName: String) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/GameTurbo_Reports")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return
                resolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } else {
                @Suppress("DEPRECATION")
                val picsDir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                    "GameTurbo_Reports"
                )
                if (!picsDir.exists()) picsDir.mkdirs()
                val outFile = File(picsDir, fileName)
                FileOutputStream(outFile).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), arrayOf("image/png"), null)
            }
        } catch (_: Throwable) {
            // Gallery copy is best-effort; cacheFile share still succeeds via FileProvider.
        }
    }

    private fun resolveDeviceAndSocLabel(): String {
        val model = Build.MODEL?.trim().orEmpty().ifEmpty { "Android Device" }
        val rawSoc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL?.trim().orEmpty().ifEmpty { Build.HARDWARE?.trim().orEmpty() }
        } else {
            Build.HARDWARE?.trim().orEmpty()
        }
        val socLabel = when {
            rawSoc.contains("MT6878", ignoreCase = true) -> "Dimensity 7300"
            rawSoc.isNotBlank() -> rawSoc
            else -> "Unknown SoC"
        }
        return "$model \u2022 $socLabel"
    }
}
