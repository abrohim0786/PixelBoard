package com.akshaykadam.pixelboard.extension.keyboard;

import android.content.Context;
import android.content.SharedPreferences;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

@RunWith(RobolectricTestRunner.class)
public final class GboardNeoRgbSettingsTest {
    @Test
    public void defaultsAreAppliedAndReadCorrectly() {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences prefs = GboardNeoRgbSettings.preferences(context);
        prefs.edit().clear().commit();
        GboardNeoRgbSettings.invalidateCache();

        GboardNeoRgbSettings.ensureDefaults(prefs);

        Assert.assertFalse(GboardNeoRgbSettings.readEnabled(prefs));
        Assert.assertEquals(GboardNeoRgbSettings.MODE_NEO_WAVE, GboardNeoRgbSettings.readMode(prefs));
        Assert.assertEquals(
                GboardNeoRgbSettings.TAP_WAVE_AND_BURST,
                GboardNeoRgbSettings.readTapEffect(prefs));
        Assert.assertEquals(
                GboardNeoRgbSettings.PALETTE_NEO_RAINBOW,
                GboardNeoRgbSettings.readPalette(prefs));
        Assert.assertEquals(
                GboardNeoRgbSettings.SINGLE_COLOR_CYAN,
                GboardNeoRgbSettings.readSingleColor(prefs));
        Assert.assertEquals(100, GboardNeoRgbSettings.readSpeedPercent(prefs));
        Assert.assertEquals(80, GboardNeoRgbSettings.readBrightnessPercent(prefs));
        Assert.assertEquals(75, GboardNeoRgbSettings.readWaveRadiusPercent(prefs));
        Assert.assertTrue(GboardNeoRgbSettings.readOledBacking(prefs));
        Assert.assertTrue(GboardNeoRgbSettings.readBatterySaverPause(prefs));
        Assert.assertTrue(GboardNeoRgbSettings.readSwipeTrailEnabled(prefs));
        Assert.assertTrue(GboardNeoRgbSettings.readLongPressFullRgbEnabled(prefs));
    }

    @Test
    public void sliderValuesClampAndSnapToStep() {
        Assert.assertEquals(25, GboardNeoRgbSettings.clampSpeedPercent(-50));
        Assert.assertEquals(25, GboardNeoRgbSettings.clampSpeedPercent(10));
        Assert.assertEquals(100, GboardNeoRgbSettings.clampSpeedPercent(102));
        Assert.assertEquals(300, GboardNeoRgbSettings.clampSpeedPercent(999));

        Assert.assertEquals(20, GboardNeoRgbSettings.clampBrightnessPercent(0));
        Assert.assertEquals(100, GboardNeoRgbSettings.clampBrightnessPercent(150));

        Assert.assertEquals(30, GboardNeoRgbSettings.clampWaveRadiusPercent(5));
        Assert.assertEquals(100, GboardNeoRgbSettings.clampWaveRadiusPercent(180));
    }

    @Test
    public void writesInvalidateAndUpdateCachedGetters() {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences prefs = GboardNeoRgbSettings.preferences(context);
        prefs.edit().clear().commit();
        GboardNeoRgbSettings.invalidateCache();

        Assert.assertTrue(GboardNeoRgbSettings.writeEnabled(prefs, true));
        Assert.assertTrue(GboardNeoRgbSettings.isEnabled(context));

        Assert.assertTrue(
                GboardNeoRgbSettings.writeMode(prefs, GboardNeoRgbSettings.MODE_EDGE_NEON_GLOW));
        Assert.assertEquals(
                GboardNeoRgbSettings.MODE_EDGE_NEON_GLOW,
                GboardNeoRgbSettings.getMode(context));

        Assert.assertTrue(GboardNeoRgbSettings.writeSpeedPercent(prefs, 225));
        Assert.assertEquals(225, GboardNeoRgbSettings.getSpeedPercent(context));
        Assert.assertEquals("2.25x", GboardNeoRgbSettings.formatSpeedMultiplier(225));

        Assert.assertTrue(GboardNeoRgbSettings.writeSwipeTrailEnabled(prefs, false));
        Assert.assertFalse(GboardNeoRgbSettings.isSwipeTrailEnabled(context));

        Assert.assertTrue(GboardNeoRgbSettings.writeLongPressFullRgbEnabled(prefs, false));
        Assert.assertFalse(GboardNeoRgbSettings.isLongPressFullRgbEnabled(context));

        Assert.assertTrue(GboardNeoRgbSettings.resetDefaults(prefs));
        Assert.assertEquals(100, GboardNeoRgbSettings.getSpeedPercent(context));
        Assert.assertEquals(GboardNeoRgbSettings.MODE_NEO_WAVE, GboardNeoRgbSettings.getMode(context));
        Assert.assertTrue(GboardNeoRgbSettings.isSwipeTrailEnabled(context));
        Assert.assertTrue(GboardNeoRgbSettings.isLongPressFullRgbEnabled(context));
    }
}
