package com.rk.lavadashboard.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

/**
 * Hardware-accelerated 3D Cybernetic Vector Icon View.
 * Renders professional 3D isometric bevels, metallic gradients, and 120Hz idle breathing/pulse glow.
 * Replaces all unprofessional emojis across the entire app.
 */
public class Cyber3DIconView extends View {

    public static final int TYPE_REACTOR_TURBO = 0;
    public static final int TYPE_AUDIO_FOOTSTEPS = 1;
    public static final int TYPE_GAMING_DPI = 2;
    public static final int TYPE_SHIELD_DND = 3;
    public static final int TYPE_MUTE_CALLS = 4;
    public static final int TYPE_COLOR_PALETTE = 5;
    public static final int TYPE_TOUCH_BOOST = 6;
    public static final int TYPE_FSR_DOWNSCALE = 7;
    public static final int TYPE_RAM_PURGE = 8;
    public static final int TYPE_BENCHMARK = 9;
    public static final int TYPE_NETWORK_PING = 10;
    public static final int TYPE_DISPLAY_REFRESH = 11;
    public static final int TYPE_THEME = 12;

    private int iconType = TYPE_REACTOR_TURBO;
    private int primaryColor = 0xFFFF3D00;
    private int secondaryColor = 0xFFFF6E40;

    private Paint paintFill;
    private Paint paintStroke;
    private Paint paintGlow;
    private Paint paintHighlight;

    private Path pathTemp;
    private RectF rectTemp;

    private float animPhase = 0f;
    private ValueAnimator pulseAnimator;

    public Cyber3DIconView(Context context) {
        super(context);
        init();
    }

    public Cyber3DIconView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public Cyber3DIconView(Context context, int iconType, int primaryColor, int secondaryColor) {
        super(context);
        this.iconType = iconType;
        this.primaryColor = primaryColor;
        this.secondaryColor = secondaryColor;
        init();
    }

    private void init() {
        paintFill = new Paint(Paint.ANTI_ALIAS_FLAG);
        paintFill.setStyle(Paint.Style.FILL);

        paintStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        paintStroke.setStyle(Paint.Style.STROKE);
        paintStroke.setStrokeCap(Paint.Cap.ROUND);
        paintStroke.setStrokeJoin(Paint.Join.ROUND);

        paintGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        paintGlow.setStyle(Paint.Style.STROKE);

        paintHighlight = new Paint(Paint.ANTI_ALIAS_FLAG);
        paintHighlight.setStyle(Paint.Style.FILL);

        pathTemp = new Path();
        rectTemp = new RectF();

        pulseAnimator = ValueAnimator.ofFloat(0f, 1f);
        pulseAnimator.setDuration(2400);
        pulseAnimator.setRepeatCount(ValueAnimator.INFINITE);
        pulseAnimator.setRepeatMode(ValueAnimator.REVERSE);
        pulseAnimator.setInterpolator(new LinearInterpolator());
        pulseAnimator.addUpdateListener(anim -> {
            animPhase = (float) anim.getAnimatedValue();
            invalidate();
        });
        pulseAnimator.start();
    }

    public void setIconType(int iconType) {
        this.iconType = iconType;
        invalidate();
    }

    public void setColors(int primary, int secondary) {
        this.primaryColor = primary;
        this.secondaryColor = secondary;
        invalidate();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (pulseAnimator != null) {
            pulseAnimator.cancel();
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (pulseAnimator != null && !pulseAnimator.isRunning()) {
            pulseAnimator.start();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float cx = w / 2f;
        float cy = h / 2f;
        float size = Math.min(w, h) * 0.85f;
        float r = size / 2f;

        // Subtle 3D scale pulse (0.97 to 1.03)
        float scale = 0.97f + (animPhase * 0.06f);
        canvas.save();
        canvas.scale(scale, scale, cx, cy);

        // 3D Isometric Card Plate / Hex Base
        draw3DBasePlate(canvas, cx, cy, r);

        // Specific 3D Vector Glyph
        switch (iconType) {
            case TYPE_REACTOR_TURBO:
                draw3DReactorTurbo(canvas, cx, cy, r);
                break;
            case TYPE_AUDIO_FOOTSTEPS:
                draw3DAudioFootsteps(canvas, cx, cy, r);
                break;
            case TYPE_GAMING_DPI:
                draw3DGamingDpi(canvas, cx, cy, r);
                break;
            case TYPE_SHIELD_DND:
                draw3DShieldDnd(canvas, cx, cy, r);
                break;
            case TYPE_MUTE_CALLS:
                draw3DMuteCalls(canvas, cx, cy, r);
                break;
            case TYPE_COLOR_PALETTE:
            case TYPE_THEME:
                draw3DColorPrism(canvas, cx, cy, r);
                break;
            case TYPE_TOUCH_BOOST:
                draw3DTouchBoost(canvas, cx, cy, r);
                break;
            case TYPE_FSR_DOWNSCALE:
                draw3DFsrDownscale(canvas, cx, cy, r);
                break;
            case TYPE_RAM_PURGE:
                draw3DRamPurge(canvas, cx, cy, r);
                break;
            case TYPE_BENCHMARK:
                draw3DBenchmarkGauge(canvas, cx, cy, r);
                break;
            case TYPE_NETWORK_PING:
                draw3DNetworkPing(canvas, cx, cy, r);
                break;
            case TYPE_DISPLAY_REFRESH:
            default:
                draw3DDisplayRefresh(canvas, cx, cy, r);
                break;
        }

        canvas.restore();
    }

    /**
     * Renders a 3D bevelled titanium/obsidian base hexagon with metallic edge highlight.
     */
    private void draw3DBasePlate(Canvas canvas, float cx, float cy, float r) {
        // Shadow plate
        paintFill.setShader(null);
        paintFill.setColor(0x88000000);
        canvas.drawCircle(cx, cy + r * 0.12f, r * 0.95f, paintFill);

        // Metallic gradient body
        LinearGradient baseGrad = new LinearGradient(
                cx - r, cy - r, cx + r, cy + r,
                new int[]{0xFF252D3D, 0xFF101622, 0xFF080C14},
                new float[]{0f, 0.5f, 1f},
                Shader.TileMode.CLAMP
        );
        paintFill.setShader(baseGrad);
        canvas.drawCircle(cx, cy, r * 0.92f, paintFill);

        // 3D Glowing rim
        int glowAlpha = (int) (120 + animPhase * 100);
        int rimGlowColor = (glowAlpha << 24) | (primaryColor & 0x00FFFFFF);
        paintStroke.setStrokeWidth(r * 0.08f);
        paintStroke.setColor(rimGlowColor);
        canvas.drawCircle(cx, cy, r * 0.92f, paintStroke);

        // Top specular highlight arc
        rectTemp.set(cx - r * 0.85f, cy - r * 0.85f, cx + r * 0.85f, cy + r * 0.85f);
        paintGlow.setStrokeWidth(r * 0.05f);
        paintGlow.setColor(0x88FFFFFF);
        canvas.drawArc(rectTemp, 210, 120, false, paintGlow);
    }

    // 1. 3D Reactor Turbine Core
    private void draw3DReactorTurbo(Canvas canvas, float cx, float cy, float r) {
        float innerR = r * 0.45f;
        // Radial glowing core
        RadialGradient coreGrad = new RadialGradient(
                cx, cy, innerR,
                new int[]{0xFFFFFFFF, primaryColor, 0x00000000},
                new float[]{0f, 0.45f, 1f},
                Shader.TileMode.CLAMP
        );
        paintFill.setShader(coreGrad);
        canvas.drawCircle(cx, cy, innerR, paintFill);

        // 3 Turbine blades
        float rot = animPhase * 180f;
        paintStroke.setStrokeWidth(r * 0.12f);
        paintStroke.setColor(secondaryColor);
        for (int i = 0; i < 3; i++) {
            double angle = Math.toRadians(rot + (i * 120));
            float bx = cx + (float) Math.cos(angle) * r * 0.65f;
            float by = cy + (float) Math.sin(angle) * r * 0.65f;
            canvas.drawLine(cx, cy, bx, by, paintStroke);
        }
    }

    // 2. 3D Tactical Footsteps Audio Waveform
    private void draw3DAudioFootsteps(Canvas canvas, float cx, float cy, float r) {
        paintStroke.setColor(primaryColor);
        paintStroke.setStrokeWidth(r * 0.09f);

        // Concentric acoustic pulse rings
        for (int i = 1; i <= 3; i++) {
            float pulseR = r * (0.28f * i);
            int alpha = (int) (220 - (i * 45) + (animPhase * 35));
            paintStroke.setColor((alpha << 24) | (secondaryColor & 0x00FFFFFF));
            rectTemp.set(cx - pulseR, cy - pulseR, cx + pulseR, cy + pulseR);
            canvas.drawArc(rectTemp, 140, 80, false, paintStroke);
            canvas.drawArc(rectTemp, 320, 80, false, paintStroke);
        }

        // Center Tactical Audio Core
        paintFill.setShader(null);
        paintFill.setColor(primaryColor);
        canvas.drawCircle(cx, cy, r * 0.22f, paintFill);
        paintFill.setColor(Color.WHITE);
        canvas.drawCircle(cx, cy, r * 0.10f, paintFill);
    }

    // 3. 3D Holographic Gaming DPI Reticle
    private void draw3DGamingDpi(Canvas canvas, float cx, float cy, float r) {
        paintStroke.setColor(0xFF00E5FF);
        paintStroke.setStrokeWidth(r * 0.08f);

        // Targeting ring
        canvas.drawCircle(cx, cy, r * 0.55f, paintStroke);

        // Crosshairs with gaps
        float len = r * 0.68f;
        float gap = r * 0.22f;
        canvas.drawLine(cx - len, cy, cx - gap, cy, paintStroke);
        canvas.drawLine(cx + gap, cy, cx + len, cy, paintStroke);
        canvas.drawLine(cx, cy - len, cx, cy - gap, paintStroke);
        canvas.drawLine(cx, cy + gap, cx, cy + len, paintStroke);

        // Center red/cyan laser pip
        paintFill.setShader(null);
        paintFill.setColor(primaryColor);
        canvas.drawCircle(cx, cy, r * 0.12f, paintFill);
    }

    // 4. 3D Titanium Cyber Shield
    private void draw3DShieldDnd(Canvas canvas, float cx, float cy, float r) {
        pathTemp.reset();
        float top = cy - r * 0.55f;
        float bot = cy + r * 0.58f;
        float left = cx - r * 0.48f;
        float right = cx + r * 0.48f;

        pathTemp.moveTo(cx, top);
        pathTemp.lineTo(right, top + r * 0.15f);
        pathTemp.lineTo(right, cy + r * 0.10f);
        pathTemp.cubicTo(right, cy + r * 0.45f, cx, bot, cx, bot);
        pathTemp.cubicTo(cx, bot, left, cy + r * 0.45f, left, cy + r * 0.10f);
        pathTemp.lineTo(left, top + r * 0.15f);
        pathTemp.close();

        LinearGradient sGrad = new LinearGradient(
                left, top, right, bot,
                new int[]{0xFF00E676, 0xFF00B0FF},
                new float[]{0f, 1f},
                Shader.TileMode.CLAMP
        );
        paintFill.setShader(sGrad);
        canvas.drawPath(pathTemp, paintFill);

        paintStroke.setColor(Color.WHITE);
        paintStroke.setStrokeWidth(r * 0.07f);
        canvas.drawPath(pathTemp, paintStroke);
    }

    // 5. 3D Mute Calls / Frequency Barrier
    private void draw3DMuteCalls(Canvas canvas, float cx, float cy, float r) {
        paintStroke.setColor(0xFFFFB800);
        paintStroke.setStrokeWidth(r * 0.08f);

        // Receiver curve
        rectTemp.set(cx - r * 0.35f, cy - r * 0.42f, cx + r * 0.35f, cy + r * 0.42f);
        canvas.drawArc(rectTemp, 110, 140, false, paintStroke);

        // Red 3D Barrier Slash
        paintStroke.setColor(0xFFFF1744);
        paintStroke.setStrokeWidth(r * 0.10f);
        canvas.drawLine(cx - r * 0.48f, cy - r * 0.48f, cx + r * 0.48f, cy + r * 0.48f, paintStroke);
    }

    // 6. 3D Chromatic Prism / Color Palette
    private void draw3DColorPrism(Canvas canvas, float cx, float cy, float r) {
        // Isometric 3-facet cube
        float h = r * 0.52f;
        float w = r * 0.46f;

        // Top facet (Cyan)
        pathTemp.reset();
        pathTemp.moveTo(cx, cy - h);
        pathTemp.lineTo(cx + w, cy - h * 0.45f);
        pathTemp.lineTo(cx, cy + h * 0.1f);
        pathTemp.lineTo(cx - w, cy - h * 0.45f);
        pathTemp.close();
        paintFill.setShader(null);
        paintFill.setColor(0xFF00E5FF);
        canvas.drawPath(pathTemp, paintFill);

        // Left facet (Orange/Red)
        pathTemp.reset();
        pathTemp.moveTo(cx - w, cy - h * 0.45f);
        pathTemp.lineTo(cx, cy + h * 0.1f);
        pathTemp.lineTo(cx, cy + h);
        pathTemp.lineTo(cx - w, cy + h * 0.45f);
        pathTemp.close();
        paintFill.setColor(primaryColor);
        canvas.drawPath(pathTemp, paintFill);

        // Right facet (Purple/Accent)
        pathTemp.reset();
        pathTemp.moveTo(cx + w, cy - h * 0.45f);
        pathTemp.lineTo(cx, cy + h * 0.1f);
        pathTemp.lineTo(cx, cy + h);
        pathTemp.lineTo(cx + w, cy + h * 0.45f);
        pathTemp.close();
        paintFill.setColor(secondaryColor);
        canvas.drawPath(pathTemp, paintFill);
    }

    // 7. 3D Touch Latency Booster
    private void draw3DTouchBoost(Canvas canvas, float cx, float cy, float r) {
        paintStroke.setColor(0xFFFF8A80);
        paintStroke.setStrokeWidth(r * 0.08f);

        // Concentric touch ripple waves
        float wave1 = r * (0.35f + animPhase * 0.25f);
        paintStroke.setAlpha((int) (255 * (1f - animPhase)));
        canvas.drawCircle(cx, cy, wave1, paintStroke);

        paintStroke.setAlpha(220);
        canvas.drawCircle(cx, cy, r * 0.28f, paintStroke);

        // Center golden tap point
        paintFill.setShader(null);
        paintFill.setColor(0xFFFFD54F);
        canvas.drawCircle(cx, cy, r * 0.14f, paintFill);
    }

    // 8. 3D FSR Neural Resolution Downscale
    private void draw3DFsrDownscale(Canvas canvas, float cx, float cy, float r) {
        paintStroke.setColor(0xFF80D8FF);
        paintStroke.setStrokeWidth(r * 0.08f);

        // Outer resolution boundary
        rectTemp.set(cx - r * 0.50f, cy - r * 0.38f, cx + r * 0.50f, cy + r * 0.38f);
        canvas.drawRect(rectTemp, paintStroke);

        // Inner optimized upscaled frame
        paintStroke.setColor(0xFF00E5FF);
        rectTemp.set(cx - r * 0.30f, cy - r * 0.22f, cx + r * 0.30f, cy + r * 0.22f);
        canvas.drawRect(rectTemp, paintStroke);

        // Corner optical points
        paintFill.setShader(null);
        paintFill.setColor(Color.WHITE);
        canvas.drawCircle(cx - r * 0.50f, cy - r * 0.38f, r * 0.06f, paintFill);
        canvas.drawCircle(cx + r * 0.50f, cy + r * 0.38f, r * 0.06f, paintFill);
    }

    // 9. 3D Memory Module RAM Purge
    private void draw3DRamPurge(Canvas canvas, float cx, float cy, float r) {
        paintFill.setShader(null);
        paintFill.setColor(0xFF37474F);
        rectTemp.set(cx - r * 0.48f, cy - r * 0.28f, cx + r * 0.48f, cy + r * 0.28f);
        canvas.drawRoundRect(rectTemp, r * 0.06f, r * 0.06f, paintFill);

        // Memory pin tracks
        paintStroke.setColor(0xFFFFD54F);
        paintStroke.setStrokeWidth(r * 0.06f);
        for (int i = -3; i <= 3; i++) {
            float px = cx + (i * r * 0.12f);
            canvas.drawLine(px, cy + r * 0.18f, px, cy + r * 0.28f, paintStroke);
        }

        // Green memory chips
        paintFill.setColor(0xFF00E676);
        for (int i = -2; i <= 2; i += 2) {
            float mx = cx + (i * r * 0.16f);
            rectTemp.set(mx - r * 0.10f, cy - r * 0.18f, mx + r * 0.10f, cy + r * 0.05f);
            canvas.drawRect(rectTemp, paintFill);
        }
    }

    // 10. 3D Tachometer / Benchmark Gauge
    private void draw3DBenchmarkGauge(Canvas canvas, float cx, float cy, float r) {
        paintStroke.setColor(0xFF546E7A);
        paintStroke.setStrokeWidth(r * 0.10f);

        rectTemp.set(cx - r * 0.50f, cy - r * 0.50f, cx + r * 0.50f, cy + r * 0.50f);
        canvas.drawArc(rectTemp, 140, 260, false, paintStroke);

        // Active speed needle
        paintStroke.setColor(0xFFFF1744);
        paintStroke.setStrokeWidth(r * 0.08f);
        double needleAngle = Math.toRadians(140 + (animPhase * 240));
        float nx = cx + (float) Math.cos(needleAngle) * r * 0.42f;
        float ny = cy + (float) Math.sin(needleAngle) * r * 0.42f;
        canvas.drawLine(cx, cy, nx, ny, paintStroke);

        paintFill.setShader(null);
        paintFill.setColor(Color.WHITE);
        canvas.drawCircle(cx, cy, r * 0.12f, paintFill);
    }

    // 11. 3D Satellite / Low-Latency Network Ping
    private void draw3DNetworkPing(Canvas canvas, float cx, float cy, float r) {
        paintStroke.setColor(0xFF00E5FF);
        paintStroke.setStrokeWidth(r * 0.07f);

        // Concentric transmission ripples
        for (int i = 1; i <= 3; i++) {
            rectTemp.set(cx - r * (0.20f * i), cy - r * (0.20f * i), cx + r * (0.20f * i), cy + r * (0.20f * i));
            canvas.drawArc(rectTemp, 225, 90, false, paintStroke);
        }

        // Antenna node
        paintFill.setShader(null);
        paintFill.setColor(primaryColor);
        canvas.drawCircle(cx, cy + r * 0.20f, r * 0.14f, paintFill);
        paintStroke.setColor(Color.WHITE);
        paintStroke.setStrokeWidth(r * 0.08f);
        canvas.drawLine(cx, cy + r * 0.20f, cx, cy + r * 0.50f, paintStroke);
    }

    // 12. 3D 120Hz Display Screen
    private void draw3DDisplayRefresh(Canvas canvas, float cx, float cy, float r) {
        paintStroke.setColor(0xFF80CBC4);
        paintStroke.setStrokeWidth(r * 0.08f);

        // Bevelled screen
        rectTemp.set(cx - r * 0.48f, cy - r * 0.35f, cx + r * 0.48f, cy + r * 0.35f);
        canvas.drawRoundRect(rectTemp, r * 0.08f, r * 0.08f, paintStroke);

        // 120Hz dynamic refresh wave
        paintStroke.setColor(0xFF00E676);
        paintStroke.setStrokeWidth(r * 0.06f);
        pathTemp.reset();
        pathTemp.moveTo(cx - r * 0.36f, cy);
        pathTemp.lineTo(cx - r * 0.12f, cy - r * 0.18f);
        pathTemp.lineTo(cx + r * 0.12f, cy + r * 0.18f);
        pathTemp.lineTo(cx + r * 0.36f, cy);
        canvas.drawPath(pathTemp, paintStroke);
    }
}
