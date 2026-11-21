package com.rk.lavadashboard;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;

public class CrosshairView extends View {
    public static final int STYLE_DOT = 0;
    public static final int STYLE_CROSS = 1;
    public static final int STYLE_CIRCLE_DOT = 2;
    public static final int STYLE_TACTICAL_T = 3;

    private int style = STYLE_CROSS;
    private int color = 0xFF00E676; // Cyber Green default
    private float sizeDp = 22f;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint outlinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public CrosshairView(Context context) {
        super(context);
        init();
    }

    private void init() {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);

        outlinePaint.setStyle(Paint.Style.STROKE);
        outlinePaint.setColor(0xCC000000); // 80% Black outline for visibility against any background
        outlinePaint.setStrokeCap(Paint.Cap.ROUND);
    }

    public void setStyle(int style) {
        this.style = style;
        invalidate();
    }

    public void setColor(int color) {
        this.color = color;
        invalidate();
    }

    public void setSizeDp(float sizeDp) {
        this.sizeDp = sizeDp;
        invalidate();
    }

    public int getStyle() {
        return style;
    }

    public int getColor() {
        return color;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float density = getResources().getDisplayMetrics().density;
        float radius = (sizeDp * density) / 2f;
        float strokeWidth = 2.2f * density;

        paint.setColor(color);
        paint.setStrokeWidth(strokeWidth);
        outlinePaint.setStrokeWidth(strokeWidth + 2.0f * density);

        switch (style) {
            case STYLE_DOT:
                // Precision Dot
                float dotRadius = 3.5f * density;
                outlinePaint.setStyle(Paint.Style.FILL);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(cx, cy, dotRadius + 1.2f * density, outlinePaint);
                canvas.drawCircle(cx, cy, dotRadius, paint);
                break;

            case STYLE_CROSS:
                // Classic Cross with small center gap
                float gap = 3.5f * density;
                // Top
                canvas.drawLine(cx, cy - gap, cx, cy - radius, outlinePaint);
                canvas.drawLine(cx, cy - gap, cx, cy - radius, paint);
                // Bottom
                canvas.drawLine(cx, cy + gap, cx, cy + radius, outlinePaint);
                canvas.drawLine(cx, cy + gap, cx, cy + radius, paint);
                // Left
                canvas.drawLine(cx - gap, cy, cx - radius, cy, outlinePaint);
                canvas.drawLine(cx - gap, cy, cx - radius, cy, paint);
                // Right
                canvas.drawLine(cx + gap, cy, cx + radius, cy, outlinePaint);
                canvas.drawLine(cx + gap, cy, cx + radius, cy, paint);
                break;

            case STYLE_CIRCLE_DOT:
                // Circle with Center Dot
                outlinePaint.setStyle(Paint.Style.STROKE);
                paint.setStyle(Paint.Style.STROKE);
                canvas.drawCircle(cx, cy, radius * 0.85f, outlinePaint);
                canvas.drawCircle(cx, cy, radius * 0.85f, paint);

                outlinePaint.setStyle(Paint.Style.FILL);
                paint.setStyle(Paint.Style.FILL);
                float cDot = 2.5f * density;
                canvas.drawCircle(cx, cy, cDot + 1f * density, outlinePaint);
                canvas.drawCircle(cx, cy, cDot, paint);
                break;

            case STYLE_TACTICAL_T:
                // Tactical T-bar
                float tGap = 3f * density;
                // Left
                canvas.drawLine(cx - tGap, cy, cx - radius, cy, outlinePaint);
                canvas.drawLine(cx - tGap, cy, cx - radius, cy, paint);
                // Right
                canvas.drawLine(cx + tGap, cy, cx + radius, cy, outlinePaint);
                canvas.drawLine(cx + tGap, cy, cx + radius, cy, paint);
                // Bottom
                canvas.drawLine(cx, cy + tGap, cx, cy + radius, outlinePaint);
                canvas.drawLine(cx, cy + tGap, cx, cy + radius, paint);
                // Center Dot
                outlinePaint.setStyle(Paint.Style.FILL);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(cx, cy, 2.2f * density, outlinePaint);
                canvas.drawCircle(cx, cy, 1.8f * density, paint);
                break;
        }
    }
}
