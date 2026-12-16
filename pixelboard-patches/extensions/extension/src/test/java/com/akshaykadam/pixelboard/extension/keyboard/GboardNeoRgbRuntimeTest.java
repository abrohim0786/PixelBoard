package com.akshaykadam.pixelboard.extension.keyboard;

import org.junit.Assert;
import org.junit.Test;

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
    public void lifecycleHooksSafelyIgnoreNullViews() {
        GboardNeoRgbRuntime.onKeyboardView(null);
        GboardNeoRgbRuntime.onSoftKeyPressed(null, true);
        GboardNeoRgbRuntime.onSoftKeyPressed(null, false);
        GboardNeoRgbRuntime.onCompanionWidget(null);
        GboardNeoRgbRuntime.onPopupView(null);
        GboardNeoRgbRuntime.onKeyboardTouchEvent(null, null);
        Assert.assertEquals(0xFF00E5FF, GboardNeoRgbRuntime.sampleStandardAccentColor(null));
    }
}
