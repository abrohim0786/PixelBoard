/**
 * PixelBoard - Gboard Enhancement Mod
 *
 * Maintained and customized by Akshay Kadam (@Akshayykadam)
 * Repository: https://github.com/Akshayykadam/PixelBoard
 * Licensed under the GNU General Public License v3.0 (GPLv3)
 */
package com.akshaykadam.pixelboard.extension.keyboard;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.TextView;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Coordinates PixelBoard's Neo RGB LED overlays across Gboard's keyboard views,
 * companion voice toolbar, key preview popups, and the live settings preview.
 *
 * <p>Hooked non-destructively via {@link GboardExpressiveLookRuntime} so it operates
 * reliably even when Expressive Look or Key Bounce is disabled.</p>
 */
public final class GboardNeoRgbRuntime {
    private static final String TAG = "GboardPatches";
    static final int MAX_TAP_EVENTS = 16;
    static final int MAX_SWIPE_TRAIL_POINTS = 56;
    static final int MAX_GESTURE_EFFECTS = 8;
    static final long LONG_PRESS_DELAY_MS = 280L;
    static final long LONG_PRESS_RAMP_MS = 180L;
    static final long LONG_PRESS_FADE_MS = 320L;
    private static final long BASE_TAP_DURATION_MS = 640L;
    private static final long BASE_SWIPE_TRAIL_DURATION_MS = 480L;
    private static final long BASE_GESTURE_EFFECT_DURATION_MS = 460L;
    private static final int OVERLAY_TAG = 0x4E454F52; // "NEOR"

    private static final int[] PALETTE_NEO_RAINBOW = {
            0xFFFF1744, 0xFFFFEA00, 0xFF00E676, 0xFF00E5FF, 0xFFD500F9
    };
    private static final int[] PALETTE_CYBER_NEO = {
            0xFF00F5FF, 0xFF7B2FF7, 0xFFFF00CC, 0xFF00C2FF, 0xFF9D4EDD
    };
    private static final int[] PALETTE_HYPER_PLASMA = {
            0xFFFF2A85, 0xFFFF7A00, 0xFFFFD600, 0xFF00E5FF, 0xFF651FFF
    };
    private static final int[] PALETTE_EMERALD_MATRIX = {
            0xFF00FF66, 0xFF00E5A3, 0xFF00B8D4, 0xFF64FFDA, 0xFF1DE9B6
    };
    private static final int[] PALETTE_SOLAR_FLARE = {
            0xFFFF1744, 0xFFFF6D00, 0xFFFFD600, 0xFFFF9100, 0xFFFF3D00
    };

    private static final Map<View, WeakReference<NeoRgbOverlayView>> overlaysByHost =
            Collections.synchronizedMap(new WeakHashMap<View, WeakReference<NeoRgbOverlayView>>());
    private static final Map<View, Boolean> pressedKeyStates =
            Collections.synchronizedMap(new WeakHashMap<View, Boolean>());
    private static final int[] tmpHostLoc = new int[2];
    private static final int[] tmpKeyLoc = new int[2];
    private static final int[] tmpTouchLoc = new int[2];
    private static WeakReference<View> cachedTouchSourceRef = new WeakReference<View>(null);
    private static WeakReference<NeoRgbOverlayView> cachedTouchOverlayRef =
            new WeakReference<NeoRgbOverlayView>(null);
    private static float cachedTouchOffsetX;
    private static float cachedTouchOffsetY;

    private GboardNeoRgbRuntime() {
    }

    /**
     * Called from {@link GboardExpressiveLookRuntime#onKeyboardView(View)} before
     * any Expressive Look early returns.
     */
    public static void onKeyboardView(View view) {
        try {
            if (view == null) {
                return;
            }
            Context context = view.getContext();
            if (!GboardNeoRgbSettings.isEnabled(context)
                    && !GboardNeoRgbSettings.isSwipeTrailEnabled(context)
                    && !GboardNeoRgbSettings.isLongPressFullRgbEnabled(context)
                    && !PixelBoardGesturesRuntime.isAnyGestureOrOverlayFeatureActive(context)) {
                detachOverlayIfPresent(view);
                return;
            }
            view.post(() -> {
                if (view.isAttachedToWindow()) {
                    attachOrUpdateOverlaySafely(view);
                }
            });
        } catch (Throwable throwable) {
            Log.w(TAG, "[neo-rgb] onKeyboardView failed", throwable);
        }
    }

    /**
     * Passive touch observer hooked from {@code SoftKeyboardView.dispatchTouchEvent}.
     * Never alters event return values or intercepts touch dispatch.
     */
    public static void onKeyboardTouchEvent(View keyboardView, MotionEvent event) {
        try {
            if (keyboardView == null || event == null) {
                return;
            }
            Context context = keyboardView.getContext();
            if (!GboardNeoRgbSettings.isEnabled(context)
                    && !GboardNeoRgbSettings.isSwipeTrailEnabled(context)
                    && !GboardNeoRgbSettings.isLongPressFullRgbEnabled(context)
                    && !PixelBoardGesturesRuntime.isAnyGestureOrOverlayFeatureActive(context)) {
                return;
            }
            NeoRgbOverlayView overlay = resolveOverlayForKeyboardTouch(keyboardView, event);
            if (overlay == null) {
                return;
            }
            float offsetX = 0f;
            float offsetY = 0f;
            if (overlay.getParent() == keyboardView) {
                cachedTouchSourceRef = new WeakReference<View>(keyboardView);
                cachedTouchOverlayRef = new WeakReference<NeoRgbOverlayView>(overlay);
                cachedTouchOffsetX = 0f;
                cachedTouchOffsetY = 0f;
            } else {
                int action = event.getActionMasked();
                boolean cacheMatches = cachedTouchSourceRef.get() == keyboardView
                        && cachedTouchOverlayRef.get() == overlay;
                if (action == MotionEvent.ACTION_DOWN || !cacheMatches) {
                    if (overlay.isAttachedToWindow() && keyboardView.isAttachedToWindow()) {
                        overlay.getLocationOnScreen(tmpHostLoc);
                        keyboardView.getLocationOnScreen(tmpTouchLoc);
                        offsetX = tmpTouchLoc[0] - tmpHostLoc[0];
                        offsetY = tmpTouchLoc[1] - tmpHostLoc[1];
                    }
                    cachedTouchSourceRef = new WeakReference<View>(keyboardView);
                    cachedTouchOverlayRef = new WeakReference<NeoRgbOverlayView>(overlay);
                    cachedTouchOffsetX = offsetX;
                    cachedTouchOffsetY = offsetY;
                } else {
                    offsetX = cachedTouchOffsetX;
                    offsetY = cachedTouchOffsetY;
                }
            }
            overlay.onSwipeTouchEvent(keyboardView, event, offsetX, offsetY);
        } catch (Throwable throwable) {
            Log.w(TAG, "[neo-rgb] onKeyboardTouchEvent failed", throwable);
        }
    }

    /**
     * Called from {@link GboardExpressiveLookRuntime#onSoftKeyPressed(View, boolean)}
     * before any Expressive Look / Key Bounce early returns.
     */
    public static void onSoftKeyPressed(View key, boolean pressed) {
        try {
            if (key == null) {
                return;
            }
            if (!pressed) {
                pressedKeyStates.remove(key);
                return;
            }
            if (!key.isAttachedToWindow() || key.getVisibility() != View.VISIBLE) {
                return;
            }
            if (!GboardNeoRgbSettings.isEnabled(key.getContext())) {
                return;
            }
            if (Boolean.TRUE.equals(pressedKeyStates.get(key))) {
                return;
            }
            pressedKeyStates.put(key, Boolean.TRUE);

            NeoRgbOverlayView overlay = resolveOrSelfHealOverlay(key);
            if (overlay == null) {
                return;
            }
            int keyW = key.getWidth();
            int keyH = key.getHeight();
            if (keyW <= 0 || keyH <= 0) {
                return;
            }
            float cx;
            float cy;
            if (overlay.isAttachedToWindow()) {
                overlay.getLocationOnScreen(tmpHostLoc);
                key.getLocationOnScreen(tmpKeyLoc);
                cx = (tmpKeyLoc[0] - tmpHostLoc[0]) + (keyW * 0.5f);
                cy = (tmpKeyLoc[1] - tmpHostLoc[1]) + (keyH * 0.5f);
            } else {
                cx = key.getLeft() + (keyW * 0.5f);
                cy = key.getTop() + (keyH * 0.5f);
            }
            overlay.triggerTap(cx, cy, keyW, keyH);
        } catch (Throwable throwable) {
            Log.w(TAG, "[neo-rgb] onSoftKeyPressed failed", throwable);
        }
    }

    /**
     * Applies synchronized Neo RGB edge glow to the floating companion voice widget.
     */
    public static void onCompanionWidget(View widget) {
        try {
            if (widget == null || !GboardNeoRgbSettings.isEnabled(widget.getContext())) {
                return;
            }
            applyEdgeAccentDrawable(widget, 20f);
        } catch (Throwable throwable) {
            Log.w(TAG, "[neo-rgb] onCompanionWidget failed", throwable);
        }
    }

    /**
     * Tints key preview popup border with the live synchronized Neo RGB accent color.
     */
    public static void onPopupView(View popup) {
        try {
            if (popup == null || !GboardNeoRgbSettings.isEnabled(popup.getContext())) {
                return;
            }
            applyEdgeAccentDrawable(popup, 14f);
        } catch (Throwable throwable) {
            Log.w(TAG, "[neo-rgb] onPopupView failed", throwable);
        }
    }

    /**
     * Registers a standalone settings preview overlay so live slider/mode/palette changes
     * update immediately without waiting for a keyboard window layout pass.
     */
    public static void registerOverlay(View host, NeoRgbOverlayView overlay) {
        if (host == null || overlay == null) {
            return;
        }
        overlaysByHost.put(host, new WeakReference<NeoRgbOverlayView>(overlay));
    }

    /**
     * Pushes newly saved Neo RGB settings to all currently attached overlays.
     */
    public static void refreshAttachedOverlays() {
        try {
            List<NeoRgbOverlayView> active = new ArrayList<NeoRgbOverlayView>();
            synchronized (overlaysByHost) {
                for (WeakReference<NeoRgbOverlayView> ref : overlaysByHost.values()) {
                    NeoRgbOverlayView view = ref == null ? null : ref.get();
                    if (view != null) {
                        active.add(view);
                    }
                }
            }
            for (NeoRgbOverlayView view : active) {
                view.post(view::reloadConfigurationFromPreferences);
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * Recomputes "Words above the letters" overlay pills on all currently active overlays.
     */
    public static void refreshWordOverlaysOnActiveViews() {
        try {
            if (overlaysByHost.isEmpty()) {
                return;
            }
            List<NeoRgbOverlayView> active = new ArrayList<NeoRgbOverlayView>();
            synchronized (overlaysByHost) {
                for (WeakReference<NeoRgbOverlayView> ref : overlaysByHost.values()) {
                    NeoRgbOverlayView view = ref == null ? null : ref.get();
                    if (view != null) {
                        active.add(view);
                    }
                }
            }
            for (NeoRgbOverlayView view : active) {
                if (PixelBoardGesturesRuntime.shouldRefreshWordOverlays(view.getContext())) {
                    view.scheduleWordOverlayRefresh();
                }
            }
        } catch (Throwable ignored) {
        }
    }

    public static void triggerSwipeUpLiftArc(
            float startX, float startY, float targetX, float targetY) {
        try {
            synchronized (overlaysByHost) {
                for (WeakReference<NeoRgbOverlayView> ref : overlaysByHost.values()) {
                    NeoRgbOverlayView view = ref == null ? null : ref.get();
                    if (view != null && view.isAttachedToWindow()) {
                        view.triggerSwipeUpLiftArc(startX, startY, targetX, targetY);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    public static void triggerSwipeDeleteWave(float startX, float endX, float y) {
        try {
            synchronized (overlaysByHost) {
                for (WeakReference<NeoRgbOverlayView> ref : overlaysByHost.values()) {
                    NeoRgbOverlayView view = ref == null ? null : ref.get();
                    if (view != null && view.isAttachedToWindow()) {
                        view.triggerSwipeDeleteWave(startX, endX, y);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    public static void triggerSelectAllSweep() {
        try {
            synchronized (overlaysByHost) {
                for (WeakReference<NeoRgbOverlayView> ref : overlaysByHost.values()) {
                    NeoRgbOverlayView view = ref == null ? null : ref.get();
                    if (view != null && view.isAttachedToWindow()) {
                        view.triggerSelectAllSweep();
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * Strict validation for containers eligible to host {@link NeoRgbOverlayView}:
     * rejects {@link LinearLayout}, {@code android.R.id.content}, window/decor classes,
     * zero-height views, and oversized containers exceeding 65% of display height.
     */
    public static boolean isValidKeyboardOverlayHost(ViewGroup group) {
        if (group == null) {
            return false;
        }
        if (group instanceof LinearLayout) {
            return false;
        }
        if (group.getId() == android.R.id.content) {
            return false;
        }
        String className = group.getClass().getName();
        String simpleName = group.getClass().getSimpleName();
        if (className.contains("DecorView")
                || className.contains("InputMethod")
                || className.contains("Window")
                || className.contains("ActionBarOverlay")) {
            return false;
        }
        boolean overlayCapable = (group instanceof FrameLayout)
                || (group instanceof RelativeLayout)
                || "SoftKeyboardView".equals(simpleName)
                || className.endsWith(".SoftKeyboardView");
        if (!overlayCapable) {
            return false;
        }
        int height = group.getHeight();
        if (height <= 0) {
            return false;
        }
        Context context = group.getContext();
        if (context == null
                || context.getResources() == null
                || context.getResources().getDisplayMetrics() == null) {
            return false;
        }
        int displayHeight = context.getResources().getDisplayMetrics().heightPixels;
        if (displayHeight > 0 && height > (displayHeight * 0.65f)) {
            return false;
        }
        return true;
    }

    static boolean hasKeyboardDimensions(ViewGroup group) {
        if (group == null) {
            return false;
        }
        Context context = group.getContext();
        if (context == null
                || context.getResources() == null
                || context.getResources().getDisplayMetrics() == null) {
            return false;
        }
        DisplayMetrics dm = context.getResources().getDisplayMetrics();
        float density = Math.max(1f, dm.density);
        int h = group.getHeight();
        int w = group.getWidth();
        float minHeightPx = 80f * density;
        float maxHeightPx = dm.heightPixels > 0 ? (dm.heightPixels * 0.65f) : Float.MAX_VALUE;
        float minWidthPx = dm.widthPixels > 0 ? (dm.widthPixels * 0.5f) : 0f;
        return h >= minHeightPx && h <= maxHeightPx && w >= minWidthPx;
    }

    private static void detachInvalidOverlay(ViewGroup host) {
        if (host == null) {
            return;
        }
        NeoRgbOverlayView existing = findExistingOverlay(host);
        if (existing != null) {
            existing.clearTaps();
            existing.setVisibility(View.GONE);
            host.removeView(existing);
        }
        overlaysByHost.remove(host);
    }

    private static ViewGroup.LayoutParams createOverlayLayoutParams(ViewGroup host) {
        if (host instanceof FrameLayout) {
            return new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT);
        }
        if (host instanceof RelativeLayout) {
            return new RelativeLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT);
        }
        return new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT);
    }

    private static void attachOrUpdateOverlaySafely(View view) {
        try {
            if (view == null) {
                return;
            }
            if (view instanceof ViewGroup && !isValidKeyboardOverlayHost((ViewGroup) view)) {
                detachInvalidOverlay((ViewGroup) view);
            }
            ViewGroup host = findKeyboardContainerHost(view);
            if (host == null || !isValidKeyboardOverlayHost(host)) {
                return;
            }
            NeoRgbOverlayView overlay = findExistingOverlay(host);
            if (overlay == null) {
                overlay = new NeoRgbOverlayView(host.getContext());
                overlay.setId(OVERLAY_TAG);
                host.addView(overlay, createOverlayLayoutParams(host));
            } else {
                overlay.reloadConfigurationFromPreferences();
            }
            overlaysByHost.put(host, new WeakReference<NeoRgbOverlayView>(overlay));
            if (PixelBoardGesturesRuntime.shouldRefreshWordOverlays(host.getContext())) {
                overlay.scheduleWordOverlayRefresh();
            }
        } catch (Throwable throwable) {
            Log.w(TAG, "[neo-rgb] attachOrUpdateOverlaySafely failed", throwable);
        }
    }

    static NeoRgbOverlayView resolveOrSelfHealOverlay(View key) {
        if (key == null) {
            return null;
        }
        // Stop at the FIRST (lowest) ancestor passing strict host and keyboard dimension checks.
        ViewParent parent = key.getParent();
        while (parent instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) parent;
            if (!isValidKeyboardOverlayHost(group)) {
                detachInvalidOverlay(group);
                parent = group.getParent();
                continue;
            }
            if (!hasKeyboardDimensions(group)) {
                parent = group.getParent();
                continue;
            }
            WeakReference<NeoRgbOverlayView> ref = overlaysByHost.get(group);
            NeoRgbOverlayView tracked = ref == null ? null : ref.get();
            if (tracked != null && tracked.getParent() == group) {
                return tracked;
            }
            NeoRgbOverlayView childOverlay = findExistingOverlay(group);
            if (childOverlay != null) {
                overlaysByHost.put(group, new WeakReference<NeoRgbOverlayView>(childOverlay));
                return childOverlay;
            }
            attachOrUpdateOverlaySafely(group);
            WeakReference<NeoRgbOverlayView> createdRef = overlaysByHost.get(group);
            return createdRef != null ? createdRef.get() : findExistingOverlay(group);
        }
        return null;
    }

    private static NeoRgbOverlayView resolveOverlayForKeyboardTouch(View keyboardView, MotionEvent event) {
        if (!(keyboardView instanceof ViewGroup)) {
            return null;
        }
        ViewGroup candidateGroup = (ViewGroup) keyboardView;
        WeakReference<NeoRgbOverlayView> ref = overlaysByHost.get(candidateGroup);
        NeoRgbOverlayView tracked = ref == null ? null : ref.get();
        if (tracked != null) {
            ViewParent p = tracked.getParent();
            if (p instanceof ViewGroup && !isValidKeyboardOverlayHost((ViewGroup) p)) {
                detachInvalidOverlay((ViewGroup) p);
                tracked = null;
            } else if (tracked.isAttachedToWindow()) {
                return tracked;
            }
        }
        ViewGroup validHost = findKeyboardContainerHost(candidateGroup);
        if (validHost == null || !isValidKeyboardOverlayHost(validHost)) {
            if (!isValidKeyboardOverlayHost(candidateGroup)) {
                detachInvalidOverlay(candidateGroup);
            }
            return null;
        }
        NeoRgbOverlayView existing = findExistingOverlay(validHost);
        if (existing != null && existing.isAttachedToWindow()) {
            overlaysByHost.put(validHost, new WeakReference<NeoRgbOverlayView>(existing));
            return existing;
        }
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
            if (validHost.isAttachedToWindow()) {
                attachOrUpdateOverlaySafely(validHost);
                WeakReference<NeoRgbOverlayView> createdRef = overlaysByHost.get(validHost);
                return createdRef == null ? findExistingOverlay(validHost) : createdRef.get();
            }
        }
        return null;
    }

    /**
     * Samples the active keyboard theme accent color (IME action pill or luminance-adaptive
     * fallback) once on attach/reload so standard themes get a cohesive swipe trail with zero
     * per-frame sampling cost.
     */
    public static int sampleStandardAccentColor(View root) {
        try {
            if (root == null) {
                return 0xFF00E5FF;
            }
            int keyboardBg = KeyboardThemeColors.extractKeyboardBackgroundColor(root);
            View actionKey = findShownViewByEntryName(root, "key_pos_ime_action");
            if (actionKey != null) {
                int fill = KeyboardThemeColors.extractKeyFillColor(actionKey, keyboardBg);
                if (fill != 0 && (keyboardBg == 0
                        || KeyboardThemeColors.colorDistance(fill, keyboardBg) >= 24)) {
                    return fill | 0xFF000000;
                }
            }
            if (keyboardBg != 0 && !KeyboardThemeColors.isDark(keyboardBg)) {
                return 0xFF1A73E8;
            }
        } catch (Throwable ignored) {
        }
        return 0xFF00E5FF;
    }

    static boolean isDarkTheme(View root) {
        try {
            if (root == null) {
                return true;
            }
            int keyboardBg = KeyboardThemeColors.extractKeyboardBackgroundColor(root);
            return keyboardBg == 0 || KeyboardThemeColors.isDark(keyboardBg);
        } catch (Throwable ignored) {
            return true;
        }
    }

    static final class TouchZoneInfo {
        final PixelBoardGesturesRuntime.GestureOrigin origin;
        final View hitView;

        TouchZoneInfo(PixelBoardGesturesRuntime.GestureOrigin origin, View hitView) {
            this.origin = origin;
            this.hitView = hitView;
        }
    }

    private static final class RawSlot {
        final String label;
        final float centerX;
        final float centerY;
        final float topY;

        RawSlot(String label, float centerX, float centerY, float topY) {
            this.label = label;
            this.centerX = centerX;
            this.centerY = centerY;
            this.topY = topY;
        }
    }

    static TouchZoneInfo resolveTouchZone(
            View hostHint, NeoRgbOverlayView overlay, float overlayX, float overlayY) {
        if (overlay == null) {
            return null;
        }
        ViewGroup root = resolveKeyboardRoot(hostHint, overlay);
        if (root == null) {
            return new TouchZoneInfo(PixelBoardGesturesRuntime.GestureOrigin.KEY, null);
        }
        float targetX = overlayX;
        float targetY = overlayY;
        boolean useScreenCoords = overlay.isAttachedToWindow();
        if (useScreenCoords) {
            overlay.getLocationOnScreen(tmpHostLoc);
            targetX = tmpHostLoc[0] + overlayX;
            targetY = tmpHostLoc[1] + overlayY;
        }

        View hitLeaf = findDeepestHitView(root, targetX, targetY, useScreenCoords, overlay);
        PixelBoardGesturesRuntime.GestureOrigin origin =
                classifyOriginFromHierarchy(hitLeaf, root, overlay, overlayX, overlayY);
        return new TouchZoneInfo(origin, hitLeaf);
    }

    private static final String[][] QWERTY_FALLBACK_ROWS = new String[][] {
            { "q", "w", "e", "r", "t", "y", "u", "i", "o", "p" },
            { "a", "s", "d", "f", "g", "h", "j", "k", "l" },
            { "z", "x", "c", "v", "b", "n", "m" }
    };

    /**
     * Computes a clean 3-row QWERTY slot grid covering {@code (overlayW, overlayH)} so
     * "Words above the letters" always renders accurately above letter keys even when
     * obfuscated Gboard view hierarchies yield fewer than 18 detectable key views.
     */
    static List<PixelBoardKeyWordOverlay.KeySlot> buildFallbackQwertySlots(int overlayW, int overlayH) {
        if (overlayW <= 0 || overlayH <= 0) {
            return Collections.emptyList();
        }
        List<PixelBoardKeyWordOverlay.KeySlot> slots = new ArrayList<PixelBoardKeyWordOverlay.KeySlot>(26);
        float keyStepX = overlayW / 10f;
        float[] rowTopFractions = new float[] { 0.04f, 0.28f, 0.52f };
        float[] rowIndentKeys = new float[] { 0.5f, 1.0f, 2.0f };
        for (int r = 0; r < QWERTY_FALLBACK_ROWS.length; r++) {
            String[] row = QWERTY_FALLBACK_ROWS[r];
            float topY = overlayH * rowTopFractions[r];
            for (int c = 0; c < row.length; c++) {
                float cx = (c + rowIndentKeys[r]) * keyStepX;
                slots.add(new PixelBoardKeyWordOverlay.KeySlot(row[c], r, c, cx, topY));
            }
        }
        return slots;
    }

    /**
     * Scans visible TextViews just above an active keyboard overlay to recover live Gboard
     * candidate strip words when candidate reordering hooks are bypassed.
     */
    public static List<String> scanTopStripCandidates() {
        try {
            NeoRgbOverlayView anchor = null;
            synchronized (overlaysByHost) {
                for (WeakReference<NeoRgbOverlayView> ref : overlaysByHost.values()) {
                    NeoRgbOverlayView candidate = ref == null ? null : ref.get();
                    if (candidate != null && candidate.isAttachedToWindow() && candidate.getHeight() > 0) {
                        anchor = candidate;
                        break;
                    }
                }
            }
            if (anchor == null) {
                return Collections.emptyList();
            }
            View root = anchor.getRootView();
            if (!(root instanceof ViewGroup)) {
                return Collections.emptyList();
            }
            anchor.getLocationOnScreen(tmpHostLoc);
            int kbTop = tmpHostLoc[1];
            int kbLeft = tmpHostLoc[0];
            int kbRight = kbLeft + anchor.getWidth();
            float density = Math.max(1f, anchor.getResources().getDisplayMetrics().density);
            int stripTop = kbTop - Math.round(72f * density);
            List<RawSlot> found = new ArrayList<RawSlot>(6);
            collectStripCandidateTextViews((ViewGroup) root, anchor, stripTop, kbTop, kbLeft, kbRight, found);
            if (found.isEmpty()) {
                return Collections.emptyList();
            }
            Collections.sort(found, new Comparator<RawSlot>() {
                @Override
                public int compare(RawSlot a, RawSlot b) {
                    return Float.compare(a.centerX, b.centerX);
                }
            });
            List<String> out = new ArrayList<String>(found.size());
            for (int i = 0; i < found.size(); i++) {
                String word = found.get(i).label;
                if (word != null && !word.isEmpty() && !out.contains(word)) {
                    out.add(word);
                }
            }
            return out;
        } catch (Throwable ignored) {
            return Collections.emptyList();
        }
    }

    private static void collectStripCandidateTextViews(
            ViewGroup group, View exclude,
            int stripTop, int kbTop, int kbLeft, int kbRight,
            List<RawSlot> out) {
        for (int i = 0; i < group.getChildCount(); i++) {
            if (out.size() >= 6) {
                return;
            }
            View child = group.getChildAt(i);
            if (child == null || child == exclude || child.getVisibility() != View.VISIBLE) {
                continue;
            }
            int cw = child.getWidth();
            int ch = child.getHeight();
            if (cw <= 0 || ch <= 0) {
                continue;
            }
            if (child instanceof TextView) {
                child.getLocationOnScreen(tmpKeyLoc);
                int top = tmpKeyLoc[1];
                int bottom = top + ch;
                int left = tmpKeyLoc[0];
                float cx = left + cw * 0.5f;
                if (bottom > stripTop && top < kbTop && cx >= kbLeft && cx <= kbRight) {
                    CharSequence text = ((TextView) child).getText();
                    if (text != null) {
                        String trimmed = text.toString().trim();
                        if (trimmed.length() >= 2 && trimmed.length() <= 24 && trimmed.indexOf(' ') < 0) {
                            out.add(new RawSlot(trimmed, cx, top + ch * 0.5f, top));
                        }
                    }
                }
            } else if (child instanceof ViewGroup) {
                collectStripCandidateTextViews(
                        (ViewGroup) child, exclude, stripTop, kbTop, kbLeft, kbRight, out);
            }
        }
    }

    static List<PixelBoardKeyWordOverlay.KeySlot> collectLetterKeySlots(
            View hostHint, NeoRgbOverlayView overlay) {
        if (overlay == null) {
            return Collections.emptyList();
        }
        int overlayW = overlay.getWidth();
        int overlayH = overlay.getHeight();
        if (overlayW <= 0 || overlayH <= 0) {
            return Collections.emptyList();
        }
        ViewGroup root = resolveKeyboardRoot(hostHint, overlay);
        if (root == null || !overlay.isAttachedToWindow()) {
            return buildFallbackQwertySlots(overlayW, overlayH);
        }
        overlay.getLocationOnScreen(tmpHostLoc);
        List<RawSlot> rawSlots = new ArrayList<RawSlot>(32);
        collectRawLetterSlots(root, overlay, tmpHostLoc[0], tmpHostLoc[1], overlayW, overlayH, rawSlots);
        if (rawSlots.size() < 18) {
            return buildFallbackQwertySlots(overlayW, overlayH);
        }

        Collections.sort(rawSlots, new Comparator<RawSlot>() {
            @Override
            public int compare(RawSlot a, RawSlot b) {
                return Float.compare(a.centerY, b.centerY);
            }
        });

        float density = Math.max(1f, overlay.getResources().getDisplayMetrics().density);
        float rowTolerancePx = 14f * density;
        List<List<RawSlot>> rows = new ArrayList<List<RawSlot>>(6);
        List<RawSlot> currentRow = new ArrayList<RawSlot>();
        float anchorY = rawSlots.get(0).centerY;
        for (int i = 0; i < rawSlots.size(); i++) {
            RawSlot slot = rawSlots.get(i);
            if (!currentRow.isEmpty() && Math.abs(slot.centerY - anchorY) > rowTolerancePx) {
                rows.add(currentRow);
                currentRow = new ArrayList<RawSlot>();
                anchorY = slot.centerY;
            }
            currentRow.add(slot);
        }
        if (!currentRow.isEmpty()) {
            rows.add(currentRow);
        }

        List<PixelBoardKeyWordOverlay.KeySlot> result =
                new ArrayList<PixelBoardKeyWordOverlay.KeySlot>(rawSlots.size());
        for (int r = 0; r < rows.size(); r++) {
            List<RawSlot> rowSlots = rows.get(r);
            Collections.sort(rowSlots, new Comparator<RawSlot>() {
                @Override
                public int compare(RawSlot a, RawSlot b) {
                    return Float.compare(a.centerX, b.centerX);
                }
            });
            for (int c = 0; c < rowSlots.size(); c++) {
                RawSlot raw = rowSlots.get(c);
                result.add(new PixelBoardKeyWordOverlay.KeySlot(
                        raw.label, r, c, raw.centerX, raw.topY));
            }
        }
        return result;
    }

    private static ViewGroup resolveKeyboardRoot(View hostHint, NeoRgbOverlayView overlay) {
        if (hostHint instanceof ViewGroup) {
            return (ViewGroup) hostHint;
        }
        if (overlay != null && overlay.getParent() instanceof ViewGroup) {
            return (ViewGroup) overlay.getParent();
        }
        return null;
    }

    private static View findDeepestHitView(
            ViewGroup parent, float targetX, float targetY, boolean useScreen, View exclude) {
        for (int i = parent.getChildCount() - 1; i >= 0; i--) {
            View child = parent.getChildAt(i);
            if (child == null || child == exclude || child.getVisibility() != View.VISIBLE) {
                continue;
            }
            int cw = child.getWidth();
            int ch = child.getHeight();
            if (cw <= 0 || ch <= 0) {
                continue;
            }
            float left;
            float top;
            if (useScreen) {
                child.getLocationOnScreen(tmpKeyLoc);
                left = tmpKeyLoc[0];
                top = tmpKeyLoc[1];
            } else {
                left = child.getLeft();
                top = child.getTop();
            }
            if (targetX >= left && targetX <= left + cw && targetY >= top && targetY <= top + ch) {
                if (child instanceof ViewGroup) {
                    View deeper = findDeepestHitView(
                            (ViewGroup) child,
                            useScreen ? targetX : (targetX - left),
                            useScreen ? targetY : (targetY - top),
                            useScreen,
                            exclude);
                    if (deeper != null) {
                        return deeper;
                    }
                }
                return child;
            }
        }
        return null;
    }

    private static PixelBoardGesturesRuntime.GestureOrigin classifyOriginFromHierarchy(
            View hitView, ViewGroup root, NeoRgbOverlayView overlay, float overlayX, float overlayY) {
        boolean singleLetterKey = false;
        View cur = hitView;
        int steps = 0;
        while (cur != null && cur != root && steps < 8) {
            String entry = safeEntryName(cur);
            if (entry != null) {
                String lowerEntry = entry.toLowerCase(Locale.US);
                if (lowerEntry.contains("space")) {
                    return PixelBoardGesturesRuntime.GestureOrigin.SPACE;
                }
                if (lowerEntry.contains("del") || lowerEntry.contains("backspace")) {
                    return PixelBoardGesturesRuntime.GestureOrigin.BACKSPACE;
                }
            }
            CharSequence desc = cur.getContentDescription();
            if (desc != null && desc.length() > 0) {
                String lowerDesc = desc.toString().toLowerCase(Locale.US);
                if (lowerDesc.equals("space") || lowerDesc.contains("space key")) {
                    return PixelBoardGesturesRuntime.GestureOrigin.SPACE;
                }
                if (lowerDesc.equals("delete") || lowerDesc.equals("backspace")) {
                    return PixelBoardGesturesRuntime.GestureOrigin.BACKSPACE;
                }
                if (extractSingleAsciiLetter(desc) != null) {
                    singleLetterKey = true;
                }
            }
            if (cur instanceof TextView && extractSingleAsciiLetter(((TextView) cur).getText()) != null) {
                singleLetterKey = true;
            }
            ViewParent p = cur.getParent();
            cur = p instanceof View ? (View) p : null;
            steps++;
        }

        if (!singleLetterKey && overlay != null) {
            int w = overlay.getWidth();
            int h = overlay.getHeight();
            if (w > 0 && h > 0) {
                if (overlayY >= h * 0.74f && overlayX >= w * 0.24f && overlayX <= w * 0.76f) {
                    return PixelBoardGesturesRuntime.GestureOrigin.SPACE;
                }
                if (overlayY >= h * 0.48f && overlayY < h * 0.76f && overlayX >= w * 0.87f) {
                    return PixelBoardGesturesRuntime.GestureOrigin.BACKSPACE;
                }
            }
        }
        return PixelBoardGesturesRuntime.GestureOrigin.KEY;
    }

    private static String safeEntryName(View view) {
        if (view == null) {
            return null;
        }
        int id = view.getId();
        if (id == View.NO_ID || (id >>> 24) == 0x01) {
            return null;
        }
        try {
            return view.getResources().getResourceEntryName(id);
        } catch (Resources.NotFoundException ignored) {
            return null;
        }
    }

    private static void collectRawLetterSlots(
            View view, NeoRgbOverlayView exclude,
            int overlayScreenX, int overlayScreenY,
            int overlayW, int overlayH,
            List<RawSlot> outSlots) {
        if (view == null || view == exclude || view.getVisibility() != View.VISIBLE) {
            return;
        }
        int w = view.getWidth();
        int h = view.getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        // Match ANY visible key-sized view inside keyboard bounds regardless of obfuscated class name.
        boolean keySized = w >= overlayW * 0.05f && w <= overlayW * 0.16f
                && h >= overlayH * 0.12f && h <= overlayH * 0.34f;
        if (keySized) {
            String letter = findPrimaryLetterLabel(view);
            if (letter != null) {
                view.getLocationOnScreen(tmpKeyLoc);
                float cx = (tmpKeyLoc[0] - overlayScreenX) + w * 0.5f;
                float top = (tmpKeyLoc[1] - overlayScreenY);
                float cy = top + h * 0.5f;
                if (cx >= 0f && cx <= overlayW && cy >= 0f && cy <= overlayH) {
                    boolean alreadySeen = false;
                    for (int i = 0; i < outSlots.size(); i++) {
                        if (letter.equals(outSlots.get(i).label)) {
                            alreadySeen = true;
                            break;
                        }
                    }
                    if (!alreadySeen) {
                        outSlots.add(new RawSlot(letter, cx, cy, top));
                    }
                }
                return;
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                collectRawLetterSlots(
                        group.getChildAt(i), exclude,
                        overlayScreenX, overlayScreenY, overlayW, overlayH, outSlots);
            }
        }
    }

    private static String findPrimaryLetterLabel(View root) {
        if (root instanceof TextView) {
            return extractSingleAsciiLetter(((TextView) root).getText());
        }
        String bestLetter = null;
        float bestSize = -1f;
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = group.getChildAt(i);
                if (child == null || child.getVisibility() != View.VISIBLE) {
                    continue;
                }
                if (child instanceof TextView) {
                    TextView tv = (TextView) child;
                    String letter = extractSingleAsciiLetter(tv.getText());
                    if (letter != null && tv.getTextSize() > bestSize) {
                        bestSize = tv.getTextSize();
                        bestLetter = letter;
                    }
                } else {
                    String nested = findPrimaryLetterLabel(child);
                    if (nested != null && bestLetter == null) {
                        bestLetter = nested;
                    }
                }
            }
        }
        if (bestLetter != null) {
            return bestLetter;
        }
        return extractSingleAsciiLetter(root.getContentDescription());
    }

    private static String extractSingleAsciiLetter(CharSequence cs) {
        if (cs == null) {
            return null;
        }
        String trimmed = cs.toString().trim();
        if (trimmed.length() != 1) {
            return null;
        }
        char c = trimmed.charAt(0);
        if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')) {
            return String.valueOf(Character.toLowerCase(c));
        }
        return null;
    }

    private static View findShownViewByEntryName(View view, String entryName) {
        if (view == null || view.getVisibility() != View.VISIBLE) {
            return null;
        }
        int id = view.getId();
        if (id != View.NO_ID && (id >>> 24) != 0x01) {
            try {
                if (entryName.equals(view.getResources().getResourceEntryName(id))) {
                    return view;
                }
            } catch (Resources.NotFoundException ignored) {
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = group.getChildCount() - 1; i >= 0; i--) {
                View found = findShownViewByEntryName(group.getChildAt(i), entryName);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    static ViewGroup findKeyboardContainerHost(View candidate) {
        if (!(candidate instanceof ViewGroup)) {
            return null;
        }
        ViewGroup group = (ViewGroup) candidate;
        if (isValidKeyboardOverlayHost(group)) {
            return group;
        }
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child instanceof ViewGroup
                    && child.getVisibility() == View.VISIBLE
                    && child.getClass().getName().endsWith(".SoftKeyboardView")
                    && isValidKeyboardOverlayHost((ViewGroup) child)) {
                return (ViewGroup) child;
            }
        }
        return null;
    }

    private static NeoRgbOverlayView findExistingOverlay(ViewGroup container) {
        for (int i = container.getChildCount() - 1; i >= 0; i--) {
            View child = container.getChildAt(i);
            if (child instanceof NeoRgbOverlayView) {
                return (NeoRgbOverlayView) child;
            }
        }
        return null;
    }

    private static void detachOverlayIfPresent(View view) {
        if (view instanceof ViewGroup && !isValidKeyboardOverlayHost((ViewGroup) view)) {
            detachInvalidOverlay((ViewGroup) view);
        }
        ViewGroup host = findKeyboardContainerHost(view);
        if (host == null) {
            return;
        }
        NeoRgbOverlayView overlay = findExistingOverlay(host);
        if (overlay != null) {
            overlay.reloadConfigurationFromPreferences();
        }
    }

    private static void applyEdgeAccentDrawable(View target, float radiusDp) {
        if (target == null) {
            return;
        }
        Drawable bg = target.getBackground();
        if (bg instanceof NeoRgbAccentEdgeDrawable) {
            ((NeoRgbAccentEdgeDrawable) bg).refreshFromContext(target.getContext());
            return;
        }
        target.setBackground(new NeoRgbAccentEdgeDrawable(bg, target.getContext(), radiusDp));
    }

    /**
     * Wraps a target view's stock background with a subtle synchronized Neo RGB border
     * while implementing {@link KeyboardThemeColors.ModOwnedDrawable} so theme sampling skips it.
     */
    static final class NeoRgbAccentEdgeDrawable extends Drawable
            implements KeyboardThemeColors.ModOwnedDrawable {
        private final Drawable delegate;
        private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final float radiusPx;

        NeoRgbAccentEdgeDrawable(Drawable delegate, Context context, float radiusDp) {
            this.delegate = delegate;
            float density = context == null
                    ? 1f
                    : Math.max(1f, context.getResources().getDisplayMetrics().density);
            this.radiusPx = radiusDp * density;
            borderPaint.setStyle(Paint.Style.STROKE);
            borderPaint.setStrokeWidth(1.8f * density);
            refreshFromContext(context);
        }

        void refreshFromContext(Context context) {
            if (context == null) {
                return;
            }
            int[] stops = new int[5];
            int single = GboardNeoRgbSettings.parseColorSafe(
                    GboardNeoRgbSettings.getSingleColor(context), 0xFF00E5FF);
            fillPaletteStops(GboardNeoRgbSettings.getPalette(context), single, stops);
            int brightness = GboardNeoRgbSettings.getBrightnessPercent(context);
            int baseColor = stops[0];
            int alpha = Math.round(190f * (brightness / 100f));
            borderPaint.setColor((baseColor & 0x00FFFFFF) | ((alpha & 0xFF) << 24));
            invalidateSelf();
        }

        @Override
        public void draw(Canvas canvas) {
            if (delegate != null) {
                delegate.setBounds(getBounds());
                delegate.draw(canvas);
            }
            Rect bounds = getBounds();
            if (bounds.isEmpty()) {
                return;
            }
            rect.set(bounds);
            float inset = borderPaint.getStrokeWidth() * 0.5f;
            rect.inset(inset, inset);
            canvas.drawRoundRect(rect, radiusPx, radiusPx, borderPaint);
        }

        @Override
        public void setAlpha(int alpha) {
            if (delegate != null) {
                delegate.setAlpha(alpha);
            }
            borderPaint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            if (delegate != null) {
                delegate.setColorFilter(colorFilter);
            }
            borderPaint.setColorFilter(colorFilter);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    // ---- Pure JVM-testable animation & palette math ------------------------

    public static float computeSpeedMultiplier(int speedPercent) {
        return GboardNeoRgbSettings.clampSpeedPercent(speedPercent) / 100f;
    }

    public static long tapDurationMs(int speedPercent) {
        float mult = computeSpeedMultiplier(speedPercent);
        return Math.max(200L, Math.min(1800L, Math.round(BASE_TAP_DURATION_MS / Math.max(0.25f, mult))));
    }

    public static long swipeTrailDurationMs(int speedPercent) {
        float mult = computeSpeedMultiplier(speedPercent);
        return Math.max(180L, Math.min(1300L, Math.round(BASE_SWIPE_TRAIL_DURATION_MS / Math.max(0.25f, mult))));
    }

    public static long gestureEffectDurationMs(int speedPercent) {
        float mult = computeSpeedMultiplier(speedPercent);
        return Math.max(220L, Math.min(900L, Math.round(BASE_GESTURE_EFFECT_DURATION_MS / Math.max(0.25f, mult))));
    }

    /**
     * Computes normalized Full-System RGB LED Overdrive intensity [0..1] for stationary long-press:
     * - Returns 0 until held &ge; {@link #LONG_PRESS_DELAY_MS} (280ms).
     * - Ramps smoothly to 1 over {@link #LONG_PRESS_RAMP_MS}.
     * - Fades smoothly back to 0 over {@link #LONG_PRESS_FADE_MS} once released.
     */
    public static float computeLongPressOverdriveIntensity(
            boolean enabled,
            boolean holdActive,
            long holdElapsedMs,
            long releaseElapsedMs) {
        if (!enabled) {
            return 0f;
        }
        if (holdActive) {
            if (holdElapsedMs < LONG_PRESS_DELAY_MS) {
                return 0f;
            }
            float ramp = (holdElapsedMs - LONG_PRESS_DELAY_MS) / (float) LONG_PRESS_RAMP_MS;
            return Math.max(0f, Math.min(1f, ramp));
        }
        if (releaseElapsedMs >= 0L && releaseElapsedMs < LONG_PRESS_FADE_MS) {
            float remaining = 1f - (releaseElapsedMs / (float) LONG_PRESS_FADE_MS);
            return Math.max(0f, Math.min(1f, remaining * remaining));
        }
        return 0f;
    }

    public static boolean shouldPauseAnimations(
            boolean batterySaverActiveAndRespectEnabled,
            boolean motionEnabled) {
        return batterySaverActiveAndRespectEnabled || !motionEnabled;
    }

    public static void fillPaletteStops(String paletteId, int singleNeonColor, int[] outStops) {
        if (outStops == null || outStops.length < 5) {
            return;
        }
        if (GboardNeoRgbSettings.PALETTE_SINGLE_NEON.equals(paletteId)) {
            int opaqueSingle = singleNeonColor | 0xFF000000;
            int bright = KeyboardThemeColors.blendColors(opaqueSingle, Color.WHITE, 0.25f);
            int deep = KeyboardThemeColors.blendColors(opaqueSingle, 0xFF050A18, 0.30f);
            outStops[0] = opaqueSingle;
            outStops[1] = bright;
            outStops[2] = opaqueSingle;
            outStops[3] = deep;
            outStops[4] = bright;
            return;
        }
        int[] src;
        if (GboardNeoRgbSettings.PALETTE_CYBER_NEO.equals(paletteId)) {
            src = PALETTE_CYBER_NEO;
        } else if (GboardNeoRgbSettings.PALETTE_HYPER_PLASMA.equals(paletteId)) {
            src = PALETTE_HYPER_PLASMA;
        } else if (GboardNeoRgbSettings.PALETTE_EMERALD_MATRIX.equals(paletteId)) {
            src = PALETTE_EMERALD_MATRIX;
        } else if (GboardNeoRgbSettings.PALETTE_SOLAR_FLARE.equals(paletteId)) {
            src = PALETTE_SOLAR_FLARE;
        } else {
            src = PALETTE_NEO_RAINBOW;
        }
        System.arraycopy(src, 0, outStops, 0, 5);
    }

    public static int interpolatePaletteColor(int[] stops, float t) {
        if (stops == null || stops.length == 0) {
            return 0xFF00E5FF;
        }
        if (stops.length == 1) {
            return stops[0];
        }
        float wrapped = t % 1f;
        if (wrapped < 0f) {
            wrapped += 1f;
        }
        float scaled = wrapped * stops.length;
        int idx0 = ((int) Math.floor(scaled)) % stops.length;
        int idx1 = (idx0 + 1) % stops.length;
        float frac = scaled - (float) Math.floor(scaled);
        return KeyboardThemeColors.blendColors(stops[idx0], stops[idx1], frac);
    }

    /**
     * Pre-allocated fixed-capacity ring buffer for zero-GC reactive tap waves.
     */
    public static final class TapEvent {
        public boolean active;
        public float centerX;
        public float centerY;
        public float keyWidth;
        public float keyHeight;
        public long startMs;
    }

    public static final class TapEventRingBuffer {
        private final TapEvent[] events = new TapEvent[MAX_TAP_EVENTS];
        private int cursor;

        public TapEventRingBuffer() {
            for (int i = 0; i < MAX_TAP_EVENTS; i++) {
                events[i] = new TapEvent();
            }
        }

        public int capacity() {
            return MAX_TAP_EVENTS;
        }

        public TapEvent getAt(int index) {
            return events[index];
        }

        public void pushTap(float cx, float cy, float keyWidth, float keyHeight, long startMs) {
            TapEvent slot = events[cursor];
            slot.active = true;
            slot.centerX = cx;
            slot.centerY = cy;
            slot.keyWidth = keyWidth;
            slot.keyHeight = keyHeight;
            slot.startMs = startMs;
            cursor = (cursor + 1) % MAX_TAP_EVENTS;
        }

        public void clear() {
            for (TapEvent event : events) {
                event.active = false;
            }
            cursor = 0;
        }

        public int countActive(long nowMs, int speedPercent) {
            long durationMs = tapDurationMs(speedPercent);
            int count = 0;
            for (TapEvent event : events) {
                if (event.active) {
                    long elapsed = Math.max(0L, nowMs - event.startMs);
                    if (elapsed < durationMs) {
                        count++;
                    } else {
                        event.active = false;
                    }
                }
            }
            return count;
        }

        public boolean hasActiveTaps(long nowMs, int speedPercent) {
            return countActive(nowMs, speedPercent) > 0;
        }
    }

    /**
     * Pre-allocated fixed-capacity ring buffer for zero-GC fluid swipe trail strokes.
     */
    public static final class SwipeTrailPoint {
        public boolean active;
        public float x;
        public float y;
        public float speedRatio = 1f;
        public long timeMs;
        public int strokeId;
    }

    public static final class SwipeTrailRingBuffer {
        private final SwipeTrailPoint[] points = new SwipeTrailPoint[MAX_SWIPE_TRAIL_POINTS];
        private int cursor;

        public SwipeTrailRingBuffer() {
            for (int i = 0; i < MAX_SWIPE_TRAIL_POINTS; i++) {
                points[i] = new SwipeTrailPoint();
            }
        }

        public int capacity() {
            return MAX_SWIPE_TRAIL_POINTS;
        }

        public int cursor() {
            return cursor;
        }

        public SwipeTrailPoint getAt(int index) {
            return points[index];
        }

        public void pushPoint(float x, float y, long timeMs, int strokeId) {
            pushPoint(x, y, timeMs, strokeId, 1f);
        }

        public void pushPoint(float x, float y, long timeMs, int strokeId, float speedRatio) {
            SwipeTrailPoint slot = points[cursor];
            slot.active = true;
            slot.x = x;
            slot.y = y;
            slot.speedRatio = Math.max(0.6f, Math.min(1.65f, speedRatio));
            slot.timeMs = timeMs;
            slot.strokeId = strokeId;
            cursor = (cursor + 1) % MAX_SWIPE_TRAIL_POINTS;
        }

        public void clear() {
            for (SwipeTrailPoint point : points) {
                point.active = false;
            }
            cursor = 0;
        }

        public int countActive(long nowMs, int speedPercent) {
            long durationMs = swipeTrailDurationMs(speedPercent);
            int count = 0;
            for (SwipeTrailPoint point : points) {
                if (point.active) {
                    long elapsed = Math.max(0L, nowMs - point.timeMs);
                    if (elapsed < durationMs) {
                        count++;
                    } else {
                        point.active = false;
                    }
                }
            }
            return count;
        }

        public boolean hasActivePoints(long nowMs, int speedPercent) {
            return countActive(nowMs, speedPercent) > 0;
        }
    }

    public static final int EFFECT_SWIPE_UP_LIFT_ARC = 1;
    public static final int EFFECT_SWIPE_DELETE_WAVE = 2;
    public static final int EFFECT_SWIPE_SELECT_ALL_SWEEP = 3;

    public static final class GestureEffectEvent {
        public boolean active;
        public int type;
        public float startX;
        public float startY;
        public float endX;
        public float endY;
        public long startMs;
    }

    /**
     * Zero-GC ring buffer for directional swipe gesture animations (lift arc, delete dissolve, select-all sweep).
     */
    public static final class GestureEffectRingBuffer {
        private final GestureEffectEvent[] events = new GestureEffectEvent[MAX_GESTURE_EFFECTS];
        private int cursor;

        public GestureEffectRingBuffer() {
            for (int i = 0; i < MAX_GESTURE_EFFECTS; i++) {
                events[i] = new GestureEffectEvent();
            }
        }

        public int capacity() {
            return MAX_GESTURE_EFFECTS;
        }

        public GestureEffectEvent getAt(int index) {
            return events[index];
        }

        public void pushEffect(int type, float startX, float startY, float endX, float endY, long startMs) {
            GestureEffectEvent slot = events[cursor];
            slot.active = true;
            slot.type = type;
            slot.startX = startX;
            slot.startY = startY;
            slot.endX = endX;
            slot.endY = endY;
            slot.startMs = startMs;
            cursor = (cursor + 1) % MAX_GESTURE_EFFECTS;
        }

        public void clear() {
            for (GestureEffectEvent event : events) {
                event.active = false;
            }
            cursor = 0;
        }

        public int countActive(long nowMs, int speedPercent) {
            long durationMs = gestureEffectDurationMs(speedPercent);
            int count = 0;
            for (GestureEffectEvent event : events) {
                if (event.active) {
                    long elapsed = Math.max(0L, nowMs - event.startMs);
                    if (elapsed < durationMs) {
                        count++;
                    } else {
                        event.active = false;
                    }
                }
            }
            return count;
        }

        public boolean hasActiveEffects(long nowMs, int speedPercent) {
            return countActive(nowMs, speedPercent) > 0;
        }
    }
}
