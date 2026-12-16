/**
 * PixelBoard - Gboard Enhancement Mod
 *
 * Maintained and customized by Akshay Kadam (@Akshayykadam)
 * Repository: https://github.com/Akshayykadam/PixelBoard
 * Licensed under the GNU General Public License v3.0 (GPLv3)
 */
package com.akshaykadam.pixelboard.extension.keyboard;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.os.Build;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.Choreographer;
import android.view.MotionEvent;
import android.view.View;

import com.akshaykadam.pixelboard.extension.settings.GboardExpressiveLookSettings;

/**
 * Touch-transparent, zero-allocation 60 FPS overlay rendering PixelBoard's
 * Neo RGB LED ambient waves, rounded top edge contour glow, and reactive
 * key tap animations directly over a keyboard root or settings preview card.
 */
public final class NeoRgbOverlayView extends View implements Choreographer.FrameCallback {
    private static final float MAX_FRAME_DT_SECONDS = 0.050f;
    private static final float BASE_PHASE_SPEED = 0.34f;
    private static final float OLED_BACKING_BASE_ALPHA = 0.24f;

    private final Paint oledPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ambientPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edgeGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint topContourPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tapFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tapRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint crossBeamPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final RectF boundsRect = new RectF();
    private final RectF keyGlowRect = new RectF();
    private final RectF crossBeamRect = new RectF();
    private final Path clipPath = new Path();
    private final Path topContourPath = new Path();
    private final Matrix shaderMatrix = new Matrix();

    private final GboardNeoRgbRuntime.TapEventRingBuffer tapBuffer =
            new GboardNeoRgbRuntime.TapEventRingBuffer();

    private LinearGradient horizontalShader;
    private LinearGradient diagonalShader;
    private SweepGradient edgeSweepShader;
    private LinearGradient topContourShader;
    private int[] activePaletteColors = new int[5];
    private String builtPaletteKey = "";
    private String builtSingleColorKey = "";
    private int builtWidth;
    private int builtHeight;

    private boolean enabled;
    private String mode = GboardNeoRgbSettings.DEFAULT_MODE;
    private String tapEffect = GboardNeoRgbSettings.DEFAULT_TAP_EFFECT;
    private String paletteId = GboardNeoRgbSettings.DEFAULT_PALETTE;
    private String singleColorHex = GboardNeoRgbSettings.DEFAULT_SINGLE_COLOR;
    private int speedPercent = GboardNeoRgbSettings.DEFAULT_SPEED_PERCENT;
    private int brightnessPercent = GboardNeoRgbSettings.DEFAULT_BRIGHTNESS_PERCENT;
    private int waveRadiusPercent = GboardNeoRgbSettings.DEFAULT_WAVE_RADIUS_PERCENT;
    private boolean oledBacking = GboardNeoRgbSettings.DEFAULT_OLED_BACKING;
    private boolean batterySaverPause = GboardNeoRgbSettings.DEFAULT_BATTERY_SAVER_PAUSE;
    private boolean forcePreviewActive;

    private float topCornerRadiusDp = 28f;
    private float density = 1f;
    private float phase;
    private long lastFrameNanos;
    private boolean frameCallbackScheduled;

    public NeoRgbOverlayView(Context context) {
        super(context);
        setClickable(false);
        setFocusable(false);
        setEnabled(false);
        setWillNotDraw(false);
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);

        density = Math.max(1f, context.getResources().getDisplayMetrics().density);

        oledPaint.setStyle(Paint.Style.FILL);
        oledPaint.setColor(0xFF05070B);

        ambientPaint.setStyle(Paint.Style.FILL);

        edgeGlowPaint.setStyle(Paint.Style.STROKE);
        edgeGlowPaint.setStrokeWidth(3.5f * density);

        topContourPaint.setStyle(Paint.Style.STROKE);
        topContourPaint.setStrokeCap(Paint.Cap.ROUND);
        topContourPaint.setStrokeWidth(2.5f * density);

        tapFillPaint.setStyle(Paint.Style.FILL);

        tapRingPaint.setStyle(Paint.Style.STROKE);

        crossBeamPaint.setStyle(Paint.Style.FILL);

        reloadConfigurationFromPreferences();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        // Strictly touch-transparent so typing, glide, and cursor gestures pass straight through.
        return false;
    }

    public void setForcePreviewActive(boolean forcePreviewActive) {
        this.forcePreviewActive = forcePreviewActive;
        reloadConfigurationFromPreferences();
    }

    public void reloadConfigurationFromPreferences() {
        try {
            Context ctx = getContext();
            this.enabled = forcePreviewActive || GboardNeoRgbSettings.isEnabled(ctx);
            this.mode = GboardNeoRgbSettings.getMode(ctx);
            this.tapEffect = GboardNeoRgbSettings.getTapEffect(ctx);
            this.paletteId = GboardNeoRgbSettings.getPalette(ctx);
            this.singleColorHex = GboardNeoRgbSettings.getSingleColor(ctx);
            this.speedPercent = GboardNeoRgbSettings.getSpeedPercent(ctx);
            this.brightnessPercent = GboardNeoRgbSettings.getBrightnessPercent(ctx);
            this.waveRadiusPercent = GboardNeoRgbSettings.getWaveRadiusPercent(ctx);
            this.oledBacking = GboardNeoRgbSettings.isOledBackingEnabled(ctx);
            this.batterySaverPause = GboardNeoRgbSettings.isBatterySaverPauseEnabled(ctx);

            boolean expressive = GboardExpressiveLookSettings.isEnabled(ctx);
            this.topCornerRadiusDp = expressive
                    ? (float) GboardExpressiveLookSettings.TOP_CORNER_RADIUS_DP
                    : 8f;

            ensureShadersUpToDate(getWidth(), getHeight());
            updateContourPaths(getWidth(), getHeight());
            syncVisibilityAndLoop();
            invalidate();
        } catch (Throwable ignored) {
        }
    }

    public void triggerTap(float centerX, float centerY, float keyWidth, float keyHeight) {
        try {
            if (!enabled) {
                return;
            }
            if (GboardNeoRgbSettings.TAP_OFF.equals(tapEffect)) {
                return;
            }
            long nowMs = SystemClock.uptimeMillis();
            tapBuffer.pushTap(centerX, centerY, keyWidth, keyHeight, nowMs);
            ensureFrameLoopIfNeeded();
            invalidate();
        } catch (Throwable ignored) {
        }
    }

    public void clearTaps() {
        tapBuffer.clear();
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        reloadConfigurationFromPreferences();
    }

    @Override
    protected void onDetachedFromWindow() {
        stopFrameLoop();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (visibility != View.VISIBLE) {
            stopFrameLoop();
        } else {
            syncVisibilityAndLoop();
        }
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility != View.VISIBLE) {
            stopFrameLoop();
        } else {
            syncVisibilityAndLoop();
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w <= 0 || h <= 0) {
            return;
        }
        boundsRect.set(0f, 0f, w, h);
        updateContourPaths(w, h);
        ensureShadersUpToDate(w, h);
    }

    private void updateContourPaths(int w, int h) {
        if (w <= 0 || h <= 0) {
            return;
        }
        float topR = Math.min(topCornerRadiusDp * density, Math.min(w * 0.45f, h * 0.45f));
        float bottomR = 12f * density;
        clipPath.reset();
        clipPath.moveTo(0f, topR);
        clipPath.quadTo(0f, 0f, topR, 0f);
        clipPath.lineTo(w - topR, 0f);
        clipPath.quadTo(w, 0f, w, topR);
        clipPath.lineTo(w, h - bottomR);
        clipPath.quadTo(w, h, w - bottomR, h);
        clipPath.lineTo(bottomR, h);
        clipPath.quadTo(0f, h, 0f, h - bottomR);
        clipPath.close();

        float inset = 1.25f * density;
        topContourPath.reset();
        topContourPath.moveTo(inset, topR);
        topContourPath.quadTo(inset, inset, topR, inset);
        topContourPath.lineTo(w - topR, inset);
        topContourPath.quadTo(w - inset, inset, w - inset, topR);
    }

    private void ensureShadersUpToDate(int w, int h) {
        if (w <= 0 || h <= 0) {
            return;
        }
        boolean dimsChanged = w != builtWidth || h != builtHeight;
        boolean paletteChanged = !paletteId.equals(builtPaletteKey)
                || !singleColorHex.equals(builtSingleColorKey);
        if (!dimsChanged && !paletteChanged && horizontalShader != null) {
            return;
        }
        builtWidth = w;
        builtHeight = h;
        builtPaletteKey = paletteId;
        builtSingleColorKey = singleColorHex;

        int singleColor = GboardNeoRgbSettings.parseColorSafe(
                singleColorHex,
                0xFF00E5FF);
        GboardNeoRgbRuntime.fillPaletteStops(paletteId, singleColor, activePaletteColors);

        // Seamless wrapping stops: c0, c1, c2, c3, c4, c0
        int[] loopColors = new int[] {
                activePaletteColors[0],
                activePaletteColors[1],
                activePaletteColors[2],
                activePaletteColors[3],
                activePaletteColors[4],
                activePaletteColors[0]
        };

        horizontalShader = new LinearGradient(
                0f, 0f, w, 0f,
                loopColors,
                null,
                Shader.TileMode.REPEAT);
        diagonalShader = new LinearGradient(
                0f, 0f, w, h,
                loopColors,
                null,
                Shader.TileMode.REPEAT);
        topContourShader = new LinearGradient(
                0f, 0f, w, 0f,
                loopColors,
                null,
                Shader.TileMode.REPEAT);
        edgeSweepShader = new SweepGradient(
                w * 0.5f, h * 0.5f,
                loopColors,
                null);
    }

    private void syncVisibilityAndLoop() {
        if (!enabled) {
            setVisibility(View.GONE);
            stopFrameLoop();
            return;
        }
        setVisibility(View.VISIBLE);
        if (shouldRunContinuousLoop()) {
            ensureFrameLoopIfNeeded();
        } else {
            stopFrameLoop();
        }
    }

    private boolean isPowerSaveActive() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) {
            return false;
        }
        try {
            PowerManager pm = (PowerManager) getContext().getSystemService(Context.POWER_SERVICE);
            return pm != null && pm.isPowerSaveMode();
        } catch (Throwable ignored) {
            return false;
        }
    }

    private boolean shouldRunContinuousLoop() {
        if (!enabled || !isAttachedToWindow() || getVisibility() != View.VISIBLE) {
            return false;
        }
        if (GboardNeoRgbRuntime.shouldPauseAnimations(
                batterySaverPause && isPowerSaveActive(),
                M3ExpressiveMotion.shouldAnimate(getContext()))) {
            return false;
        }
        if (GboardNeoRgbSettings.MODE_STATIC_NEO.equals(mode)) {
            return tapBuffer.hasActiveTaps(SystemClock.uptimeMillis(), speedPercent);
        }
        if (GboardNeoRgbSettings.MODE_TAP_WAVE.equals(mode)) {
            return tapBuffer.hasActiveTaps(SystemClock.uptimeMillis(), speedPercent);
        }
        return true;
    }

    private void ensureFrameLoopIfNeeded() {
        if (frameCallbackScheduled || !shouldRunContinuousLoop()) {
            return;
        }
        frameCallbackScheduled = true;
        lastFrameNanos = 0L;
        Choreographer.getInstance().postFrameCallback(this);
    }

    private void stopFrameLoop() {
        if (frameCallbackScheduled) {
            frameCallbackScheduled = false;
            try {
                Choreographer.getInstance().removeFrameCallback(this);
            } catch (Throwable ignored) {
            }
        }
        lastFrameNanos = 0L;
    }

    @Override
    public void doFrame(long frameTimeNanos) {
        frameCallbackScheduled = false;
        if (!shouldRunContinuousLoop()) {
            lastFrameNanos = 0L;
            return;
        }
        if (lastFrameNanos != 0L) {
            float dt = (frameTimeNanos - lastFrameNanos) / 1_000_000_000f;
            if (dt > MAX_FRAME_DT_SECONDS) {
                dt = MAX_FRAME_DT_SECONDS;
            } else if (dt < 0f) {
                dt = 0f;
            }
            float speedMult = GboardNeoRgbRuntime.computeSpeedMultiplier(speedPercent);
            phase = (phase + dt * BASE_PHASE_SPEED * speedMult) % 1f;
        }
        lastFrameNanos = frameTimeNanos;
        invalidate();

        if (shouldRunContinuousLoop()) {
            frameCallbackScheduled = true;
            Choreographer.getInstance().postFrameCallback(this);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (!enabled) {
            return;
        }
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        ensureShadersUpToDate(w, h);
        if (horizontalShader == null) {
            return;
        }

        float brightness = brightnessPercent / 100f;
        long nowMs = SystemClock.uptimeMillis();
        int saveCount = canvas.save();
        try {
            canvas.clipPath(clipPath);

            // 1. Optional Neo OLED dark backing (protects keycap contrast without muddying labels)
            if (oledBacking) {
                int oledAlpha = Math.round(255f * OLED_BACKING_BASE_ALPHA * (0.55f + 0.45f * brightness));
                oledPaint.setAlpha(Math.max(12, Math.min(90, oledAlpha)));
                canvas.drawRect(0f, 0f, w, h, oledPaint);
            }

            // 2. Ambient RGB Mode
            drawAmbientLayer(canvas, w, h, brightness);

            // 3. Reactive Tap Wave / Cross-Beam / Neon Burst Events
            if (!GboardNeoRgbSettings.TAP_OFF.equals(tapEffect)) {
                drawTapEvents(canvas, w, h, brightness, nowMs);
            }

            // 4. Synchronized 2.5dp top rounded contour LED bar
            drawTopContour(canvas, w, brightness);
        } finally {
            canvas.restoreToCount(saveCount);
        }
    }

    private void drawAmbientLayer(Canvas canvas, int w, int h, float brightness) {
        if (GboardNeoRgbSettings.MODE_NEO_WAVE.equals(mode)) {
            shaderMatrix.setTranslate(phase * w, 0f);
            horizontalShader.setLocalMatrix(shaderMatrix);
            ambientPaint.setShader(horizontalShader);
            ambientPaint.setAlpha(Math.round(42f * brightness));
            canvas.drawRect(0f, 0f, w, h, ambientPaint);

            shaderMatrix.setRotate(phase * 360f, w * 0.5f, h * 0.5f);
            edgeSweepShader.setLocalMatrix(shaderMatrix);
            edgeGlowPaint.setShader(edgeSweepShader);
            edgeGlowPaint.setStrokeWidth(3.2f * density);
            edgeGlowPaint.setAlpha(Math.round(170f * brightness));
            canvas.drawPath(clipPath, edgeGlowPaint);
        } else if (GboardNeoRgbSettings.MODE_DIAGONAL_SPECTRUM.equals(mode)) {
            shaderMatrix.setTranslate(phase * w, phase * h);
            diagonalShader.setLocalMatrix(shaderMatrix);
            ambientPaint.setShader(diagonalShader);
            ambientPaint.setAlpha(Math.round(52f * brightness));
            canvas.drawRect(0f, 0f, w, h, ambientPaint);

            edgeGlowPaint.setShader(diagonalShader);
            edgeGlowPaint.setStrokeWidth(2.8f * density);
            edgeGlowPaint.setAlpha(Math.round(150f * brightness));
            canvas.drawPath(clipPath, edgeGlowPaint);
        } else if (GboardNeoRgbSettings.MODE_BREATHING.equals(mode)) {
            float breath = 0.5f - 0.5f * (float) Math.cos(phase * Math.PI * 2.0);
            int color = GboardNeoRgbRuntime.interpolatePaletteColor(activePaletteColors, phase);
            ambientPaint.setShader(null);
            ambientPaint.setColor(color);
            ambientPaint.setAlpha(Math.round((14f + 42f * breath) * brightness));
            canvas.drawRect(0f, 0f, w, h, ambientPaint);

            edgeGlowPaint.setShader(null);
            edgeGlowPaint.setColor(color);
            edgeGlowPaint.setStrokeWidth((2.2f + 1.8f * breath) * density);
            edgeGlowPaint.setAlpha(Math.round((85f + 135f * breath) * brightness));
            canvas.drawPath(clipPath, edgeGlowPaint);
        } else if (GboardNeoRgbSettings.MODE_EDGE_NEON_GLOW.equals(mode)) {
            shaderMatrix.setRotate(phase * 360f, w * 0.5f, h * 0.5f);
            edgeSweepShader.setLocalMatrix(shaderMatrix);
            edgeGlowPaint.setShader(edgeSweepShader);
            edgeGlowPaint.setStrokeWidth(7f * density);
            edgeGlowPaint.setAlpha(Math.round(70f * brightness));
            canvas.drawPath(clipPath, edgeGlowPaint);

            edgeGlowPaint.setStrokeWidth(2.8f * density);
            edgeGlowPaint.setAlpha(Math.round(215f * brightness));
            canvas.drawPath(clipPath, edgeGlowPaint);
        } else if (GboardNeoRgbSettings.MODE_TAP_WAVE.equals(mode)) {
            // Subtle idle perimeter glow; main energy comes from key taps.
            int idleColor = activePaletteColors[0];
            edgeGlowPaint.setShader(null);
            edgeGlowPaint.setColor(idleColor);
            edgeGlowPaint.setStrokeWidth(2.0f * density);
            edgeGlowPaint.setAlpha(Math.round(68f * brightness));
            canvas.drawPath(clipPath, edgeGlowPaint);
        } else {
            // MODE_STATIC_NEO
            ambientPaint.setShader(horizontalShader);
            shaderMatrix.reset();
            horizontalShader.setLocalMatrix(shaderMatrix);
            ambientPaint.setAlpha(Math.round(30f * brightness));
            canvas.drawRect(0f, 0f, w, h, ambientPaint);

            edgeGlowPaint.setShader(horizontalShader);
            edgeGlowPaint.setStrokeWidth(3.0f * density);
            edgeGlowPaint.setAlpha(Math.round(175f * brightness));
            canvas.drawPath(clipPath, edgeGlowPaint);
        }
    }

    private void drawTopContour(Canvas canvas, int w, float brightness) {
        if (GboardNeoRgbSettings.MODE_STATIC_NEO.equals(mode)
                || GboardNeoRgbSettings.MODE_TAP_WAVE.equals(mode)) {
            shaderMatrix.reset();
        } else {
            shaderMatrix.setTranslate(phase * w, 0f);
        }
        topContourShader.setLocalMatrix(shaderMatrix);
        topContourPaint.setShader(topContourShader);
        topContourPaint.setAlpha(Math.round(220f * brightness));
        canvas.drawPath(topContourPath, topContourPaint);
    }

    private void drawTapEvents(Canvas canvas, int w, int h, float brightness, long nowMs) {
        float speedMult = GboardNeoRgbRuntime.computeSpeedMultiplier(speedPercent);
        float maxDimension = (float) Math.hypot(w, h) * 0.42f * (waveRadiusPercent / 100f);
        long durationMs = GboardNeoRgbRuntime.tapDurationMs(speedPercent);

        for (int i = 0; i < tapBuffer.capacity(); i++) {
            GboardNeoRgbRuntime.TapEvent tap = tapBuffer.getAt(i);
            if (!tap.active) {
                continue;
            }
            long elapsed = nowMs - tap.startMs;
            if (elapsed < 0L || elapsed >= durationMs) {
                tap.active = false;
                continue;
            }
            float progress = elapsed / (float) durationMs;
            float easeOut = 1f - (1f - progress) * (1f - progress);
            float fade = (1f - progress) * (1f - progress);
            int color = GboardNeoRgbRuntime.interpolatePaletteColor(
                    activePaletteColors,
                    (phase + (i * 0.17f) + progress * 0.25f * speedMult) % 1f);

            boolean doBurst = GboardNeoRgbSettings.TAP_NEON_BURST.equals(tapEffect)
                    || GboardNeoRgbSettings.TAP_WAVE_AND_BURST.equals(tapEffect);
            boolean doWave = GboardNeoRgbSettings.TAP_RADIAL_WAVE.equals(tapEffect)
                    || GboardNeoRgbSettings.TAP_WAVE_AND_BURST.equals(tapEffect);
            boolean doCross = GboardNeoRgbSettings.TAP_ROW_COL_CROSS.equals(tapEffect);

            if (doBurst) {
                float halfW = Math.max(14f * density, tap.keyWidth * 0.56f);
                float halfH = Math.max(14f * density, tap.keyHeight * 0.56f);
                keyGlowRect.set(
                        tap.centerX - halfW,
                        tap.centerY - halfH,
                        tap.centerX + halfW,
                        tap.centerY + halfH);
                float corner = 10f * density;
                tapFillPaint.setColor(color);
                tapFillPaint.setAlpha(Math.round(135f * fade * brightness));
                canvas.drawRoundRect(keyGlowRect, corner, corner, tapFillPaint);

                tapRingPaint.setColor(color);
                tapRingPaint.setStrokeWidth(2.4f * density);
                tapRingPaint.setAlpha(Math.round(230f * fade * brightness));
                canvas.drawRoundRect(keyGlowRect, corner, corner, tapRingPaint);
            }

            if (doWave) {
                float startRadius = Math.max(10f * density, Math.min(tap.keyWidth, tap.keyHeight) * 0.35f);
                float radius = startRadius + maxDimension * easeOut;

                tapFillPaint.setColor(color);
                tapFillPaint.setAlpha(Math.round(38f * fade * brightness));
                canvas.drawCircle(tap.centerX, tap.centerY, radius * 0.78f, tapFillPaint);

                // Outer soft halo ring
                tapRingPaint.setColor(color);
                tapRingPaint.setStrokeWidth(10f * density * (1f - progress * 0.5f));
                tapRingPaint.setAlpha(Math.round(62f * fade * brightness));
                canvas.drawCircle(tap.centerX, tap.centerY, radius, tapRingPaint);

                // Crisp primary luminous wavefront
                tapRingPaint.setStrokeWidth(2.6f * density);
                tapRingPaint.setAlpha(Math.round(215f * fade * brightness));
                canvas.drawCircle(tap.centerX, tap.centerY, radius, tapRingPaint);

                // Trailing secondary harmonic ripple
                if (progress > 0.14f) {
                    float innerProgress = (progress - 0.14f) / 0.86f;
                    float innerRadius = startRadius + maxDimension * 0.58f * innerProgress;
                    tapRingPaint.setStrokeWidth(1.6f * density);
                    tapRingPaint.setAlpha(Math.round(130f * (1f - innerProgress) * brightness));
                    canvas.drawCircle(tap.centerX, tap.centerY, innerRadius, tapRingPaint);
                }
            }

            if (doCross) {
                float rowBandHalf = Math.max(10f * density, tap.keyHeight * 0.44f);
                float colBandHalf = Math.max(10f * density, tap.keyWidth * 0.44f);
                float horizExtent = w * (0.25f + 0.85f * easeOut) * (waveRadiusPercent / 100f);
                float vertExtent = h * (0.25f + 0.85f * easeOut) * (waveRadiusPercent / 100f);

                crossBeamPaint.setColor(color);
                crossBeamPaint.setAlpha(Math.round(118f * fade * brightness));
                crossBeamRect.set(
                        tap.centerX - horizExtent,
                        tap.centerY - rowBandHalf,
                        tap.centerX + horizExtent,
                        tap.centerY + rowBandHalf);
                canvas.drawRoundRect(crossBeamRect, 6f * density, 6f * density, crossBeamPaint);

                crossBeamRect.set(
                        tap.centerX - colBandHalf,
                        tap.centerY - vertExtent,
                        tap.centerX + colBandHalf,
                        tap.centerY + vertExtent);
                canvas.drawRoundRect(crossBeamRect, 6f * density, 6f * density, crossBeamPaint);

                tapRingPaint.setColor(color);
                tapRingPaint.setStrokeWidth(2.2f * density);
                tapRingPaint.setAlpha(Math.round(215f * fade * brightness));
                canvas.drawCircle(
                        tap.centerX,
                        tap.centerY,
                        Math.max(14f * density, tap.keyHeight * 0.55f) + 18f * density * easeOut,
                        tapRingPaint);
            }
        }
    }
}
