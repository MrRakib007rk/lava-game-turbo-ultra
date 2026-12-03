package com.rk.lavadashboard.telemetry.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Custom hardware-accelerated 2D canvas chart with smooth line plotting,
 * gradient fill, average reference line, and interactive touch scrubbing.
 */
public class TelemetryLineChartView extends View {
    public static class ChartSeries {
        public String title;
        public int color;
        public List<Float> values = new ArrayList<>();

        public ChartSeries(String title, int color, List<Float> values) {
            this.title = title;
            this.color = color;
            if (values != null) this.values = values;
        }
    }

    private final List<ChartSeries> seriesList = new ArrayList<>();
    private float forcedMinY = Float.NaN;
    private float forcedMaxY = Float.NaN;
    private String unitLabel = "";
    private float targetAvgLine = Float.NaN;

    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint scrubPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private float scrubX = -1f;
    private boolean isScrubbing = false;

    public interface OnScrubListener {
        void onScrub(int index, String details);
    }
    private OnScrubListener scrubListener;

    public TelemetryLineChartView(Context context) {
        super(context);
        init();
    }

    private void init() {
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(dp(2.2f));
        linePaint.setStrokeCap(Paint.Cap.ROUND);
        linePaint.setStrokeJoin(Paint.Join.ROUND);

        fillPaint.setStyle(Paint.Style.FILL);

        gridPaint.setStyle(Paint.Style.STROKE);
        gridPaint.setColor(0x2200E5FF);
        gridPaint.setStrokeWidth(dp(1f));
        gridPaint.setPathEffect(new DashPathEffect(new float[]{dp(4), dp(4)}, 0));

        textPaint.setColor(0xFF78909C);
        textPaint.setTextSize(dp(10f));
        textPaint.setTypeface(Typeface.MONOSPACE);

        scrubPaint.setStyle(Paint.Style.STROKE);
        scrubPaint.setColor(0xCCFFFFFF);
        scrubPaint.setStrokeWidth(dp(1.2f));
        scrubPaint.setPathEffect(new DashPathEffect(new float[]{dp(3), dp(3)}, 0));
    }

    public void setSeries(List<ChartSeries> series, String unit) {
        seriesList.clear();
        if (series != null) seriesList.addAll(series);
        this.unitLabel = unit != null ? unit : "";
        invalidate();
    }

    public void setForcedRange(float min, float max) {
        this.forcedMinY = min;
        this.forcedMaxY = max;
        invalidate();
    }

    public void setTargetAvgLine(float avg) {
        this.targetAvgLine = avg;
        invalidate();
    }

    public void setOnScrubListener(OnScrubListener listener) {
        this.scrubListener = listener;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_MOVE:
                isScrubbing = true;
                scrubX = Math.max(getPaddingLeft(), Math.min(event.getX(), getWidth() - getPaddingRight()));
                invalidate();
                triggerScrubCallback();
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                isScrubbing = false;
                scrubX = -1f;
                invalidate();
                if (scrubListener != null) scrubListener.onScrub(-1, "");
                return true;
        }
        return super.onTouchEvent(event);
    }

    public static boolean hasDisplayableData(ChartSeries s) {
        if (s == null || s.values == null || s.values.isEmpty()) return false;
        for (Float val : s.values) {
            if (val != null && Float.isFinite(val) && val > 0f) {
                return true;
            }
        }
        return false;
    }

    public List<ChartSeries> getDisplayableSeries() {
        List<ChartSeries> list = new ArrayList<>();
        for (ChartSeries s : seriesList) {
            if (hasDisplayableData(s)) {
                list.add(s);
            }
        }
        return list;
    }

    private void triggerScrubCallback() {
        if (scrubListener == null || seriesList.isEmpty()) return;
        List<ChartSeries> active = getDisplayableSeries();
        if (active.isEmpty()) return;

        int maxPoints = 0;
        for (ChartSeries s : active) {
            if (s.values.size() > maxPoints) maxPoints = s.values.size();
        }
        if (maxPoints < 2) return;

        float padLeft = getPaddingLeft() + dp(28);
        float padRight = getWidth() - getPaddingRight() - dp(8);
        float usableWidth = padRight - padLeft;
        if (usableWidth <= 0) return;

        float relativeX = Math.max(0, Math.min(usableWidth, scrubX - padLeft));
        int index = Math.round((relativeX / usableWidth) * (maxPoints - 1));
        index = Math.max(0, Math.min(maxPoints - 1, index));

        StringBuilder sb = new StringBuilder("T: ").append(index).append("s");
        for (ChartSeries s : active) {
            if (index < s.values.size()) {
                Float val = s.values.get(index);
                if (val != null && val > 0f) {
                    sb.append(" • ").append(s.title).append(": ")
                      .append(String.format(Locale.US, "%.1f", val))
                      .append(unitLabel);
                }
            }
        }
        scrubListener.onScrub(index, sb.toString());
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float padL = getPaddingLeft() + dp(28);
        float padR = w - getPaddingRight() - dp(8);
        float padT = getPaddingTop() + dp(14);
        float padB = h - getPaddingBottom() - dp(22);
        float chartW = padR - padL;
        float chartH = padB - padT;

        if (chartW <= 0 || chartH <= 0) return;

        List<ChartSeries> activeSeries = getDisplayableSeries();

        int maxPoints = 0;
        for (ChartSeries s : activeSeries) {
            if (s.values.size() > maxPoints) maxPoints = s.values.size();
        }

        // Guard ultra-short sessions or empty data
        if (maxPoints < 2) {
            float textW = textPaint.measureText("Not enough samples to plot");
            canvas.drawText("Not enough samples to plot", Math.max(padL, padL + (chartW - textW) / 2f), padT + chartH / 2f, textPaint);
            return;
        }

        // Determine range
        float minY = Float.isFinite(forcedMinY) ? forcedMinY : Float.MAX_VALUE;
        float maxY = Float.isFinite(forcedMaxY) ? forcedMaxY : Float.MIN_VALUE;

        for (ChartSeries s : activeSeries) {
            for (Float val : s.values) {
                if (val != null && Float.isFinite(val) && val > 0f) {
                    if (!Float.isFinite(forcedMinY) && val < minY) minY = val;
                    if (!Float.isFinite(forcedMaxY) && val > maxY) maxY = val;
                }
            }
        }

        if (minY >= maxY) {
            minY = 0f;
            maxY = 60f;
        }

        // Draw horizontal grid lines & Y labels (4 divisions)
        for (int i = 0; i <= 4; i++) {
            float ratio = i / 4f;
            float y = padB - (ratio * chartH);
            float labelVal = minY + (ratio * (maxY - minY));

            canvas.drawLine(padL, y, padR, y, gridPaint);
            String yText = String.format(Locale.US, "%.0f%s", labelVal, unitLabel);
            canvas.drawText(yText, getPaddingLeft(), y + dp(3.5f), textPaint);
        }

        // Draw target average dashed line if requested
        if (Float.isFinite(targetAvgLine) && targetAvgLine >= minY && targetAvgLine <= maxY) {
            float avgY = padB - (((targetAvgLine - minY) / (maxY - minY)) * chartH);
            Paint avgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            avgPaint.setStyle(Paint.Style.STROKE);
            avgPaint.setColor(0x88FFD54F);
            avgPaint.setStrokeWidth(dp(1.2f));
            avgPaint.setPathEffect(new DashPathEffect(new float[]{dp(6), dp(4)}, 0));
            canvas.drawLine(padL, avgY, padR, avgY, avgPaint);
        }

        // Draw Series Paths
        for (ChartSeries series : activeSeries) {
            if (series.values.size() < 2) continue;

            Path path = new Path();
            Path fillPath = new Path();
            float dx = chartW / (series.values.size() - 1);

            boolean first = true;
            float lastX = padL;
            for (int i = 0; i < series.values.size(); i++) {
                Float val = series.values.get(i);
                if (val == null || !Float.isFinite(val)) {
                    if (!first) {
                        fillPath.lineTo(lastX, padB);
                        fillPath.close();
                    }
                    first = true;
                    continue;
                }
                float safeVal = val;
                float clamped = Math.max(minY, Math.min(maxY, safeVal));
                float py = padB - (((clamped - minY) / (maxY - minY)) * chartH);
                float px = padL + (i * dx);
                lastX = px;

                if (first) {
                    path.moveTo(px, py);
                    fillPath.moveTo(px, padB);
                    fillPath.lineTo(px, py);
                    first = false;
                } else {
                    path.lineTo(px, py);
                    fillPath.lineTo(px, py);
                }
            }

            if (!first) {
                fillPath.lineTo(lastX, padB);
                fillPath.close();
            }

            // Gradient fill under the primary line (only if single series)
            if (activeSeries.size() == 1) {
                fillPaint.setShader(new LinearGradient(
                        0, padT, 0, padB,
                        (series.color & 0x00FFFFFF) | 0x44000000,
                        (series.color & 0x00FFFFFF) | 0x04000000,
                        Shader.TileMode.CLAMP
                ));
                canvas.drawPath(fillPath, fillPaint);
            }

            linePaint.setColor(series.color);
            canvas.drawPath(path, linePaint);
        }

        // Draw Scrub Cursor Line if dragging
        if (isScrubbing && scrubX >= padL && scrubX <= padR) {
            canvas.drawLine(scrubX, padT, scrubX, padB, scrubPaint);
        }
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }
}
