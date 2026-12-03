package com.rk.lavadashboard.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import kotlin.math.max

/**
 * Zero-allocation 60-sample FPS sparkline view for DualWingCockpitView.
 * Strictly non-clickable/non-focusable so center-gap dismissal remains unobstructed.
 */
class FrameTimeSparklineView(context: Context) : View(context) {

    companion object {
        private const val CAPACITY = 60
        private const val COLOR_GOOD = 0xFF00E676.toInt()
        private const val COLOR_WARN = 0xFFFFB300.toInt()
        private const val COLOR_LOW = 0xFFFF1744.toInt()
    }

    private val density = resources.displayMetrics.density
    private val samples = FloatArray(CAPACITY)
    private var head = 0
    private var count = 0
    private var accentColor = ThemeManager.getAccentColor(context)
    private var shizukuAvailable = true

    private val bgRect = RectF()
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0x99090B0E.toInt()
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f * density
        color = 0x33FFFFFF
    }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 0.8f * density
        color = 0x22FFFFFF
    }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val dashedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.2f * density
        color = 0x55FFFFFF
        pathEffect = DashPathEffect(floatArrayOf(6f * density, 4f * density), 0f)
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 8.5f * density
        typeface = ThemeManager.getTypeface(context, Typeface.BOLD)
        color = 0xB3FFFFFF.toInt()
    }
    private val baselinePath = Path()

    init {
        isClickable = false
        isFocusable = false
        isFocusableInTouchMode = false
    }

    fun pushFpsSample(fps: Int) {
        if (fps <= 0) return
        samples[head] = fps.toFloat()
        head = (head + 1) % CAPACITY
        if (count < CAPACITY) count++
        invalidate()
    }

    fun clearSamples() {
        head = 0
        count = 0
        invalidate()
    }

    fun setAccentColor(color: Int) {
        accentColor = color
        borderPaint.color = Color.argb(90, Color.red(color), Color.green(color), Color.blue(color))
        invalidate()
    }

    fun setShizukuAvailable(available: Boolean) {
        if (shizukuAvailable != available) {
            shizukuAvailable = available
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val corner = 8f * density
        bgRect.set(0.5f * density, 0.5f * density, w - 0.5f * density, h - 0.5f * density)
        canvas.drawRoundRect(bgRect, corner, corner, bgPaint)
        canvas.drawRoundRect(bgRect, corner, corner, borderPaint)

        val padX = 6f * density
        val padY = 5f * density
        val plotW = max(1f, w - padX * 2f)
        val plotH = max(1f, h - padY * 2f)

        var maxSample = 0f
        if (count > 0) {
            val start = if (count == CAPACITY) head else 0
            for (i in 0 until count) {
                val v = samples[(start + i) % CAPACITY]
                if (v > maxSample) maxSample = v
            }
        }
        val maxScale = max(120f, maxSample)

        // Subtle horizontal reference grid lines (30 / 60 / 90 / 120 FPS)
        val refs = floatArrayOf(30f, 60f, 90f, 120f)
        for (ref in refs) {
            val y = padY + plotH * (1f - (ref / maxScale).coerceIn(0f, 1f))
            canvas.drawLine(padX, y, padX + plotW, y, gridPaint)
        }

        if (count < 2) {
            val midY = padY + plotH * 0.62f
            baselinePath.reset()
            baselinePath.moveTo(padX, midY)
            baselinePath.lineTo(padX + plotW, midY)
            canvas.drawPath(baselinePath, dashedPaint)

            val label = if (shizukuAvailable) "WAITING FOR GAME FRAMES" else "FPS GRAPH (NEEDS SHIZUKU)"
            val textY = (h * 0.5f) - ((labelPaint.descent() + labelPaint.ascent()) * 0.5f)
            canvas.drawText(label, w * 0.5f, textY, labelPaint)
            return
        }

        val start = if (count == CAPACITY) head else 0
        val stepX = plotW / max(1, count - 1)
        var prevX = padX
        var prevV = samples[start % CAPACITY]
        var prevY = padY + plotH * (1f - (prevV / maxScale).coerceIn(0f, 1f))

        for (i in 1 until count) {
            val currV = samples[(start + i) % CAPACITY]
            val currX = padX + i * stepX
            val currY = padY + plotH * (1f - (currV / maxScale).coerceIn(0f, 1f))
            linePaint.color = when {
                currV >= 55f -> COLOR_GOOD
                currV >= 35f -> COLOR_WARN
                else -> COLOR_LOW
            }
            canvas.drawLine(prevX, prevY, currX, currY, linePaint)
            prevX = currX
            prevY = currY
        }
    }
}
