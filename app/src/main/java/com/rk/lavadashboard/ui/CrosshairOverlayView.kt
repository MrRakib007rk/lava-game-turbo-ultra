package com.rk.lavadashboard.ui

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import com.rk.lavadashboard.haptics.HapticEngine
import kotlin.math.roundToInt

/**
 * Hardware-accelerated, zero-allocation tactical crosshair overlay and live X/Y calibrator.
 */
class CrosshairOverlayView(context: Context) : View(context) {

    private val density = resources.displayMetrics.density
    private var config = CrosshairConfig()

    private val mainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isDither = true
        strokeCap = Paint.Cap.ROUND
    }
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isDither = true
        strokeCap = Paint.Cap.ROUND
    }

    init {
        setLayerType(LAYER_TYPE_HARDWARE, null)
        applyConfig(config)
    }

    fun applyConfig(config: CrosshairConfig) {
        this.config = config.clamped()
        val alphaByte = (this.config.alpha * 255f).roundToInt().coerceIn(0, 255)
        mainPaint.color = (this.config.colorInt and 0x00FFFFFF) or (alphaByte shl 24)
        val shadowAlpha = (0xAA * this.config.alpha).roundToInt().coerceIn(0, 255)
        shadowPaint.color = (shadowAlpha shl 24)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f + config.offsetX
        val cy = height / 2f + config.offsetY

        val sizePx = config.sizeDp * density
        val thicknessPx = config.thicknessDp * density
        val gapPx = config.gapDp * density
        val shadowPad = 1f * density

        when (config.style) {
            CrosshairPrefs.STYLE_DOT -> {
                val r = thicknessPx * 1.4f
                shadowPaint.style = Paint.Style.FILL
                mainPaint.style = Paint.Style.FILL
                canvas.drawCircle(cx, cy, r + shadowPad, shadowPaint)
                canvas.drawCircle(cx, cy, r, mainPaint)
            }
            CrosshairPrefs.STYLE_CLASSIC_CROSS -> {
                drawCrossArms(canvas, cx, cy, sizePx, gapPx, thicknessPx, shadowPad, openTop = false)
            }
            CrosshairPrefs.STYLE_CIRCLE_DOT -> {
                val ringRadius = sizePx * 0.7f
                shadowPaint.style = Paint.Style.STROKE
                shadowPaint.strokeWidth = thicknessPx + (shadowPad * 2f)
                mainPaint.style = Paint.Style.STROKE
                mainPaint.strokeWidth = thicknessPx
                canvas.drawCircle(cx, cy, ringRadius, shadowPaint)
                canvas.drawCircle(cx, cy, ringRadius, mainPaint)

                val dotR = thicknessPx * 1.4f
                shadowPaint.style = Paint.Style.FILL
                mainPaint.style = Paint.Style.FILL
                canvas.drawCircle(cx, cy, dotR + shadowPad, shadowPaint)
                canvas.drawCircle(cx, cy, dotR, mainPaint)
            }
            CrosshairPrefs.STYLE_SNIPER_T -> {
                drawCrossArms(canvas, cx, cy, sizePx, gapPx, thicknessPx, shadowPad, openTop = true)
                val dotR = thicknessPx * 1.4f
                shadowPaint.style = Paint.Style.FILL
                mainPaint.style = Paint.Style.FILL
                canvas.drawCircle(cx, cy, dotR + shadowPad, shadowPaint)
                canvas.drawCircle(cx, cy, dotR, mainPaint)
            }
        }
    }

    private fun drawCrossArms(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        sizePx: Float,
        gapPx: Float,
        thicknessPx: Float,
        shadowPad: Float,
        openTop: Boolean
    ) {
        val outer = (gapPx + sizePx * 0.55f).coerceAtLeast(gapPx + 2f * density)
        shadowPaint.style = Paint.Style.STROKE
        shadowPaint.strokeWidth = thicknessPx + (shadowPad * 2f)
        mainPaint.style = Paint.Style.STROKE
        mainPaint.strokeWidth = thicknessPx

        // Left
        canvas.drawLine(cx - outer, cy, cx - gapPx, cy, shadowPaint)
        canvas.drawLine(cx - outer, cy, cx - gapPx, cy, mainPaint)
        // Right
        canvas.drawLine(cx + gapPx, cy, cx + outer, cy, shadowPaint)
        canvas.drawLine(cx + gapPx, cy, cx + outer, cy, mainPaint)
        // Bottom
        canvas.drawLine(cx, cy + gapPx, cx, cy + outer, shadowPaint)
        canvas.drawLine(cx, cy + gapPx, cx, cy + outer, mainPaint)
        // Top (omitted for Sniper T)
        if (!openTop) {
            canvas.drawLine(cx, cy - outer, cx, cy - gapPx, shadowPaint)
            canvas.drawLine(cx, cy - outer, cx, cy - gapPx, mainPaint)
        }
    }

    companion object {
        private val STYLE_LABELS = arrayOf("Dot", "Cross", "Circle", "T-Reticle")

        @JvmStatic
        fun showCustomizerDialog(
            context: Context,
            activePkg: String?,
            onChanged: ((CrosshairConfig) -> Unit)?
        ) {
            if (!com.rk.lavadashboard.billing.EntitlementManager.isProOrTrialActive(context)) {
                android.widget.Toast.makeText(
                    context,
                    "30-day Pro trial expired -- unlock Pro for Crosshair Studio",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
                com.rk.lavadashboard.billing.EntitlementManager.openUnlockScreen(context)
                return
            }
            val d = context.resources.displayMetrics.density
            fun dp(v: Int): Int = (v * d).roundToInt()

            val surfaceColor = ThemeManager.getSurfaceColor(context)
            val cardColor = ThemeManager.getCardBackgroundColor(context)
            val borderColor = ThemeManager.getCardBorderColor(context)
            val accentColor = ThemeManager.getAccentColor(context)
            val textPrimary = ThemeManager.getTextPrimary(context)
            val textSecondary = ThemeManager.getTextSecondary(context)

            var current = CrosshairPrefs.load(context, activePkg)

            val dialog = Dialog(context)
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
            dialog.setCancelable(true)

            val rootScroll = ScrollView(context).apply {
                isFillViewport = false
            }

            val container = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(14), dp(16), dp(14))
                background = GradientDrawable().apply {
                    setColor(surfaceColor)
                    cornerRadius = dp(16).toFloat()
                    setStroke(dp(1), borderColor)
                }
            }

            // Header Row
            val headerRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val titleCol = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
            }
            val titleTv = TextView(context).apply {
                text = "Crosshair Studio"
                setTextColor(textPrimary)
                textSize = 15f
                typeface = ThemeManager.getTypeface(context, Typeface.BOLD)
            }
            val subTv = TextView(context).apply {
                val targetLabel = activePkg?.takeIf { it.isNotBlank() } ?: "Global Default"
                text = "Profile: $targetLabel"
                setTextColor(textSecondary)
                textSize = 10.5f
                typeface = ThemeManager.getTypeface(context, Typeface.NORMAL)
            }
            titleCol.addView(titleTv)
            titleCol.addView(subTv)
            headerRow.addView(titleCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

            val btnDone = TextView(context).apply {
                text = "DONE"
                setTextColor(Color.WHITE)
                textSize = 11f
                typeface = ThemeManager.getTypeface(context, Typeface.BOLD)
                setPadding(dp(12), dp(6), dp(12), dp(6))
                background = GradientDrawable().apply {
                    setColor(accentColor)
                    cornerRadius = dp(8).toFloat()
                }
                setOnClickListener {
                    if (AppConfigStore.isHapticsEnabled(context)) {
                        HapticEngine.getInstance(context).click()
                    }
                    dialog.dismiss()
                }
            }
            headerRow.addView(btnDone)
            container.addView(headerRow)

            // Two-column landscape-safe body
            val columns = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(10), 0, 0)
            }

            // Left Column: Preview + Style Chips + Color Dots
            val leftCol = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
            }

            val previewBox = FrameLayout(context).apply {
                background = GradientDrawable().apply {
                    setColor(0xFF0A0D12.toInt())
                    cornerRadius = dp(12).toFloat()
                    setStroke(dp(1), borderColor)
                }
            }
            val previewView = CrosshairOverlayView(context).apply {
                applyConfig(current)
            }
            previewBox.addView(
                previewView,
                FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            )
            leftCol.addView(previewBox, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(104)))

            val styleChips = ArrayList<TextView>(4)
            val colorDots = ArrayList<View>(CrosshairPrefs.PRESET_COLORS.size)
            lateinit var offsetLabelTv: TextView

            fun dispatchUpdate(next: CrosshairConfig) {
                current = next.clamped()
                CrosshairPrefs.save(context, activePkg, current)
                previewView.applyConfig(current)
                offsetLabelTv.text = "Offset: X=${current.offsetX}px, Y=${current.offsetY}px"
                onChanged?.invoke(current)
            }

            fun refreshChipAndColorSelection() {
                styleChips.forEachIndexed { idx, chip ->
                    val selected = idx == current.style
                    chip.setTextColor(if (selected) Color.WHITE else textPrimary)
                    chip.background = GradientDrawable().apply {
                        setColor(if (selected) accentColor else cardColor)
                        cornerRadius = dp(8).toFloat()
                        setStroke(dp(1), if (selected) accentColor else borderColor)
                    }
                }
                colorDots.forEachIndexed { idx, dot ->
                    val col = CrosshairPrefs.PRESET_COLORS[idx]
                    val selected = col == current.colorInt
                    dot.background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(col)
                        setStroke(dp(if (selected) 3 else 1), if (selected) Color.WHITE else borderColor)
                    }
                }
            }

            val styleRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(8), 0, 0)
            }
            STYLE_LABELS.forEachIndexed { idx, label ->
                val chip = TextView(context).apply {
                    text = label
                    textSize = 10f
                    gravity = Gravity.CENTER
                    typeface = ThemeManager.getTypeface(context, Typeface.BOLD)
                    setPadding(dp(4), dp(7), dp(4), dp(7))
                    setOnClickListener {
                        if (AppConfigStore.isHapticsEnabled(context)) {
                            HapticEngine.getInstance(context).tick()
                        }
                        dispatchUpdate(current.copy(style = idx))
                        refreshChipAndColorSelection()
                    }
                }
                styleChips.add(chip)
                val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                if (idx < STYLE_LABELS.lastIndex) lp.rightMargin = dp(4)
                styleRow.addView(chip, lp)
            }
            leftCol.addView(styleRow)

            val colorRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(10), 0, 0)
            }
            val colorTitle = TextView(context).apply {
                text = "Color"
                setTextColor(textSecondary)
                textSize = 11f
                typeface = ThemeManager.getTypeface(context, Typeface.BOLD)
            }
            colorRow.addView(colorTitle, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

            CrosshairPrefs.PRESET_COLORS.forEachIndexed { idx, col ->
                val dot = View(context).apply {
                    setOnClickListener {
                        if (AppConfigStore.isHapticsEnabled(context)) {
                            HapticEngine.getInstance(context).tick()
                        }
                        dispatchUpdate(current.copy(colorInt = col))
                        refreshChipAndColorSelection()
                    }
                }
                colorDots.add(dot)
                val lp = LinearLayout.LayoutParams(dp(24), dp(24))
                if (idx < CrosshairPrefs.PRESET_COLORS.lastIndex) lp.rightMargin = dp(8)
                colorRow.addView(dot, lp)
            }
            leftCol.addView(colorRow)

            // Right Column: Size, Thickness, Opacity Sliders + X/Y Pixel Offset Calibrator
            val rightCol = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(14), 0, 0, 0)
            }

            fun addSliderRow(
                label: String,
                maxProgress: Int,
                initialProgress: Int,
                valueFormatter: (Int) -> String,
                onProgress: (Int) -> Unit
            ) {
                val rowHeader = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                }
                val lblTv = TextView(context).apply {
                    text = label
                    setTextColor(textSecondary)
                    textSize = 10.5f
                    typeface = ThemeManager.getTypeface(context, Typeface.BOLD)
                }
                val valTv = TextView(context).apply {
                    text = valueFormatter(initialProgress)
                    setTextColor(textPrimary)
                    textSize = 10.5f
                    typeface = ThemeManager.getTypeface(context, Typeface.BOLD)
                }
                rowHeader.addView(lblTv, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                rowHeader.addView(valTv)
                rightCol.addView(rowHeader)

                val seekBar = SeekBar(context).apply {
                    max = maxProgress
                    progress = initialProgress.coerceIn(0, maxProgress)
                    setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                        override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                            valTv.text = valueFormatter(p)
                            if (fromUser) onProgress(p)
                        }
                        override fun onStartTrackingTouch(sb: SeekBar?) {}
                        override fun onStopTrackingTouch(sb: SeekBar?) {}
                    })
                }
                val sbLp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                sbLp.bottomMargin = dp(4)
                rightCol.addView(seekBar, sbLp)
            }

            // Size: 8..44 dp
            addSliderRow(
                label = "Size",
                maxProgress = 36,
                initialProgress = (current.sizeDp - 8f).roundToInt(),
                valueFormatter = { "${8 + it} dp" },
                onProgress = { p -> dispatchUpdate(current.copy(sizeDp = (8 + p).toFloat())) }
            )

            // Thickness: 1.0..5.0 dp in 0.5 steps (0..8)
            addSliderRow(
                label = "Thickness",
                maxProgress = 8,
                initialProgress = ((current.thicknessDp - 1f) * 2f).roundToInt(),
                valueFormatter = { String.format(java.util.Locale.US, "%.1f dp", 1f + (it * 0.5f)) },
                onProgress = { p -> dispatchUpdate(current.copy(thicknessDp = 1f + (p * 0.5f))) }
            )

            // Opacity: 25..100% (0..75)
            addSliderRow(
                label = "Opacity",
                maxProgress = 75,
                initialProgress = ((current.alpha * 100f).roundToInt() - 25),
                valueFormatter = { "${25 + it}%" },
                onProgress = { p -> dispatchUpdate(current.copy(alpha = (25 + p) / 100f)) }
            )

            offsetLabelTv = TextView(context).apply {
                text = "Offset: X=${current.offsetX}px, Y=${current.offsetY}px"
                setTextColor(textSecondary)
                textSize = 10.5f
                typeface = ThemeManager.getTypeface(context, Typeface.BOLD)
                setPadding(0, dp(4), 0, dp(4))
            }
            rightCol.addView(offsetLabelTv)

            val nudgeRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            fun makeNudgeBtn(label: String, weight: Float, onTap: () -> Unit): TextView {
                return TextView(context).apply {
                    text = label
                    setTextColor(textPrimary)
                    textSize = 11f
                    gravity = Gravity.CENTER
                    typeface = ThemeManager.getTypeface(context, Typeface.BOLD)
                    setPadding(dp(4), dp(7), dp(4), dp(7))
                    background = GradientDrawable().apply {
                        setColor(cardColor)
                        cornerRadius = dp(8).toFloat()
                        setStroke(dp(1), borderColor)
                    }
                    setOnClickListener {
                        if (AppConfigStore.isHapticsEnabled(context)) {
                            HapticEngine.getInstance(context).tick()
                        }
                        onTap()
                    }
                    val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, weight)
                    lp.rightMargin = dp(4)
                    layoutParams = lp
                }
            }

            nudgeRow.addView(makeNudgeBtn("◀", 1f) { dispatchUpdate(current.copy(offsetX = current.offsetX - 1)) })
            nudgeRow.addView(makeNudgeBtn("▶", 1f) { dispatchUpdate(current.copy(offsetX = current.offsetX + 1)) })
            nudgeRow.addView(makeNudgeBtn("▲", 1f) { dispatchUpdate(current.copy(offsetY = current.offsetY - 1)) })
            nudgeRow.addView(makeNudgeBtn("▼", 1f) { dispatchUpdate(current.copy(offsetY = current.offsetY + 1)) })

            val resetBtn = TextView(context).apply {
                text = "Reset 0,0"
                setTextColor(accentColor)
                textSize = 10f
                gravity = Gravity.CENTER
                typeface = ThemeManager.getTypeface(context, Typeface.BOLD)
                setPadding(dp(8), dp(7), dp(8), dp(7))
                background = GradientDrawable().apply {
                    setColor(cardColor)
                    cornerRadius = dp(8).toFloat()
                    setStroke(dp(1), accentColor)
                }
                setOnClickListener {
                    if (AppConfigStore.isHapticsEnabled(context)) {
                        HapticEngine.getInstance(context).click()
                    }
                    val reset = CrosshairPrefs.resetOffset(context, activePkg)
                    current = reset
                    previewView.applyConfig(current)
                    offsetLabelTv.text = "Offset: X=0px, Y=0px"
                    onChanged?.invoke(current)
                }
            }
            nudgeRow.addView(resetBtn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.8f))
            rightCol.addView(nudgeRow)

            columns.addView(leftCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.45f))
            columns.addView(rightCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.55f))
            container.addView(columns)

            refreshChipAndColorSelection()

            rootScroll.addView(
                container,
                ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            )
            dialog.setContentView(rootScroll)

            dialog.window?.let { win ->
                win.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                if (context !is Activity) {
                    val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    } else {
                        @Suppress("DEPRECATION")
                        WindowManager.LayoutParams.TYPE_PHONE
                    }
                    win.setType(overlayType)
                }
                val screenW = context.resources.displayMetrics.widthPixels
                val dialogW = (screenW * 0.86f).roundToInt().coerceAtMost(dp(580))
                win.setLayout(dialogW, WindowManager.LayoutParams.WRAP_CONTENT)
            }

            dialog.show()
        }
    }
}
