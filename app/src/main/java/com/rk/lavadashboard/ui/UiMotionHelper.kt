package com.rk.lavadashboard.ui

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import androidx.dynamicanimation.animation.DynamicAnimation
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce

object UiMotionHelper {

    @JvmStatic
    fun applyTabularNumbers(vararg views: TextView?) {
        for (v in views) {
            if (v != null) {
                v.fontFeatureSettings = "tnum"
            }
        }
    }

    @JvmStatic
    fun hapticTick(view: View?) {
        view?.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    @JvmStatic
    fun hapticToggle(view: View?) {
        view?.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
    }

    @JvmStatic
    fun hapticConfirm(view: View?) {
        if (view == null) return
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        view.performHapticFeedback(code)
    }

    @JvmStatic
    fun attachPressSpring(view: View?) {
        if (view == null) return
        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(75L).start()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate().cancel()
                    SpringAnimation(v, DynamicAnimation.SCALE_X, 1.0f).apply {
                        spring.stiffness = SpringForce.STIFFNESS_MEDIUM
                        spring.dampingRatio = SpringForce.DAMPING_RATIO_LOW_BOUNCY
                        start()
                    }
                    SpringAnimation(v, DynamicAnimation.SCALE_Y, 1.0f).apply {
                        spring.stiffness = SpringForce.STIFFNESS_MEDIUM
                        spring.dampingRatio = SpringForce.DAMPING_RATIO_LOW_BOUNCY
                        start()
                    }
                }
            }
            false // never consume click events
        }
    }

    @JvmStatic
    fun animateSlideInFromRight(view: View?, distanceDp: Float) {
        if (view == null) return
        val d = view.resources.displayMetrics.density
        view.translationX = distanceDp * d
        view.alpha = 0f
        view.animate().alpha(1f).setDuration(140L).start()
        SpringAnimation(view, DynamicAnimation.TRANSLATION_X, 0f).apply {
            spring.stiffness = SpringForce.STIFFNESS_MEDIUM
            spring.dampingRatio = SpringForce.DAMPING_RATIO_NO_BOUNCY
            start()
        }
    }

    @JvmStatic
    fun startBreathingPulse(view: View?): ObjectAnimator? {
        if (view == null) return null
        return ObjectAnimator.ofFloat(view, View.ALPHA, 1.0f, 0.38f).apply {
            duration = 1100L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = AccelerateDecelerateInterpolator()
            start()
        }
    }

    @JvmStatic
    fun buildGlassCardDrawable(
        context: Context,
        cornerRadiusDp: Float,
        strokeWidthDp: Float
    ): Drawable {
        val d = context.resources.displayMetrics.density
        val radiusPx = cornerRadiusDp * d
        val strokePx = Math.max(1, Math.round(strokeWidthDp * d))

        val base = GradientDrawable().apply {
            setColor(ThemeManager.getCardBackgroundColor(context))
            cornerRadius = radiusPx
            setStroke(strokePx, ThemeManager.getCardBorderColor(context))
        }

        val isLight = ColorUtils.calculateLuminance(ThemeManager.getBackgroundColor(context)) > 0.5
        if (isLight) {
            return base
        }

        val highlightTop = ColorUtils.setAlphaComponent(ThemeManager.getTextPrimary(context), 26)
        val sheen = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(highlightTop, Color.TRANSPARENT)
        ).apply {
            cornerRadius = radiusPx
        }
        return LayerDrawable(arrayOf(base, sheen))
    }
}
