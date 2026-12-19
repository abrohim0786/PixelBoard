package com.akshaykadam.pixelboard.extension.keyboard;

import android.content.Context;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

@RunWith(RobolectricTestRunner.class)
public final class GboardNeoRgbRuntimeTest {
    @Test
    public void speedMultiplierMatchesSpeedPercentRange() {
        Assert.assertEquals(0.25f, GboardNeoRgbRuntime.computeSpeedMultiplier(10), 0.001f);
        Assert.assertEquals(1.0f, GboardNeoRgbRuntime.computeSpeedMultiplier(100), 0.001f);
        Assert.assertEquals(3.0f, GboardNeoRgbRuntime.computeSpeedMultiplier(400), 0.001f);
    }

    @Test
    public void tapRingBufferBoundsActiveEventsAndExpiresOldOnes() {
        GboardNeoRgbRuntime.TapEventRingBuffer buffer =
                new GboardNeoRgbRuntime.TapEventRingBuffer();
        for (int i = 0; i < 24; i++) {
            buffer.pushTap(i * 10f, 50f, 40f, 44f, 1000L + i);
        }

        Assert.assertEquals(
                GboardNeoRgbRuntime.MAX_TAP_EVENTS,
                buffer.countActive(1050L, 100));
        Assert.assertTrue(buffer.hasActiveTaps(1100L, 100));
        Assert.assertFalse(buffer.hasActiveTaps(3000L, 100));
    }

    @Test
    public void batterySaverAndDisabledMotionPauseAnimations() {
        Assert.assertTrue(GboardNeoRgbRuntime.shouldPauseAnimations(true, true));
        Assert.assertTrue(GboardNeoRgbRuntime.shouldPauseAnimations(false, false));
        Assert.assertFalse(GboardNeoRgbRuntime.shouldPauseAnimations(false, true));
    }

    @Test
    public void paletteStopsAndInterpolationNeverProduceTransparentColor() {
        int[] stops = new int[5];
        GboardNeoRgbRuntime.fillPaletteStops(
                GboardNeoRgbSettings.PALETTE_CYBER_NEO,
                0xFF00E5FF,
                stops);
        for (int i = 0; i < stops.length; i++) {
            Assert.assertEquals(0xFF, (stops[i] >>> 24) & 0xFF);
        }

        int mid = GboardNeoRgbRuntime.interpolatePaletteColor(stops, 0.35f);
        Assert.assertEquals(0xFF, (mid >>> 24) & 0xFF);
    }

    @Test
    public void swipeTrailDurationScalesWithSpeedPercent() {
        long slow = GboardNeoRgbRuntime.swipeTrailDurationMs(25);
        long normal = GboardNeoRgbRuntime.swipeTrailDurationMs(100);
        long fast = GboardNeoRgbRuntime.swipeTrailDurationMs(300);

        Assert.assertTrue(slow > normal);
        Assert.assertTrue(normal > fast);
        Assert.assertTrue(fast >= 180L);
        Assert.assertTrue(slow <= 1300L);
    }

    @Test
    public void swipeTrailRingBufferBoundsActivePointsAndExpiresOldOnes() {
        GboardNeoRgbRuntime.SwipeTrailRingBuffer buffer =
                new GboardNeoRgbRuntime.SwipeTrailRingBuffer();
        for (int i = 0; i < GboardNeoRgbRuntime.MAX_SWIPE_TRAIL_POINTS + 20; i++) {
            buffer.pushPoint(i * 4f, 60f, 2000L + i, 1);
        }

        Assert.assertEquals(
                GboardNeoRgbRuntime.MAX_SWIPE_TRAIL_POINTS,
                buffer.countActive(2100L, 100));
        Assert.assertTrue(buffer.hasActivePoints(2150L, 100));
        Assert.assertFalse(buffer.hasActivePoints(5000L, 100));
    }

    @Test
    public void longPressOverdriveIntensityRespects280MsHoldAndFadeOut() {
        Assert.assertEquals(
                0f,
                GboardNeoRgbRuntime.computeLongPressOverdriveIntensity(false, true, 500L, -1L),
                0.001f);
        Assert.assertEquals(
                0f,
                GboardNeoRgbRuntime.computeLongPressOverdriveIntensity(true, true, 279L, -1L),
                0.001f);
        Assert.assertTrue(
                GboardNeoRgbRuntime.computeLongPressOverdriveIntensity(true, true, 370L, -1L) > 0.4f);
        Assert.assertEquals(
                1f,
                GboardNeoRgbRuntime.computeLongPressOverdriveIntensity(true, true, 600L, -1L),
                0.001f);

        // Smooth fade out over 320ms after release when held >= 280ms
        Assert.assertTrue(
                GboardNeoRgbRuntime.computeLongPressOverdriveIntensity(true, false, 400L, 100L) > 0.2f);
        Assert.assertEquals(
                0f,
                GboardNeoRgbRuntime.computeLongPressOverdriveIntensity(true, false, 400L, 400L),
                0.001f);
    }

    @Test
    public void gestureEffectRingBufferBoundsAndResistsClockSkew() {
        GboardNeoRgbRuntime.GestureEffectRingBuffer buffer =
                new GboardNeoRgbRuntime.GestureEffectRingBuffer();
        for (int i = 0; i < GboardNeoRgbRuntime.MAX_GESTURE_EFFECTS + 4; i++) {
            buffer.pushEffect(
                    GboardNeoRgbRuntime.EFFECT_SWIPE_UP_LIFT_ARC,
                    100f, 300f, 120f, 40f, 2000L + i);
        }
        Assert.assertEquals(GboardNeoRgbRuntime.MAX_GESTURE_EFFECTS, buffer.countActive(2050L, 100));
        Assert.assertFalse(buffer.hasActiveEffects(5000L, 100));

        GboardNeoRgbRuntime.GestureEffectRingBuffer skewed =
                new GboardNeoRgbRuntime.GestureEffectRingBuffer();
        skewed.pushEffect(GboardNeoRgbRuntime.EFFECT_SWIPE_SELECT_ALL_SWEEP, 0f, 0f, 500f, 0f, 1005L);
        Assert.assertEquals(1, skewed.countActive(1000L, 100));
    }

    @Test
    public void lifecycleHooksSafelyIgnoreNullViews() {
        GboardNeoRgbRuntime.onKeyboardView(null);
        GboardNeoRgbRuntime.onSoftKeyPressed(null, true);
        GboardNeoRgbRuntime.onSoftKeyPressed(null, false);
        GboardNeoRgbRuntime.onCompanionWidget(null);
        GboardNeoRgbRuntime.onPopupView(null);
        GboardNeoRgbRuntime.onKeyboardTouchEvent(null, null);
        Assert.assertEquals(0xFF00E5FF, GboardNeoRgbRuntime.sampleStandardAccentColor(null));
    }

    @Test
    public void isValidKeyboardOverlayHostRejectsInvalidAndOversizedContainers() {
        Context context = RuntimeEnvironment.getApplication();
        DisplayMetrics dm = context.getResources().getDisplayMetrics();
        int screenW = dm.widthPixels > 0 ? dm.widthPixels : 320;
        int screenH = dm.heightPixels > 0 ? dm.heightPixels : 470;
        float density = Math.max(1f, dm.density);
        int validHeight = Math.round(Math.max(96f * density, screenH * 0.40f));
        int oversizedHeight = Math.round(screenH * 0.80f);

        Assert.assertFalse(GboardNeoRgbRuntime.isValidKeyboardOverlayHost(null));

        LinearLayout linear = new LinearLayout(context);
        linear.layout(0, 0, screenW, validHeight);
        Assert.assertFalse(GboardNeoRgbRuntime.isValidKeyboardOverlayHost(linear));

        FrameLayout contentFrame = new FrameLayout(context);
        contentFrame.setId(android.R.id.content);
        contentFrame.layout(0, 0, screenW, validHeight);
        Assert.assertFalse(GboardNeoRgbRuntime.isValidKeyboardOverlayHost(contentFrame));

        FrameLayout fullScreenFrame = new FrameLayout(context);
        fullScreenFrame.layout(0, 0, screenW, oversizedHeight);
        Assert.assertFalse(GboardNeoRgbRuntime.isValidKeyboardOverlayHost(fullScreenFrame));

        FrameLayout zeroHeightFrame = new FrameLayout(context);
        Assert.assertFalse(GboardNeoRgbRuntime.isValidKeyboardOverlayHost(zeroHeightFrame));

        FrameLayout keyboardFrame = new FrameLayout(context);
        keyboardFrame.layout(0, 0, screenW, validHeight);
        Assert.assertTrue(GboardNeoRgbRuntime.isValidKeyboardOverlayHost(keyboardFrame));

        RelativeLayout keyboardRelative = new RelativeLayout(context);
        keyboardRelative.layout(0, 0, screenW, validHeight);
        Assert.assertTrue(GboardNeoRgbRuntime.isValidKeyboardOverlayHost(keyboardRelative));
    }

    @Test
    public void resolveOrSelfHealOverlaySelectsNearestBoundedKeyboardFrameLayout() {
        Context context = RuntimeEnvironment.getApplication();
        DisplayMetrics dm = context.getResources().getDisplayMetrics();
        int screenW = dm.widthPixels > 0 ? dm.widthPixels : 320;
        int screenH = dm.heightPixels > 0 ? dm.heightPixels : 470;
        float density = Math.max(1f, dm.density);
        int validHeight = Math.round(Math.max(96f * density, screenH * 0.40f));
        int keySize = Math.round(40f * density);

        FrameLayout fullScreenRoot = new FrameLayout(context);
        fullScreenRoot.setId(android.R.id.content);
        fullScreenRoot.layout(0, 0, screenW, screenH);

        LinearLayout outerLinear = new LinearLayout(context);
        outerLinear.layout(0, 0, screenW, screenH);
        fullScreenRoot.addView(outerLinear);

        FrameLayout keyboardFrame = new FrameLayout(context);
        keyboardFrame.layout(0, screenH - validHeight, screenW, screenH);
        outerLinear.addView(keyboardFrame);

        LinearLayout rowLinear = new LinearLayout(context);
        rowLinear.layout(0, 0, screenW, keySize);
        keyboardFrame.addView(rowLinear);

        FrameLayout keyWrapper = new FrameLayout(context);
        keyWrapper.layout(0, 0, keySize, keySize);
        rowLinear.addView(keyWrapper);

        View key = new View(context);
        key.layout(0, 0, keySize, keySize);
        keyWrapper.addView(key);

        NeoRgbOverlayView resolved = GboardNeoRgbRuntime.resolveOrSelfHealOverlay(key);
        Assert.assertNotNull(resolved);
        Assert.assertSame(keyboardFrame, resolved.getParent());
        Assert.assertEquals(1, fullScreenRoot.getChildCount());
        Assert.assertFalse(resolved.isClickable());
        Assert.assertFalse(resolved.isFocusable());

        long now = SystemClock.uptimeMillis();
        MotionEvent down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, 10f, 10f, 0);
        Assert.assertFalse(resolved.dispatchTouchEvent(down));
        Assert.assertFalse(resolved.onTouchEvent(down));
        down.recycle();

        // Hierarchy without any valid bounded keyboard container must never attach to full-screen root.
        FrameLayout orphanRoot = new FrameLayout(context);
        orphanRoot.layout(0, 0, screenW, screenH);
        LinearLayout orphanLinear = new LinearLayout(context);
        orphanLinear.layout(0, 0, screenW, validHeight);
        orphanRoot.addView(orphanLinear);
        View orphanKey = new View(context);
        orphanKey.layout(0, 0, keySize, keySize);
        orphanLinear.addView(orphanKey);

        Assert.assertNull(GboardNeoRgbRuntime.resolveOrSelfHealOverlay(orphanKey));
        Assert.assertEquals(1, orphanRoot.getChildCount());
    }
}
