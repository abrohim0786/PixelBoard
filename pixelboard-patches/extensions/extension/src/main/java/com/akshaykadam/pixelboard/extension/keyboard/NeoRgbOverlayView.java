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
import android.graphics.Color;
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
import android.util.DisplayMetrics;
import android.view.Choreographer;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.ExtractedTextRequest;
import android.view.inputmethod.InputConnection;

import com.akshaykadam.pixelboard.extension.emoji.PixelBoardEmojiSuggester;
import com.akshaykadam.pixelboard.extension.settings.GboardExpressiveLookSettings;

import java.util.Collections;
import java.util.List;

/**
 * Touch-transparent, zero-allocation 60 FPS overlay rendering PixelBoard's
 * Neo RGB LED ambient waves, rounded top edge contour glow, and reactive
 * key tap animations directly over a keyboard root or settings preview card.
 */
public final class NeoRgbOverlayView extends View implements Choreographer.FrameCallback {
    private static final float MAX_FRAME_DT_SECONDS = 0.050f;
    private static final float BASE_PHASE_SPEED = 0.34f;
    private static final float OLED_BACKING_BASE_ALPHA = 0.24f;
    private static final float SWIPE_ACTIVATION_SLOP_DP = 8f;
    private static final float MIN_SWIPE_STEP_DP = 2.5f;

    private final Paint oledPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ambientPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edgeGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint topContourPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tapFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tapRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint crossBeamPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint swipeAuraPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint swipeGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint swipeCorePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final RectF boundsRect = new RectF();
    private final RectF keyGlowRect = new RectF();
    private final RectF crossBeamRect = new RectF();
    private final Path clipPath = new Path();
    private final Path topContourPath = new Path();
    private final Path swipePath = new Path();
    private final Matrix shaderMatrix = new Matrix();

    private final GboardNeoRgbRuntime.TapEventRingBuffer tapBuffer =
            new GboardNeoRgbRuntime.TapEventRingBuffer();
    private final GboardNeoRgbRuntime.SwipeTrailRingBuffer swipeBuffer =
            new GboardNeoRgbRuntime.SwipeTrailRingBuffer();
    private final GboardNeoRgbRuntime.GestureEffectRingBuffer gestureEffects =
            new GboardNeoRgbRuntime.GestureEffectRingBuffer();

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
    private boolean swipeTrailEnabled = GboardNeoRgbSettings.DEFAULT_SWIPE_TRAIL_ENABLED;
    private boolean longPressFullRgbEnabled = GboardNeoRgbSettings.DEFAULT_LONG_PRESS_FULL_RGB;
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
    private int standardAccentColor = 0xFF00E5FF;
    private boolean standardAccentSampled;

    private int activePointerId = MotionEvent.INVALID_POINTER_ID;
    private boolean swipeEngaged;
    private int swipeStrokeCounter;
    private float swipeDownX;
    private float swipeDownY;
    private float lastRecordedSwipeX;
    private float lastRecordedSwipeY;
    private long lastRecordedSwipeMs;

    private boolean holdTracking;
    private boolean holdOverdriveActive;
    private long holdStartMs;
    private long holdReleasedMs = -1L;
    private float holdAnchorX;
    private float holdAnchorY;
    private final Runnable longPressTriggerRunnable = new Runnable() {
        @Override
        public void run() {
            if (!holdTracking || !longPressFullRgbEnabled) {
                return;
            }
            holdOverdriveActive = true;
            if (getVisibility() != View.VISIBLE) {
                setVisibility(View.VISIBLE);
            }
            ensureFrameLoopIfNeeded();
            invalidate();
        }
    };

    private boolean cursorGlowActive;
    private float cursorGlowX;
    private float cursorGlowY;
    private int cursorGlowDirection;

    private final PixelBoardKeyWordOverlay keyWordOverlay = new PixelBoardKeyWordOverlay();
    private List<PixelBoardKeyWordOverlay.KeySlot> cachedKeySlots = Collections.emptyList();
    private int slotsBuiltWidth;
    private int slotsBuiltHeight;

    private boolean swipeUpAcceptEnabled = PixelBoardGesturesRuntime.DEFAULT_SWIPE_UP_ACCEPT;
    private boolean wordsAboveLettersEnabled = PixelBoardGesturesRuntime.DEFAULT_WORDS_ABOVE_LETTERS;
    private boolean swipeDeleteWordEnabled = PixelBoardGesturesRuntime.DEFAULT_SWIPE_DELETE_WORD;
    private boolean swipeSelectAllEnabled = PixelBoardGesturesRuntime.DEFAULT_SWIPE_SELECT_ALL;
    private boolean spacebarCursorEnabled = PixelBoardGesturesRuntime.DEFAULT_SPACEBAR_CURSOR;
    private boolean autoEmojiSuggestEnabled = PixelBoardGesturesRuntime.DEFAULT_AUTO_EMOJI_SUGGEST;
    private String activeAutoEmoji;
    private final Paint emojiPillBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint emojiPillBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint emojiPillTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint emojiHintPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF emojiPillRect = new RectF();
    private boolean darkTheme = true;

    private final View[] traversedKeyViews = new View[8];
    private int traversedKeyCount;
    private PixelBoardGesturesRuntime.GestureOrigin gestureOrigin = PixelBoardGesturesRuntime.GestureOrigin.KEY;
    private float gestureStartX;
    private float gestureStartY;
    private float prevGestureX;
    private int gestureInitialDir;
    private boolean gestureHasHorizontalReversal;
    private boolean liveSpacebarCursorActive;
    private float lastSpacebarCursorX;
    private int downSelectionEnd = -1;
    private String downTextBeforeCursor = "";

    private float topCornerRadiusDp = 28f;
    private float density = 1f;
    private float phase;
    private long lastFrameNanos;
    private boolean frameCallbackScheduled;

    public NeoRgbOverlayView(Context context) {
        super(context);
        setClickable(false);
        setFocusable(false);
        setFocusableInTouchMode(false);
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

        swipeAuraPaint.setStyle(Paint.Style.STROKE);
        swipeAuraPaint.setStrokeCap(Paint.Cap.ROUND);
        swipeAuraPaint.setStrokeJoin(Paint.Join.ROUND);

        swipeGlowPaint.setStyle(Paint.Style.STROKE);
        swipeGlowPaint.setStrokeCap(Paint.Cap.ROUND);
        swipeGlowPaint.setStrokeJoin(Paint.Join.ROUND);

        swipeCorePaint.setStyle(Paint.Style.STROKE);
        swipeCorePaint.setStrokeCap(Paint.Cap.ROUND);
        swipeCorePaint.setStrokeJoin(Paint.Join.ROUND);

        emojiPillBgPaint.setStyle(Paint.Style.FILL);
        emojiPillBorderPaint.setStyle(Paint.Style.STROKE);
        emojiPillTextPaint.setTextAlign(Paint.Align.CENTER);
        emojiHintPaint.setTextAlign(Paint.Align.CENTER);
        emojiHintPaint.setFakeBoldText(true);

        reloadConfigurationFromPreferences();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        // Never request intrinsic size or alter parent keyboard container layout.
        int w = MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.EXACTLY
                ? MeasureSpec.getSize(widthMeasureSpec)
                : 0;
        int h = MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.EXACTLY
                ? MeasureSpec.getSize(heightMeasureSpec)
                : 0;
        setMeasuredDimension(w, h);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        // Strictly touch-transparent so typing, glide, and cursor gestures pass straight through.
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        // Strictly touch-transparent so typing, glide, and cursor gestures pass straight through.
        return false;
    }

    private boolean isOversizedForScreen(int heightPx) {
        if (heightPx <= 0 || getResources() == null) {
            return false;
        }
        DisplayMetrics dm = getResources().getDisplayMetrics();
        return dm != null && dm.heightPixels > 0 && heightPx > (dm.heightPixels * 0.65f);
    }

    public void setForcePreviewActive(boolean forcePreviewActive) {
        this.forcePreviewActive = forcePreviewActive;
        reloadConfigurationFromPreferences();
    }

    public void reloadConfigurationFromPreferences() {
        try {
            Context ctx = getContext();
            this.enabled = forcePreviewActive || GboardNeoRgbSettings.isEnabled(ctx);
            this.swipeTrailEnabled = GboardNeoRgbSettings.isSwipeTrailEnabled(ctx);
            this.longPressFullRgbEnabled = GboardNeoRgbSettings.isLongPressFullRgbEnabled(ctx);
            this.mode = GboardNeoRgbSettings.getMode(ctx);
            this.tapEffect = GboardNeoRgbSettings.getTapEffect(ctx);
            this.paletteId = GboardNeoRgbSettings.getPalette(ctx);
            this.singleColorHex = GboardNeoRgbSettings.getSingleColor(ctx);
            this.speedPercent = GboardNeoRgbSettings.getSpeedPercent(ctx);
            this.brightnessPercent = GboardNeoRgbSettings.getBrightnessPercent(ctx);
            this.waveRadiusPercent = GboardNeoRgbSettings.getWaveRadiusPercent(ctx);
            this.oledBacking = GboardNeoRgbSettings.isOledBackingEnabled(ctx);
            this.batterySaverPause = GboardNeoRgbSettings.isBatterySaverPauseEnabled(ctx);
            this.swipeUpAcceptEnabled = PixelBoardGesturesRuntime.isSwipeUpAcceptEnabled(ctx);
            this.wordsAboveLettersEnabled = PixelBoardGesturesRuntime.isWordsAboveLettersEnabled(ctx);
            this.swipeDeleteWordEnabled = PixelBoardGesturesRuntime.isSwipeDeleteWordEnabled(ctx);
            this.swipeSelectAllEnabled = PixelBoardGesturesRuntime.isSwipeSelectAllEnabled(ctx);
            this.spacebarCursorEnabled = PixelBoardGesturesRuntime.isSpacebarCursorEnabled(ctx);
            this.autoEmojiSuggestEnabled = PixelBoardGesturesRuntime.isAutoEmojiSuggestEnabled(ctx);
            this.standardAccentSampled = false;
            this.darkTheme = this.enabled || GboardNeoRgbRuntime.isDarkTheme(getRootView());

            boolean expressive = GboardExpressiveLookSettings.isEnabled(ctx);
            this.topCornerRadiusDp = expressive
                    ? (float) GboardExpressiveLookSettings.TOP_CORNER_RADIUS_DP
                    : 8f;

            ensureShadersUpToDate(getWidth(), getHeight());
            updateContourPaths(getWidth(), getHeight());
            if (!this.wordsAboveLettersEnabled) {
                keyWordOverlay.clear();
            } else {
                refreshWordOverlayInternal(false);
            }
            refreshAutoEmojiSuggestion();
            syncVisibilityAndLoop();
            invalidate();
        } catch (Throwable ignored) {
        }
    }

    public void refreshWordOverlay() {
        try {
            Context ctx = getContext();
            this.wordsAboveLettersEnabled = PixelBoardGesturesRuntime.isWordsAboveLettersEnabled(ctx);
            this.autoEmojiSuggestEnabled = PixelBoardGesturesRuntime.isAutoEmojiSuggestEnabled(ctx);
            refreshWordOverlayInternal(true);
            refreshAutoEmojiSuggestion();
            syncVisibilityAndLoop();
            invalidate();
        } catch (Throwable ignored) {
        }
    }

    private void refreshAutoEmojiSuggestion() {
        if (!autoEmojiSuggestEnabled || forcePreviewActive) {
            activeAutoEmoji = null;
            return;
        }
        String prefix = PixelBoardGesturesRuntime.extractCurrentTypedPrefix();
        if (prefix == null || prefix.isEmpty()) {
            activeAutoEmoji = null;
            return;
        }
        String emoji = PixelBoardEmojiSuggester.suggestForDraft(prefix, "en_in");
        activeAutoEmoji = (emoji != null && !emoji.isEmpty()) ? emoji : null;
    }

    private void refreshWordOverlayInternal(boolean allowCollect) {
        if (!wordsAboveLettersEnabled || forcePreviewActive) {
            keyWordOverlay.clear();
            return;
        }
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        if (allowCollect) {
            List<PixelBoardKeyWordOverlay.KeySlot> fresh =
                    GboardNeoRgbRuntime.collectLetterKeySlots(null, this);
            if (!fresh.isEmpty() || cachedKeySlots.isEmpty()) {
                cachedKeySlots = fresh;
                slotsBuiltWidth = w;
                slotsBuiltHeight = h;
            }
        }
        if (cachedKeySlots.size() < 18) {
            cachedKeySlots = GboardNeoRgbRuntime.buildFallbackQwertySlots(w, h);
            slotsBuiltWidth = w;
            slotsBuiltHeight = h;
        }
        if (cachedKeySlots.isEmpty()) {
            keyWordOverlay.clear();
            return;
        }
        String prefix = PixelBoardGesturesRuntime.extractCurrentTypedPrefix();
        if (prefix.isEmpty()) {
            keyWordOverlay.clear();
            return;
        }
        List<String> candidates = PixelBoardGesturesRuntime.resolveCandidatesForPrefix(prefix);
        if (candidates == null || candidates.isEmpty()) {
            keyWordOverlay.clear();
            return;
        }
        List<PixelBoardKeyWordOverlay.Placement> placements =
                PixelBoardKeyWordOverlay.computePlacements(
                        cachedKeySlots, prefix, candidates, PixelBoardKeyWordOverlay.MAX_WORDS);
        keyWordOverlay.setPlacements(placements);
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

    public void triggerSwipeUpLiftArc(float startX, float startY, float targetX, float targetY) {
        try {
            long nowMs = SystemClock.uptimeMillis();
            gestureEffects.pushEffect(
                    GboardNeoRgbRuntime.EFFECT_SWIPE_UP_LIFT_ARC,
                    startX, startY, targetX, targetY, nowMs);
            if (getVisibility() != View.VISIBLE) {
                setVisibility(View.VISIBLE);
            }
            ensureFrameLoopIfNeeded();
            invalidate();
        } catch (Throwable ignored) {
        }
    }

    public void triggerSwipeDeleteWave(float startX, float endX, float y) {
        try {
            long nowMs = SystemClock.uptimeMillis();
            gestureEffects.pushEffect(
                    GboardNeoRgbRuntime.EFFECT_SWIPE_DELETE_WAVE,
                    startX, y, endX, y, nowMs);
            if (getVisibility() != View.VISIBLE) {
                setVisibility(View.VISIBLE);
            }
            ensureFrameLoopIfNeeded();
            invalidate();
        } catch (Throwable ignored) {
        }
    }

    public void triggerSelectAllSweep() {
        try {
            long nowMs = SystemClock.uptimeMillis();
            int w = getWidth();
            int h = getHeight();
            gestureEffects.pushEffect(
                    GboardNeoRgbRuntime.EFFECT_SWIPE_SELECT_ALL_SWEEP,
                    0f, h * 0.5f, Math.max(1f, w), h * 0.5f, nowMs);
            if (getVisibility() != View.VISIBLE) {
                setVisibility(View.VISIBLE);
            }
            ensureFrameLoopIfNeeded();
            invalidate();
        } catch (Throwable ignored) {
        }
    }

    public void updateSpacebarCursorGlow(boolean active, float normX, float y, int direction) {
        this.cursorGlowActive = active;
        this.cursorGlowX = normX;
        this.cursorGlowY = y;
        this.cursorGlowDirection = direction;
        if (active && getVisibility() != View.VISIBLE) {
            setVisibility(View.VISIBLE);
        }
        ensureFrameLoopIfNeeded();
        invalidate();
    }

    private void cancelLongPressHold() {
        removeCallbacks(longPressTriggerRunnable);
        if (holdOverdriveActive) {
            holdReleasedMs = SystemClock.uptimeMillis();
        }
        holdTracking = false;
        holdOverdriveActive = false;
    }

    public void onSwipeTouchEvent(MotionEvent event, float offsetX, float offsetY) {
        onSwipeTouchEvent(null, event, offsetX, offsetY);
    }

    public void onSwipeTouchEvent(View hostHint, MotionEvent event, float offsetX, float offsetY) {
        try {
            boolean gesturesActive = !forcePreviewActive
                    && (swipeUpAcceptEnabled
                            || swipeDeleteWordEnabled
                            || swipeSelectAllEnabled
                            || spacebarCursorEnabled);
            if (event == null || (!enabled && !swipeTrailEnabled && !longPressFullRgbEnabled && !gesturesActive)) {
                return;
            }
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                activePointerId = event.getPointerId(0);
                swipeDownX = event.getX(0) + offsetX;
                swipeDownY = event.getY(0) + offsetY;
                lastRecordedSwipeX = swipeDownX;
                lastRecordedSwipeY = swipeDownY;
                lastRecordedSwipeMs = SystemClock.uptimeMillis();
                swipeEngaged = false;

                traversedKeyCount = 0;
                gestureHasHorizontalReversal = false;
                gestureInitialDir = 0;
                liveSpacebarCursorActive = false;
                gestureStartX = swipeDownX;
                gestureStartY = swipeDownY;
                prevGestureX = swipeDownX;
                lastSpacebarCursorX = swipeDownX;
                gestureOrigin = PixelBoardGesturesRuntime.GestureOrigin.KEY;
                downSelectionEnd = -1;
                downTextBeforeCursor = "";

                if (gesturesActive) {
                    GboardNeoRgbRuntime.TouchZoneInfo zone =
                            GboardNeoRgbRuntime.resolveTouchZone(hostHint, this, swipeDownX, swipeDownY);
                    if (zone != null) {
                        gestureOrigin = zone.origin;
                        recordTraversedKeyView(zone.hitView);
                    }
                    snapshotEditorStateAtDown();
                }

                removeCallbacks(longPressTriggerRunnable);
                if (longPressFullRgbEnabled) {
                    holdTracking = true;
                    holdOverdriveActive = false;
                    holdStartMs = SystemClock.uptimeMillis();
                    holdReleasedMs = -1L;
                    holdAnchorX = swipeDownX;
                    holdAnchorY = swipeDownY;
                    postDelayed(longPressTriggerRunnable, GboardNeoRgbRuntime.LONG_PRESS_DELAY_MS);
                }
                return;
            }

            if (action == MotionEvent.ACTION_MOVE) {
                int pointerIndex = activePointerId == MotionEvent.INVALID_POINTER_ID
                        ? 0
                        : event.findPointerIndex(activePointerId);
                if (pointerIndex < 0) {
                    pointerIndex = 0;
                    activePointerId = event.getPointerId(0);
                }
                float currentX = event.getX(pointerIndex) + offsetX;
                float currentY = event.getY(pointerIndex) + offsetY;
                float moveDx = currentX - holdAnchorX;
                float moveDy = currentY - holdAnchorY;
                float slopPx = SWIPE_ACTIVATION_SLOP_DP * density;
                if (holdTracking && (moveDx * moveDx + moveDy * moveDy) > (slopPx * slopPx)) {
                    cancelLongPressHold();
                }

                if (gesturesActive) {
                    handleGestureMove(hostHint, currentX, currentY);
                }

                int historySize = event.getHistorySize();
                for (int h = 0; h < historySize; h++) {
                    recordSwipeSample(
                            event.getHistoricalX(pointerIndex, h) + offsetX,
                            event.getHistoricalY(pointerIndex, h) + offsetY,
                            event.getHistoricalEventTime(h));
                }
                recordSwipeSample(currentX, currentY, event.getEventTime());
                return;
            }

            if (action == MotionEvent.ACTION_POINTER_UP) {
                int upIndex = event.getActionIndex();
                if (event.getPointerId(upIndex) == activePointerId) {
                    if (swipeEngaged) {
                        recordSwipeSample(
                                event.getX(upIndex) + offsetX,
                                event.getY(upIndex) + offsetY,
                                event.getEventTime());
                    }
                    cancelLongPressHold();
                    if (liveSpacebarCursorActive) {
                        updateSpacebarCursorGlow(false, 0f, 0f, 0);
                        liveSpacebarCursorActive = false;
                    }
                    activePointerId = MotionEvent.INVALID_POINTER_ID;
                    swipeEngaged = false;
                }
                return;
            }

            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                cancelLongPressHold();
                int pointerIndex = activePointerId == MotionEvent.INVALID_POINTER_ID
                        ? 0
                        : event.findPointerIndex(activePointerId);
                boolean hasValidPoint = pointerIndex >= 0 && pointerIndex < event.getPointerCount();
                float endX = hasValidPoint ? (event.getX(pointerIndex) + offsetX) : lastRecordedSwipeX;
                float endY = hasValidPoint ? (event.getY(pointerIndex) + offsetY) : lastRecordedSwipeY;

                if (swipeEngaged && hasValidPoint) {
                    swipeBuffer.pushPoint(
                            endX,
                            endY,
                            event.getEventTime(),
                            swipeStrokeCounter,
                            1f);
                    ensureFrameLoopIfNeeded();
                    invalidate();
                }

                if (gesturesActive) {
                    if (action == MotionEvent.ACTION_UP) {
                        handleGestureUp(endX, endY);
                    } else if (liveSpacebarCursorActive) {
                        updateSpacebarCursorGlow(false, 0f, 0f, 0);
                        liveSpacebarCursorActive = false;
                    }
                }
                activePointerId = MotionEvent.INVALID_POINTER_ID;
                swipeEngaged = false;
            }
        } catch (Throwable ignored) {
        }
    }

    private void recordTraversedKeyView(View keyView) {
        if (keyView == null || traversedKeyCount >= traversedKeyViews.length) {
            return;
        }
        for (int i = 0; i < traversedKeyCount; i++) {
            if (traversedKeyViews[i] == keyView) {
                return;
            }
        }
        traversedKeyViews[traversedKeyCount++] = keyView;
    }

    private void snapshotEditorStateAtDown() {
        try {
            InputConnection ic = PixelBoardGesturesRuntime.resolveActiveInputConnection();
            if (ic == null) {
                return;
            }
            if (gestureOrigin == PixelBoardGesturesRuntime.GestureOrigin.BACKSPACE) {
                CharSequence before = ic.getTextBeforeCursor(32, 0);
                downTextBeforeCursor = before == null ? "" : before.toString();
            } else if (gestureOrigin == PixelBoardGesturesRuntime.GestureOrigin.SPACE) {
                ExtractedText extracted = ic.getExtractedText(new ExtractedTextRequest(), 0);
                if (extracted != null) {
                    downSelectionEnd = extracted.selectionEnd;
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private void handleGestureMove(View hostHint, float currentX, float currentY) {
        float stepDx = currentX - prevGestureX;
        float reversalStepPx = 8f * density;
        if (Math.abs(stepDx) >= reversalStepPx) {
            int dir = stepDx > 0f ? 1 : -1;
            if (gestureInitialDir == 0) {
                gestureInitialDir = dir;
            } else if (dir != gestureInitialDir) {
                gestureHasHorizontalReversal = true;
            }
            prevGestureX = currentX;
        }
        if (traversedKeyCount < 7) {
            GboardNeoRgbRuntime.TouchZoneInfo zone =
                    GboardNeoRgbRuntime.resolveTouchZone(hostHint, this, currentX, currentY);
            if (zone != null) {
                recordTraversedKeyView(zone.hitView);
            }
        }
        if (spacebarCursorEnabled && gestureOrigin == PixelBoardGesturesRuntime.GestureOrigin.SPACE) {
            float engagePx = PixelBoardGesturesRuntime.SPACEBAR_CURSOR_ENGAGE_DP * density;
            if (!liveSpacebarCursorActive && Math.abs(currentX - gestureStartX) >= engagePx) {
                liveSpacebarCursorActive = true;
            }
            if (liveSpacebarCursorActive) {
                float stepPx = 14f * density;
                float delta = currentX - lastSpacebarCursorX;
                if (Math.abs(delta) >= stepPx) {
                    int steps = (int) (delta / stepPx);
                    if (steps != 0) {
                        lastSpacebarCursorX += steps * stepPx;
                        int observedEnd = readSelectionEnd();
                        boolean nativeMovedCursor = downSelectionEnd >= 0
                                && observedEnd >= 0
                                && observedEnd != downSelectionEnd;
                        if (nativeMovedCursor) {
                            // Gboard native spacebar cursor control already moved selection; track it.
                            downSelectionEnd = observedEnd;
                        } else if (PixelBoardGesturesRuntime.moveCursorBySteps(steps)) {
                            downSelectionEnd = readSelectionEnd();
                        }
                    }
                }
                updateSpacebarCursorGlow(true, currentX, currentY, delta >= 0f ? 1 : -1);
            }
        }
    }

    private void handleGestureUp(float endX, float endY) {
        if (liveSpacebarCursorActive) {
            updateSpacebarCursorGlow(false, 0f, 0f, 0);
            liveSpacebarCursorActive = false;
            return;
        }
        PixelBoardGesturesRuntime.GestureConfig cfg = new PixelBoardGesturesRuntime.GestureConfig(
                swipeUpAcceptEnabled,
                swipeDeleteWordEnabled,
                swipeSelectAllEnabled,
                spacebarCursorEnabled);
        PixelBoardGesturesRuntime.GestureAction action =
                PixelBoardGesturesRuntime.classifySwipeGesture(
                        gestureOrigin,
                        gestureStartX,
                        gestureStartY,
                        endX,
                        endY,
                        getWidth(),
                        density,
                        Math.max(1, traversedKeyCount),
                        gestureHasHorizontalReversal,
                        cfg);
        int w = Math.max(1, getWidth());
        switch (action) {
            case SWIPE_UP_ACCEPT_LEFT:
                if (PixelBoardGesturesRuntime.performAcceptSuggestion(0)) {
                    triggerSwipeUpLiftArc(gestureStartX, gestureStartY, w * 0.16f, 0f);
                }
                break;
            case SWIPE_UP_ACCEPT_CENTER:
                if (PixelBoardGesturesRuntime.performAcceptSuggestion(1)) {
                    triggerSwipeUpLiftArc(gestureStartX, gestureStartY, w * 0.50f, 0f);
                }
                break;
            case SWIPE_UP_ACCEPT_RIGHT:
                if (PixelBoardGesturesRuntime.performAcceptSuggestion(2)) {
                    triggerSwipeUpLiftArc(gestureStartX, gestureStartY, w * 0.84f, 0f);
                }
                break;
            case SWIPE_DELETE_WORD: {
                boolean nativeDeleted = didNativeGestureDeleteFire();
                if (nativeDeleted || PixelBoardGesturesRuntime.performDeleteWord()) {
                    triggerSwipeDeleteWave(gestureStartX, endX, gestureStartY);
                }
                break;
            }
            case SWIPE_SELECT_ALL:
                if (PixelBoardGesturesRuntime.performSelectAll()) {
                    triggerSelectAllSweep();
                }
                break;
            default:
                break;
        }
    }

    private int readSelectionEnd() {
        try {
            InputConnection ic = PixelBoardGesturesRuntime.resolveActiveInputConnection();
            if (ic == null) {
                return -1;
            }
            ExtractedText extracted = ic.getExtractedText(new ExtractedTextRequest(), 0);
            return extracted != null ? extracted.selectionEnd : -1;
        } catch (Throwable ignored) {
            return -1;
        }
    }

    private boolean didNativeGestureDeleteFire() {
        if (gestureOrigin != PixelBoardGesturesRuntime.GestureOrigin.BACKSPACE
                || downTextBeforeCursor.isEmpty()) {
            return false;
        }
        try {
            InputConnection ic = PixelBoardGesturesRuntime.resolveActiveInputConnection();
            if (ic == null) {
                return false;
            }
            CharSequence now = ic.getTextBeforeCursor(32, 0);
            String nowStr = now == null ? "" : now.toString();
            return nowStr.length() < downTextBeforeCursor.length()
                    && !downTextBeforeCursor.equals(nowStr);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private void recordSwipeSample(float x, float y, long eventTimeMs) {
        if (!swipeTrailEnabled) {
            return;
        }
        if (!swipeEngaged) {
            float dx = x - swipeDownX;
            float dy = y - swipeDownY;
            float slopPx = SWIPE_ACTIVATION_SLOP_DP * density;
            if ((dx * dx + dy * dy) < (slopPx * slopPx)) {
                return;
            }
            swipeEngaged = true;
            swipeStrokeCounter++;
            if (!standardAccentSampled && !enabled) {
                standardAccentColor = GboardNeoRgbRuntime.sampleStandardAccentColor(getRootView());
                standardAccentSampled = true;
            }
            swipeBuffer.pushPoint(swipeDownX, swipeDownY, eventTimeMs, swipeStrokeCounter);
            swipeBuffer.pushPoint(x, y, eventTimeMs, swipeStrokeCounter);
            lastRecordedSwipeX = x;
            lastRecordedSwipeY = y;
            if (getVisibility() != View.VISIBLE) {
                setVisibility(View.VISIBLE);
            }
            ensureFrameLoopIfNeeded();
            invalidate();
            return;
        }
        float stepDx = x - lastRecordedSwipeX;
        float stepDy = y - lastRecordedSwipeY;
        float minStepPx = MIN_SWIPE_STEP_DP * density;
        float distSq = stepDx * stepDx + stepDy * stepDy;
        if (distSq >= (minStepPx * minStepPx)) {
            long dtMs = Math.max(4L, eventTimeMs - lastRecordedSwipeMs);
            float dpPerMs = (float) (Math.sqrt(distSq) / density) / dtMs;
            float speedRatio = Math.max(0.65f, Math.min(1.6f, 0.72f + dpPerMs * 0.45f));
            swipeBuffer.pushPoint(x, y, eventTimeMs, swipeStrokeCounter, speedRatio);
            lastRecordedSwipeX = x;
            lastRecordedSwipeY = y;
            lastRecordedSwipeMs = eventTimeMs;
            if (getVisibility() != View.VISIBLE) {
                setVisibility(View.VISIBLE);
            }
            ensureFrameLoopIfNeeded();
            invalidate();
        }
    }

    public void clearTaps() {
        tapBuffer.clear();
        swipeBuffer.clear();
        gestureEffects.clear();
        cursorGlowActive = false;
        cancelLongPressHold();
        holdReleasedMs = -1L;
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        reloadConfigurationFromPreferences();
    }

    @Override
    protected void onDetachedFromWindow() {
        cancelLongPressHold();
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
        if (isOversizedForScreen(h)) {
            stopFrameLoop();
            setVisibility(View.GONE);
            return;
        }
        boundsRect.set(0f, 0f, w, h);
        slotsBuiltWidth = 0;
        slotsBuiltHeight = 0;
        cachedKeySlots = Collections.emptyList();
        updateContourPaths(w, h);
        ensureShadersUpToDate(w, h);
        if (wordsAboveLettersEnabled) {
            post(this::refreshWordOverlay);
        }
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

    private float currentLongPressOverdrive(long nowMs) {
        long holdElapsed = holdTracking ? Math.max(0L, nowMs - holdStartMs) : 0L;
        long releaseElapsed = (!holdOverdriveActive && holdReleasedMs >= 0L)
                ? Math.max(0L, nowMs - holdReleasedMs)
                : -1L;
        return GboardNeoRgbRuntime.computeLongPressOverdriveIntensity(
                longPressFullRgbEnabled,
                holdOverdriveActive,
                holdElapsed,
                releaseElapsed);
    }

    private boolean hasAnyExtraVisualActive(long nowMs) {
        if (swipeTrailEnabled && swipeBuffer.hasActivePoints(nowMs, speedPercent)) {
            return true;
        }
        if (gestureEffects.hasActiveEffects(nowMs, speedPercent)) {
            return true;
        }
        if (cursorGlowActive) {
            return true;
        }
        return currentLongPressOverdrive(nowMs) > 0.005f;
    }

    private boolean hasVisibleStaticOverlay() {
        boolean hasWords = !forcePreviewActive && wordsAboveLettersEnabled && keyWordOverlay.getActiveCount() > 0;
        boolean hasEmoji = !forcePreviewActive && autoEmojiSuggestEnabled
                && activeAutoEmoji != null && !activeAutoEmoji.isEmpty();
        return hasWords || hasEmoji;
    }

    private void syncVisibilityAndLoop() {
        long nowMs = SystemClock.uptimeMillis();
        boolean hasExtra = hasAnyExtraVisualActive(nowMs);
        boolean hasStatic = hasVisibleStaticOverlay();
        if (!enabled && !hasExtra && !hasStatic) {
            setVisibility(View.INVISIBLE);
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
        if (!isAttachedToWindow() || getVisibility() != View.VISIBLE) {
            return false;
        }
        long nowMs = SystemClock.uptimeMillis();
        boolean hasExtra = hasAnyExtraVisualActive(nowMs);
        if (!enabled) {
            return hasExtra;
        }
        if (GboardNeoRgbRuntime.shouldPauseAnimations(
                batterySaverPause && isPowerSaveActive(),
                M3ExpressiveMotion.shouldAnimate(getContext()))) {
            return false;
        }
        if (GboardNeoRgbSettings.MODE_STATIC_NEO.equals(mode)
                || GboardNeoRgbSettings.MODE_TAP_WAVE.equals(mode)) {
            return hasExtra || tapBuffer.hasActiveTaps(nowMs, speedPercent);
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
            if (!enabled && !hasVisibleStaticOverlay()) {
                setVisibility(View.INVISIBLE);
            }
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
        } else if (!enabled && !hasVisibleStaticOverlay()) {
            setVisibility(View.INVISIBLE);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        long nowMs = SystemClock.uptimeMillis();
        boolean hasActiveSwipe = swipeTrailEnabled && swipeBuffer.hasActivePoints(nowMs, speedPercent);
        boolean hasGestureFx = gestureEffects.hasActiveEffects(nowMs, speedPercent);
        boolean hasStaticWords = !forcePreviewActive && wordsAboveLettersEnabled && keyWordOverlay.getActiveCount() > 0;
        boolean hasAutoEmoji = !forcePreviewActive && autoEmojiSuggestEnabled
                && activeAutoEmoji != null && !activeAutoEmoji.isEmpty();
        float longPressOverdrive = currentLongPressOverdrive(nowMs);
        if (!enabled && !hasActiveSwipe && !hasGestureFx && !cursorGlowActive
                && longPressOverdrive <= 0.005f && !hasStaticWords && !hasAutoEmoji) {
            return;
        }
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0 || isOversizedForScreen(h)) {
            return;
        }
        ensureShadersUpToDate(w, h);
        if (horizontalShader == null) {
            return;
        }

        float brightness = brightnessPercent / 100f;
        int saveCount = canvas.save();
        try {
            canvas.clipPath(clipPath);

            if (enabled) {
                // Overlay renders above key views: keep oledPaint non-obscuring (alpha 0)
                // so keycaps and legends remain 100% crisp and readable at all times.
                oledPaint.setAlpha(0);
                drawAmbientLayer(canvas, w, h, brightness);
                if (!GboardNeoRgbSettings.TAP_OFF.equals(tapEffect)) {
                    drawTapEvents(canvas, w, h, brightness, nowMs);
                }
                drawTopContour(canvas, w, brightness);
            }

            if (longPressOverdrive > 0.005f) {
                drawFullSystemLongPressOverdrive(canvas, w, h, brightness, longPressOverdrive, nowMs);
            }

            if (hasActiveSwipe) {
                drawSwipeTrail(canvas, brightness, nowMs);
            }

            if (hasGestureFx) {
                drawGestureEffects(canvas, w, h, brightness, nowMs);
            }

            if (cursorGlowActive) {
                drawSpacebarCursorGlow(canvas, w, h, brightness);
            }

            if (hasStaticWords) {
                int pillAccent = enabled ? activePaletteColors[0] : standardAccentColor;
                keyWordOverlay.drawOverlay(canvas, w, enabled || darkTheme, pillAccent, density);
            }

            if (hasAutoEmoji) {
                int pillAccent = enabled ? activePaletteColors[0] : standardAccentColor;
                drawAutoEmojiBadge(canvas, w, enabled || darkTheme, pillAccent);
            }
        } finally {
            canvas.restoreToCount(saveCount);
        }
    }

    private void drawAutoEmojiBadge(Canvas canvas, int w, boolean useDarkSurface, int accentColor) {
        String emoji = activeAutoEmoji;
        if (emoji == null || emoji.isEmpty()) {
            return;
        }
        float d = Math.max(1f, density);
        emojiPillTextPaint.setTextSize(17f * d);
        emojiPillTextPaint.setColor(0xFFFFFFFF);
        emojiPillTextPaint.setAlpha(255);

        emojiHintPaint.setTextSize(9.5f * d);
        emojiHintPaint.setColor(useDarkSurface ? accentColor : Color.rgb(29, 78, 216));
        emojiHintPaint.setAlpha(235);

        float emojiW = emojiPillTextPaint.measureText(emoji);
        float pillW = Math.max(52f * d, emojiW + 26f * d);
        float pillH = 28f * d;
        float right = w - 8f * d;
        float left = Math.max(4f * d, right - pillW);
        float top = 6f * d;
        float radius = pillH * 0.5f;

        emojiPillRect.set(left, top, left + pillW, top + pillH);

        // Soft outer neon halo
        emojiPillBorderPaint.setColor(Color.argb(
                95, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)));
        emojiPillBorderPaint.setStrokeWidth(4.5f * d);
        canvas.drawRoundRect(emojiPillRect, radius, radius, emojiPillBorderPaint);

        // High-contrast backing surface
        emojiPillBgPaint.setColor(useDarkSurface ? Color.argb(236, 15, 20, 34) : Color.argb(244, 255, 255, 255));
        canvas.drawRoundRect(emojiPillRect, radius, radius, emojiPillBgPaint);

        // Crisp glowing accent border
        emojiPillBorderPaint.setColor(Color.argb(
                220, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)));
        emojiPillBorderPaint.setStrokeWidth(1.5f * d);
        canvas.drawRoundRect(emojiPillRect, radius, radius, emojiPillBorderPaint);

        float centerX = left + pillW * 0.44f;
        float textBaseline = top + pillH * 0.72f;
        canvas.drawText(emoji, centerX, textBaseline, emojiPillTextPaint);
        canvas.drawText("↑", left + pillW - 10f * d, top + pillH * 0.64f, emojiHintPaint);
    }

    private void drawFullSystemLongPressOverdrive(
            Canvas canvas, int w, int h, float brightness, float intensity, long nowMs) {
        float effectiveBrightness = enabled ? brightness : 0.90f;
        shaderMatrix.setRotate(phase * 360f, w * 0.5f, h * 0.5f);
        edgeSweepShader.setLocalMatrix(shaderMatrix);

        // Full-matrix pulsing RGB surge
        ambientPaint.setShader(edgeSweepShader);
        ambientPaint.setAlpha(Math.round(78f * intensity * effectiveBrightness));
        canvas.drawRect(0f, 0f, w, h, ambientPaint);

        // Full-perimeter RGB neon overdrive border
        edgeGlowPaint.setShader(edgeSweepShader);
        edgeGlowPaint.setStrokeWidth((5.5f + 3.5f * intensity) * density);
        edgeGlowPaint.setAlpha(Math.round(135f * intensity * effectiveBrightness));
        canvas.drawPath(clipPath, edgeGlowPaint);

        edgeGlowPaint.setStrokeWidth(2.6f * density);
        edgeGlowPaint.setAlpha(Math.round(240f * intensity * effectiveBrightness));
        canvas.drawPath(clipPath, edgeGlowPaint);

        // Pulsing shockwave rings radiating across full keyboard from hold anchor
        float pulse = ((Math.max(0L, nowMs - holdStartMs) % 720L) / 720f);
        float maxRadius = (float) Math.hypot(w, h) * 0.92f;
        int ringColor = GboardNeoRgbRuntime.interpolatePaletteColor(activePaletteColors, (phase + pulse) % 1f);
        tapRingPaint.setColor(ringColor);
        tapRingPaint.setStrokeWidth(3.2f * density);
        tapRingPaint.setAlpha(Math.round(185f * (1f - pulse) * intensity * effectiveBrightness));
        canvas.drawCircle(holdAnchorX, holdAnchorY, Math.max(16f * density, maxRadius * pulse), tapRingPaint);
    }

    private void drawGestureEffects(
            Canvas canvas, int w, int h, float brightness, long nowMs) {
        long durationMs = GboardNeoRgbRuntime.gestureEffectDurationMs(speedPercent);
        float effectiveBrightness = enabled ? brightness : 0.88f;

        for (int i = 0; i < gestureEffects.capacity(); i++) {
            GboardNeoRgbRuntime.GestureEffectEvent fx = gestureEffects.getAt(i);
            if (!fx.active) {
                continue;
            }
            long elapsed = Math.max(0L, nowMs - fx.startMs);
            if (elapsed >= durationMs) {
                fx.active = false;
                continue;
            }
            float p = elapsed / (float) durationMs;
            float fade = (1f - p) * (1f - p);
            float ease = 1f - (1f - p) * (1f - p);
            int color = enabled
                    ? GboardNeoRgbRuntime.interpolatePaletteColor(activePaletteColors, (phase + i * 0.21f) % 1f)
                    : standardAccentColor;

            if (fx.type == GboardNeoRgbRuntime.EFFECT_SWIPE_UP_LIFT_ARC) {
                float curX = fx.startX + (fx.endX - fx.startX) * ease;
                float curY = fx.startY + (fx.endY - fx.startY) * ease;
                swipeGlowPaint.setColor(color);
                swipeGlowPaint.setStrokeWidth(6.5f * density * (1f - p * 0.4f));
                swipeGlowPaint.setAlpha(Math.round(170f * fade * effectiveBrightness));
                swipePath.reset();
                swipePath.moveTo(fx.startX, fx.startY);
                swipePath.quadTo((fx.startX + curX) * 0.5f, Math.min(fx.startY, curY) - 18f * density, curX, curY);
                canvas.drawPath(swipePath, swipeGlowPaint);

                tapFillPaint.setColor(0xFFFFFFFF);
                tapFillPaint.setAlpha(Math.round(215f * fade * effectiveBrightness));
                canvas.drawCircle(curX, curY, 5.5f * density * (1f - p * 0.35f), tapFillPaint);
            } else if (fx.type == GboardNeoRgbRuntime.EFFECT_SWIPE_DELETE_WAVE) {
                float curX = fx.startX + (fx.endX - fx.startX) * ease;
                float bandHalf = 22f * density;
                crossBeamPaint.setColor(0xFFFF4D6D);
                crossBeamPaint.setAlpha(Math.round(135f * fade * effectiveBrightness));
                crossBeamRect.set(
                        Math.min(fx.startX, curX) - 24f * density,
                        fx.startY - bandHalf,
                        Math.max(fx.startX, curX) + 12f * density,
                        fx.startY + bandHalf);
                canvas.drawRoundRect(crossBeamRect, 12f * density, 12f * density, crossBeamPaint);
            } else if (fx.type == GboardNeoRgbRuntime.EFFECT_SWIPE_SELECT_ALL_SWEEP) {
                float sweepWidth = Math.max(48f * density, w * 0.28f);
                float sweepX = -sweepWidth + (w + sweepWidth * 2f) * ease;
                crossBeamPaint.setColor(color);
                crossBeamPaint.setAlpha(Math.round(92f * fade * effectiveBrightness));
                crossBeamRect.set(sweepX, 0f, sweepX + sweepWidth, h);
                canvas.drawRoundRect(crossBeamRect, 16f * density, 16f * density, crossBeamPaint);
            }
        }
    }

    private void drawSpacebarCursorGlow(Canvas canvas, int w, int h, float brightness) {
        float effectiveBrightness = enabled ? brightness : 0.90f;
        int color = enabled ? activePaletteColors[0] : standardAccentColor;
        float barY = cursorGlowY > 0f ? cursorGlowY : h * 0.88f;
        float barWidth = Math.min(w * 0.48f, 180f * density);
        float centerX = Math.max(barWidth * 0.5f, Math.min(w - barWidth * 0.5f, cursorGlowX));
        float pillHalfH = 14f * density;

        crossBeamPaint.setColor(color);
        crossBeamPaint.setAlpha(Math.round(125f * effectiveBrightness));
        crossBeamRect.set(centerX - barWidth * 0.5f, barY - pillHalfH, centerX + barWidth * 0.5f, barY + pillHalfH);
        canvas.drawRoundRect(crossBeamRect, 14f * density, 14f * density, crossBeamPaint);

        float thumbOffset = cursorGlowDirection * 18f * density;
        tapFillPaint.setColor(0xFFFFFFFF);
        tapFillPaint.setAlpha(Math.round(215f * effectiveBrightness));
        canvas.drawCircle(centerX + thumbOffset, barY, 4.5f * density, tapFillPaint);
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
            long elapsed = Math.max(0L, nowMs - tap.startMs);
            if (elapsed >= durationMs) {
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

    private void drawSwipeTrail(Canvas canvas, float brightness, long nowMs) {
        if (!enabled && !standardAccentSampled) {
            standardAccentColor = GboardNeoRgbRuntime.sampleStandardAccentColor(getRootView());
            standardAccentSampled = true;
        }
        long durationMs = GboardNeoRgbRuntime.swipeTrailDurationMs(speedPercent);
        float effectiveBrightness = enabled ? brightness : 0.85f;
        int cap = swipeBuffer.capacity();
        int cursor = swipeBuffer.cursor();

        GboardNeoRgbRuntime.SwipeTrailPoint prevPrev = null;
        GboardNeoRgbRuntime.SwipeTrailPoint prev = null;
        float lastX = 0f;
        float lastY = 0f;
        int headColor = enabled ? activePaletteColors[0] : standardAccentColor;
        float headLife = 0f;
        boolean hasHead = false;

        for (int step = 0; step < cap; step++) {
            GboardNeoRgbRuntime.SwipeTrailPoint curr = swipeBuffer.getAt((cursor + step) % cap);
            if (!curr.active) {
                continue;
            }
            long elapsed = Math.max(0L, nowMs - curr.timeMs);
            if (elapsed >= durationMs) {
                curr.active = false;
                continue;
            }
            if (prev == null || prev.strokeId != curr.strokeId) {
                prevPrev = null;
                prev = curr;
                continue;
            }

            float life = 1f - (elapsed / (float) durationMs);
            float fade = life * life;
            float taper = (0.22f + 0.78f * life) * curr.speedRatio;
            int color = enabled
                    ? GboardNeoRgbRuntime.interpolatePaletteColor(
                            activePaletteColors,
                            (phase + (step / (float) cap) * 0.65f) % 1f)
                    : standardAccentColor;
            int coreColor = KeyboardThemeColors.blendColors(color, 0xFFFFFFFF, 0.45f * life);

            swipePath.reset();
            if (prevPrev != null && prevPrev.strokeId == curr.strokeId) {
                float mid1X = (prevPrev.x + prev.x) * 0.5f;
                float mid1Y = (prevPrev.y + prev.y) * 0.5f;
                float mid2X = (prev.x + curr.x) * 0.5f;
                float mid2Y = (prev.y + curr.y) * 0.5f;
                swipePath.moveTo(mid1X, mid1Y);
                swipePath.quadTo(prev.x, prev.y, mid2X, mid2Y);
            } else {
                swipePath.moveTo(prev.x, prev.y);
                swipePath.lineTo(curr.x, curr.y);
            }

            // Soft outer neon/accent aura
            swipeAuraPaint.setColor(color);
            swipeAuraPaint.setStrokeWidth((14f * density) * taper);
            swipeAuraPaint.setAlpha(Math.round(44f * fade * effectiveBrightness));
            canvas.drawPath(swipePath, swipeAuraPaint);

            // Mid bloom ribbon
            swipeGlowPaint.setColor(color);
            swipeGlowPaint.setStrokeWidth((7f * density) * taper);
            swipeGlowPaint.setAlpha(Math.round(135f * fade * effectiveBrightness));
            canvas.drawPath(swipePath, swipeGlowPaint);

            // Crisp luminous core
            swipeCorePaint.setColor(coreColor);
            swipeCorePaint.setStrokeWidth((3f * density) * taper);
            swipeCorePaint.setAlpha(Math.round(235f * fade * effectiveBrightness));
            canvas.drawPath(swipePath, swipeCorePaint);

            lastX = curr.x;
            lastY = curr.y;
            headColor = coreColor;
            headLife = fade;
            hasHead = true;

            prevPrev = prev;
            prev = curr;
        }

        // Luminous fingertip spark on active stroke head
        if (hasHead && headLife > 0.1f) {
            tapFillPaint.setColor(headColor);
            tapFillPaint.setAlpha(Math.round(190f * headLife * effectiveBrightness));
            canvas.drawCircle(lastX, lastY, 4.2f * density * (0.5f + 0.5f * headLife), tapFillPaint);
        }
    }
}
