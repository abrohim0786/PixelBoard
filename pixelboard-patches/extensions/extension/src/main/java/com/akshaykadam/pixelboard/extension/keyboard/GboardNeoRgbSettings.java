/**
 * PixelBoard - Gboard Enhancement Mod
 *
 * Maintained and customized by Akshay Kadam (@Akshayykadam)
 * Repository: https://github.com/Akshayykadam/PixelBoard
 * Licensed under the GNU General Public License v3.0 (GPLv3)
 */
package com.akshaykadam.pixelboard.extension.keyboard;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;

import com.akshaykadam.pixelboard.extension.settings.GboardPatchesSettings;

/**
 * Persistent settings store for PixelBoard's Neo RGB LED keyboard theme,
 * reactive tap wave animations, color palettes, and custom speed controls.
 */
public final class GboardNeoRgbSettings {
    public static final String PREF_KEY_ENABLED = "neo_rgb_enabled";
    public static final String PREF_KEY_MODE = "neo_rgb_mode";
    public static final String PREF_KEY_TAP_EFFECT = "neo_rgb_tap_effect";
    public static final String PREF_KEY_PALETTE = "neo_rgb_palette";
    public static final String PREF_KEY_SINGLE_COLOR = "neo_rgb_single_color";
    public static final String PREF_KEY_SPEED_PERCENT = "neo_rgb_speed_percent";
    public static final String PREF_KEY_BRIGHTNESS_PERCENT = "neo_rgb_brightness_percent";
    public static final String PREF_KEY_WAVE_RADIUS_PERCENT = "neo_rgb_wave_radius_percent";
    public static final String PREF_KEY_OLED_BACKING = "neo_rgb_oled_backing";
    public static final String PREF_KEY_BATTERY_SAVER_PAUSE = "neo_rgb_battery_saver_pause";
    public static final String PREF_KEY_SWIPE_TRAIL_ENABLED = "neo_rgb_swipe_trail_enabled";
    public static final String PREF_KEY_LONG_PRESS_FULL_RGB = "neo_rgb_long_press_full_rgb";

    // Ambient LED animation modes
    public static final String MODE_NEO_WAVE = "neo_wave";
    public static final String MODE_TAP_WAVE = "tap_wave";
    public static final String MODE_BREATHING = "breathing";
    public static final String MODE_DIAGONAL_SPECTRUM = "diagonal_spectrum";
    public static final String MODE_EDGE_NEON_GLOW = "edge_neon_glow";
    public static final String MODE_STATIC_NEO = "static_neo";

    // Reactive tap wave animation styles
    public static final String TAP_RADIAL_WAVE = "radial_wave";
    public static final String TAP_NEON_BURST = "neon_burst";
    public static final String TAP_ROW_COL_CROSS = "row_col_cross";
    public static final String TAP_WAVE_AND_BURST = "wave_and_burst";
    public static final String TAP_OFF = "off";

    // Neo color palettes
    public static final String PALETTE_NEO_RAINBOW = "neo_rainbow";
    public static final String PALETTE_CYBER_NEO = "cyber_neo";
    public static final String PALETTE_HYPER_PLASMA = "hyper_plasma";
    public static final String PALETTE_EMERALD_MATRIX = "emerald_matrix";
    public static final String PALETTE_SOLAR_FLARE = "solar_flare";
    public static final String PALETTE_SINGLE_NEON = "single_neon";

    public static final String SINGLE_COLOR_CYAN = "#00E5FF";
    public static final String SINGLE_COLOR_MAGENTA = "#FF00CC";
    public static final String SINGLE_COLOR_LIME = "#00FF66";
    public static final String SINGLE_COLOR_BLUE = "#2979FF";
    public static final String SINGLE_COLOR_CRIMSON = "#FF1744";
    public static final String SINGLE_COLOR_GOLD = "#FFD600";

    public static final int MIN_SPEED_PERCENT = 25;
    public static final int MAX_SPEED_PERCENT = 300;
    public static final int SPEED_STEP_PERCENT = 5;

    public static final int MIN_BRIGHTNESS_PERCENT = 20;
    public static final int MAX_BRIGHTNESS_PERCENT = 100;
    public static final int BRIGHTNESS_STEP_PERCENT = 5;

    public static final int MIN_WAVE_RADIUS_PERCENT = 30;
    public static final int MAX_WAVE_RADIUS_PERCENT = 100;
    public static final int WAVE_RADIUS_STEP_PERCENT = 5;

    public static final boolean DEFAULT_ENABLED = false;
    public static final String DEFAULT_MODE = MODE_NEO_WAVE;
    public static final String DEFAULT_TAP_EFFECT = TAP_WAVE_AND_BURST;
    public static final String DEFAULT_PALETTE = PALETTE_NEO_RAINBOW;
    public static final String DEFAULT_SINGLE_COLOR = SINGLE_COLOR_CYAN;
    public static final int DEFAULT_SPEED_PERCENT = 100;
    public static final int DEFAULT_BRIGHTNESS_PERCENT = 80;
    public static final int DEFAULT_WAVE_RADIUS_PERCENT = 75;
    public static final boolean DEFAULT_OLED_BACKING = true;
    public static final boolean DEFAULT_BATTERY_SAVER_PAUSE = true;
    public static final boolean DEFAULT_SWIPE_TRAIL_ENABLED = true;
    public static final boolean DEFAULT_LONG_PRESS_FULL_RGB = true;

    private static volatile Boolean cachedEnabled;
    private static volatile String cachedMode;
    private static volatile String cachedTapEffect;
    private static volatile String cachedPalette;
    private static volatile String cachedSingleColor;
    private static volatile Integer cachedSpeedPercent;
    private static volatile Integer cachedBrightnessPercent;
    private static volatile Integer cachedWaveRadiusPercent;
    private static volatile Boolean cachedOledBacking;
    private static volatile Boolean cachedBatterySaverPause;
    private static volatile Boolean cachedSwipeTrailEnabled;
    private static volatile Boolean cachedLongPressFullRgb;

    private GboardNeoRgbSettings() {
    }

    public static SharedPreferences preferences(Context context) {
        return GboardPatchesSettings.preferences(context);
    }

    public static void ensureDefaults(SharedPreferences preferences) {
        if (preferences == null) {
            return;
        }
        SharedPreferences.Editor editor = null;
        if (!preferences.contains(PREF_KEY_ENABLED)) {
            editor = edit(editor, preferences).putBoolean(PREF_KEY_ENABLED, DEFAULT_ENABLED);
        }
        if (!preferences.contains(PREF_KEY_MODE)) {
            editor = edit(editor, preferences).putString(PREF_KEY_MODE, DEFAULT_MODE);
        }
        if (!preferences.contains(PREF_KEY_TAP_EFFECT)) {
            editor = edit(editor, preferences).putString(PREF_KEY_TAP_EFFECT, DEFAULT_TAP_EFFECT);
        }
        if (!preferences.contains(PREF_KEY_PALETTE)) {
            editor = edit(editor, preferences).putString(PREF_KEY_PALETTE, DEFAULT_PALETTE);
        }
        if (!preferences.contains(PREF_KEY_SINGLE_COLOR)) {
            editor = edit(editor, preferences).putString(PREF_KEY_SINGLE_COLOR, DEFAULT_SINGLE_COLOR);
        }
        if (!preferences.contains(PREF_KEY_SPEED_PERCENT)) {
            editor = edit(editor, preferences).putInt(PREF_KEY_SPEED_PERCENT, DEFAULT_SPEED_PERCENT);
        }
        if (!preferences.contains(PREF_KEY_BRIGHTNESS_PERCENT)) {
            editor = edit(editor, preferences).putInt(PREF_KEY_BRIGHTNESS_PERCENT, DEFAULT_BRIGHTNESS_PERCENT);
        }
        if (!preferences.contains(PREF_KEY_WAVE_RADIUS_PERCENT)) {
            editor = edit(editor, preferences).putInt(PREF_KEY_WAVE_RADIUS_PERCENT, DEFAULT_WAVE_RADIUS_PERCENT);
        }
        if (!preferences.contains(PREF_KEY_OLED_BACKING)) {
            editor = edit(editor, preferences).putBoolean(PREF_KEY_OLED_BACKING, DEFAULT_OLED_BACKING);
        }
        if (!preferences.contains(PREF_KEY_BATTERY_SAVER_PAUSE)) {
            editor = edit(editor, preferences).putBoolean(PREF_KEY_BATTERY_SAVER_PAUSE, DEFAULT_BATTERY_SAVER_PAUSE);
        }
        if (!preferences.contains(PREF_KEY_SWIPE_TRAIL_ENABLED)) {
            editor = edit(editor, preferences).putBoolean(PREF_KEY_SWIPE_TRAIL_ENABLED, DEFAULT_SWIPE_TRAIL_ENABLED);
        }
        if (!preferences.contains(PREF_KEY_LONG_PRESS_FULL_RGB)) {
            editor = edit(editor, preferences).putBoolean(PREF_KEY_LONG_PRESS_FULL_RGB, DEFAULT_LONG_PRESS_FULL_RGB);
        }
        if (editor != null) {
            editor.apply();
        }
    }

    private static SharedPreferences.Editor edit(SharedPreferences.Editor current, SharedPreferences prefs) {
        return current != null ? current : prefs.edit();
    }

    public static void invalidateCache() {
        cachedEnabled = null;
        cachedMode = null;
        cachedTapEffect = null;
        cachedPalette = null;
        cachedSingleColor = null;
        cachedSpeedPercent = null;
        cachedBrightnessPercent = null;
        cachedWaveRadiusPercent = null;
        cachedOledBacking = null;
        cachedBatterySaverPause = null;
        cachedSwipeTrailEnabled = null;
        cachedLongPressFullRgb = null;
    }

    public static boolean readEnabled(SharedPreferences preferences) {
        return preferences != null && preferences.getBoolean(PREF_KEY_ENABLED, DEFAULT_ENABLED);
    }

    public static String readMode(SharedPreferences preferences) {
        if (preferences == null) {
            return DEFAULT_MODE;
        }
        return normalizeMode(preferences.getString(PREF_KEY_MODE, DEFAULT_MODE));
    }

    public static String readTapEffect(SharedPreferences preferences) {
        if (preferences == null) {
            return DEFAULT_TAP_EFFECT;
        }
        return normalizeTapEffect(preferences.getString(PREF_KEY_TAP_EFFECT, DEFAULT_TAP_EFFECT));
    }

    public static String readPalette(SharedPreferences preferences) {
        if (preferences == null) {
            return DEFAULT_PALETTE;
        }
        return normalizePalette(preferences.getString(PREF_KEY_PALETTE, DEFAULT_PALETTE));
    }

    public static String readSingleColor(SharedPreferences preferences) {
        if (preferences == null) {
            return DEFAULT_SINGLE_COLOR;
        }
        return normalizeSingleColor(preferences.getString(PREF_KEY_SINGLE_COLOR, DEFAULT_SINGLE_COLOR));
    }

    public static int readSpeedPercent(SharedPreferences preferences) {
        if (preferences == null) {
            return DEFAULT_SPEED_PERCENT;
        }
        return clampSpeedPercent(preferences.getInt(PREF_KEY_SPEED_PERCENT, DEFAULT_SPEED_PERCENT));
    }

    public static int readBrightnessPercent(SharedPreferences preferences) {
        if (preferences == null) {
            return DEFAULT_BRIGHTNESS_PERCENT;
        }
        return clampBrightnessPercent(
                preferences.getInt(PREF_KEY_BRIGHTNESS_PERCENT, DEFAULT_BRIGHTNESS_PERCENT));
    }

    public static int readWaveRadiusPercent(SharedPreferences preferences) {
        if (preferences == null) {
            return DEFAULT_WAVE_RADIUS_PERCENT;
        }
        return clampWaveRadiusPercent(
                preferences.getInt(PREF_KEY_WAVE_RADIUS_PERCENT, DEFAULT_WAVE_RADIUS_PERCENT));
    }

    public static boolean readOledBacking(SharedPreferences preferences) {
        if (preferences == null) {
            return DEFAULT_OLED_BACKING;
        }
        return preferences.getBoolean(PREF_KEY_OLED_BACKING, DEFAULT_OLED_BACKING);
    }

    public static boolean readBatterySaverPause(SharedPreferences preferences) {
        if (preferences == null) {
            return DEFAULT_BATTERY_SAVER_PAUSE;
        }
        return preferences.getBoolean(PREF_KEY_BATTERY_SAVER_PAUSE, DEFAULT_BATTERY_SAVER_PAUSE);
    }

    public static boolean readSwipeTrailEnabled(SharedPreferences preferences) {
        if (preferences == null) {
            return DEFAULT_SWIPE_TRAIL_ENABLED;
        }
        return preferences.getBoolean(PREF_KEY_SWIPE_TRAIL_ENABLED, DEFAULT_SWIPE_TRAIL_ENABLED);
    }

    public static boolean readLongPressFullRgbEnabled(SharedPreferences preferences) {
        if (preferences == null) {
            return DEFAULT_LONG_PRESS_FULL_RGB;
        }
        return preferences.getBoolean(PREF_KEY_LONG_PRESS_FULL_RGB, DEFAULT_LONG_PRESS_FULL_RGB);
    }

    public static boolean isEnabled(Context context) {
        Boolean cached = cachedEnabled;
        if (cached != null) {
            return cached.booleanValue();
        }
        if (context == null) {
            return DEFAULT_ENABLED;
        }
        try {
            SharedPreferences prefs = preferences(context);
            boolean enabled = readEnabled(prefs);
            cachedEnabled = Boolean.valueOf(enabled);
            return enabled;
        } catch (Throwable ignored) {
            return DEFAULT_ENABLED;
        }
    }

    public static String getMode(Context context) {
        String cached = cachedMode;
        if (cached != null) {
            return cached;
        }
        if (context == null) {
            return DEFAULT_MODE;
        }
        try {
            String value = readMode(preferences(context));
            cachedMode = value;
            return value;
        } catch (Throwable ignored) {
            return DEFAULT_MODE;
        }
    }

    public static String getTapEffect(Context context) {
        String cached = cachedTapEffect;
        if (cached != null) {
            return cached;
        }
        if (context == null) {
            return DEFAULT_TAP_EFFECT;
        }
        try {
            String value = readTapEffect(preferences(context));
            cachedTapEffect = value;
            return value;
        } catch (Throwable ignored) {
            return DEFAULT_TAP_EFFECT;
        }
    }

    public static String getPalette(Context context) {
        String cached = cachedPalette;
        if (cached != null) {
            return cached;
        }
        if (context == null) {
            return DEFAULT_PALETTE;
        }
        try {
            String value = readPalette(preferences(context));
            cachedPalette = value;
            return value;
        } catch (Throwable ignored) {
            return DEFAULT_PALETTE;
        }
    }

    public static String getSingleColor(Context context) {
        String cached = cachedSingleColor;
        if (cached != null) {
            return cached;
        }
        if (context == null) {
            return DEFAULT_SINGLE_COLOR;
        }
        try {
            String value = readSingleColor(preferences(context));
            cachedSingleColor = value;
            return value;
        } catch (Throwable ignored) {
            return DEFAULT_SINGLE_COLOR;
        }
    }

    public static int getSpeedPercent(Context context) {
        Integer cached = cachedSpeedPercent;
        if (cached != null) {
            return cached.intValue();
        }
        if (context == null) {
            return DEFAULT_SPEED_PERCENT;
        }
        try {
            int value = readSpeedPercent(preferences(context));
            cachedSpeedPercent = Integer.valueOf(value);
            return value;
        } catch (Throwable ignored) {
            return DEFAULT_SPEED_PERCENT;
        }
    }

    public static int getBrightnessPercent(Context context) {
        Integer cached = cachedBrightnessPercent;
        if (cached != null) {
            return cached.intValue();
        }
        if (context == null) {
            return DEFAULT_BRIGHTNESS_PERCENT;
        }
        try {
            int value = readBrightnessPercent(preferences(context));
            cachedBrightnessPercent = Integer.valueOf(value);
            return value;
        } catch (Throwable ignored) {
            return DEFAULT_BRIGHTNESS_PERCENT;
        }
    }

    public static int getWaveRadiusPercent(Context context) {
        Integer cached = cachedWaveRadiusPercent;
        if (cached != null) {
            return cached.intValue();
        }
        if (context == null) {
            return DEFAULT_WAVE_RADIUS_PERCENT;
        }
        try {
            int value = readWaveRadiusPercent(preferences(context));
            cachedWaveRadiusPercent = Integer.valueOf(value);
            return value;
        } catch (Throwable ignored) {
            return DEFAULT_WAVE_RADIUS_PERCENT;
        }
    }

    public static boolean isOledBackingEnabled(Context context) {
        Boolean cached = cachedOledBacking;
        if (cached != null) {
            return cached.booleanValue();
        }
        if (context == null) {
            return DEFAULT_OLED_BACKING;
        }
        try {
            boolean value = readOledBacking(preferences(context));
            cachedOledBacking = Boolean.valueOf(value);
            return value;
        } catch (Throwable ignored) {
            return DEFAULT_OLED_BACKING;
        }
    }

    public static boolean isBatterySaverPauseEnabled(Context context) {
        Boolean cached = cachedBatterySaverPause;
        if (cached != null) {
            return cached.booleanValue();
        }
        if (context == null) {
            return DEFAULT_BATTERY_SAVER_PAUSE;
        }
        try {
            boolean value = readBatterySaverPause(preferences(context));
            cachedBatterySaverPause = Boolean.valueOf(value);
            return value;
        } catch (Throwable ignored) {
            return DEFAULT_BATTERY_SAVER_PAUSE;
        }
    }

    public static boolean isSwipeTrailEnabled(Context context) {
        Boolean cached = cachedSwipeTrailEnabled;
        if (cached != null) {
            return cached.booleanValue();
        }
        if (context == null) {
            return DEFAULT_SWIPE_TRAIL_ENABLED;
        }
        try {
            boolean value = readSwipeTrailEnabled(preferences(context));
            cachedSwipeTrailEnabled = Boolean.valueOf(value);
            return value;
        } catch (Throwable ignored) {
            return DEFAULT_SWIPE_TRAIL_ENABLED;
        }
    }

    public static boolean isLongPressFullRgbEnabled(Context context) {
        Boolean cached = cachedLongPressFullRgb;
        if (cached != null) {
            return cached.booleanValue();
        }
        if (context == null) {
            return DEFAULT_LONG_PRESS_FULL_RGB;
        }
        try {
            boolean value = readLongPressFullRgbEnabled(preferences(context));
            cachedLongPressFullRgb = Boolean.valueOf(value);
            return value;
        } catch (Throwable ignored) {
            return DEFAULT_LONG_PRESS_FULL_RGB;
        }
    }

    public static boolean writeEnabled(SharedPreferences preferences, boolean enabled) {
        if (preferences == null) {
            return false;
        }
        boolean saved = preferences.edit().putBoolean(PREF_KEY_ENABLED, enabled).commit();
        cachedEnabled = Boolean.valueOf(enabled);
        return saved;
    }

    public static boolean writeMode(SharedPreferences preferences, String mode) {
        if (preferences == null) {
            return false;
        }
        String normalized = normalizeMode(mode);
        boolean saved = preferences.edit().putString(PREF_KEY_MODE, normalized).commit();
        cachedMode = normalized;
        return saved;
    }

    public static boolean writeTapEffect(SharedPreferences preferences, String tapEffect) {
        if (preferences == null) {
            return false;
        }
        String normalized = normalizeTapEffect(tapEffect);
        boolean saved = preferences.edit().putString(PREF_KEY_TAP_EFFECT, normalized).commit();
        cachedTapEffect = normalized;
        return saved;
    }

    public static boolean writePalette(SharedPreferences preferences, String palette) {
        if (preferences == null) {
            return false;
        }
        String normalized = normalizePalette(palette);
        boolean saved = preferences.edit().putString(PREF_KEY_PALETTE, normalized).commit();
        cachedPalette = normalized;
        return saved;
    }

    public static boolean writeSingleColor(SharedPreferences preferences, String colorHex) {
        if (preferences == null) {
            return false;
        }
        String normalized = normalizeSingleColor(colorHex);
        boolean saved = preferences.edit().putString(PREF_KEY_SINGLE_COLOR, normalized).commit();
        cachedSingleColor = normalized;
        return saved;
    }

    public static boolean writeSpeedPercent(SharedPreferences preferences, int speedPercent) {
        if (preferences == null) {
            return false;
        }
        int clamped = clampSpeedPercent(speedPercent);
        boolean saved = preferences.edit().putInt(PREF_KEY_SPEED_PERCENT, clamped).commit();
        cachedSpeedPercent = Integer.valueOf(clamped);
        return saved;
    }

    public static boolean writeBrightnessPercent(SharedPreferences preferences, int brightnessPercent) {
        if (preferences == null) {
            return false;
        }
        int clamped = clampBrightnessPercent(brightnessPercent);
        boolean saved = preferences.edit().putInt(PREF_KEY_BRIGHTNESS_PERCENT, clamped).commit();
        cachedBrightnessPercent = Integer.valueOf(clamped);
        return saved;
    }

    public static boolean writeWaveRadiusPercent(SharedPreferences preferences, int radiusPercent) {
        if (preferences == null) {
            return false;
        }
        int clamped = clampWaveRadiusPercent(radiusPercent);
        boolean saved = preferences.edit().putInt(PREF_KEY_WAVE_RADIUS_PERCENT, clamped).commit();
        cachedWaveRadiusPercent = Integer.valueOf(clamped);
        return saved;
    }

    public static boolean writeOledBacking(SharedPreferences preferences, boolean enabled) {
        if (preferences == null) {
            return false;
        }
        boolean saved = preferences.edit().putBoolean(PREF_KEY_OLED_BACKING, enabled).commit();
        cachedOledBacking = Boolean.valueOf(enabled);
        return saved;
    }

    public static boolean writeBatterySaverPause(SharedPreferences preferences, boolean enabled) {
        if (preferences == null) {
            return false;
        }
        boolean saved = preferences.edit().putBoolean(PREF_KEY_BATTERY_SAVER_PAUSE, enabled).commit();
        cachedBatterySaverPause = Boolean.valueOf(enabled);
        return saved;
    }

    public static boolean writeSwipeTrailEnabled(SharedPreferences preferences, boolean enabled) {
        if (preferences == null) {
            return false;
        }
        boolean saved = preferences.edit().putBoolean(PREF_KEY_SWIPE_TRAIL_ENABLED, enabled).commit();
        cachedSwipeTrailEnabled = Boolean.valueOf(enabled);
        return saved;
    }

    public static boolean writeLongPressFullRgbEnabled(SharedPreferences preferences, boolean enabled) {
        if (preferences == null) {
            return false;
        }
        boolean saved = preferences.edit().putBoolean(PREF_KEY_LONG_PRESS_FULL_RGB, enabled).commit();
        cachedLongPressFullRgb = Boolean.valueOf(enabled);
        return saved;
    }

    public static boolean resetDefaults(SharedPreferences preferences) {
        if (preferences == null) {
            return false;
        }
        boolean saved = preferences.edit()
                .putString(PREF_KEY_MODE, DEFAULT_MODE)
                .putString(PREF_KEY_TAP_EFFECT, DEFAULT_TAP_EFFECT)
                .putString(PREF_KEY_PALETTE, DEFAULT_PALETTE)
                .putString(PREF_KEY_SINGLE_COLOR, DEFAULT_SINGLE_COLOR)
                .putInt(PREF_KEY_SPEED_PERCENT, DEFAULT_SPEED_PERCENT)
                .putInt(PREF_KEY_BRIGHTNESS_PERCENT, DEFAULT_BRIGHTNESS_PERCENT)
                .putInt(PREF_KEY_WAVE_RADIUS_PERCENT, DEFAULT_WAVE_RADIUS_PERCENT)
                .putBoolean(PREF_KEY_OLED_BACKING, DEFAULT_OLED_BACKING)
                .putBoolean(PREF_KEY_BATTERY_SAVER_PAUSE, DEFAULT_BATTERY_SAVER_PAUSE)
                .putBoolean(PREF_KEY_SWIPE_TRAIL_ENABLED, DEFAULT_SWIPE_TRAIL_ENABLED)
                .putBoolean(PREF_KEY_LONG_PRESS_FULL_RGB, DEFAULT_LONG_PRESS_FULL_RGB)
                .commit();
        invalidateCache();
        return saved;
    }

    public static int clampSpeedPercent(int value) {
        return clampAndSnap(value, MIN_SPEED_PERCENT, MAX_SPEED_PERCENT, SPEED_STEP_PERCENT);
    }

    public static int clampBrightnessPercent(int value) {
        return clampAndSnap(
                value, MIN_BRIGHTNESS_PERCENT, MAX_BRIGHTNESS_PERCENT, BRIGHTNESS_STEP_PERCENT);
    }

    public static int clampWaveRadiusPercent(int value) {
        return clampAndSnap(
                value, MIN_WAVE_RADIUS_PERCENT, MAX_WAVE_RADIUS_PERCENT, WAVE_RADIUS_STEP_PERCENT);
    }

    private static int clampAndSnap(int value, int min, int max, int step) {
        int clamped = Math.max(min, Math.min(max, value));
        if (step <= 1) {
            return clamped;
        }
        int snapped = min + Math.round((clamped - min) / (float) step) * step;
        return Math.max(min, Math.min(max, snapped));
    }

    public static String normalizeMode(String mode) {
        if (MODE_TAP_WAVE.equals(mode)
                || MODE_BREATHING.equals(mode)
                || MODE_DIAGONAL_SPECTRUM.equals(mode)
                || MODE_EDGE_NEON_GLOW.equals(mode)
                || MODE_STATIC_NEO.equals(mode)
                || MODE_NEO_WAVE.equals(mode)) {
            return mode;
        }
        return DEFAULT_MODE;
    }

    public static String normalizeTapEffect(String tapEffect) {
        if (TAP_RADIAL_WAVE.equals(tapEffect)
                || TAP_NEON_BURST.equals(tapEffect)
                || TAP_ROW_COL_CROSS.equals(tapEffect)
                || TAP_WAVE_AND_BURST.equals(tapEffect)
                || TAP_OFF.equals(tapEffect)) {
            return tapEffect;
        }
        return DEFAULT_TAP_EFFECT;
    }

    public static String normalizePalette(String palette) {
        if (PALETTE_CYBER_NEO.equals(palette)
                || PALETTE_HYPER_PLASMA.equals(palette)
                || PALETTE_EMERALD_MATRIX.equals(palette)
                || PALETTE_SOLAR_FLARE.equals(palette)
                || PALETTE_SINGLE_NEON.equals(palette)
                || PALETTE_NEO_RAINBOW.equals(palette)) {
            return palette;
        }
        return DEFAULT_PALETTE;
    }

    public static String normalizeSingleColor(String colorHex) {
        if (colorHex == null) {
            return DEFAULT_SINGLE_COLOR;
        }
        String trimmed = colorHex.trim().toUpperCase(java.util.Locale.US);
        if (SINGLE_COLOR_CYAN.equals(trimmed)
                || SINGLE_COLOR_MAGENTA.equals(trimmed)
                || SINGLE_COLOR_LIME.equals(trimmed)
                || SINGLE_COLOR_BLUE.equals(trimmed)
                || SINGLE_COLOR_CRIMSON.equals(trimmed)
                || SINGLE_COLOR_GOLD.equals(trimmed)) {
            return trimmed;
        }
        if (trimmed.matches("#[0-9A-F]{6}")) {
            return trimmed;
        }
        return DEFAULT_SINGLE_COLOR;
    }

    public static int parseColorSafe(String hex, int fallbackColor) {
        if (hex == null || hex.isEmpty()) {
            return fallbackColor;
        }
        try {
            return Color.parseColor(hex.trim());
        } catch (Throwable ignored) {
            return fallbackColor;
        }
    }

    public static String formatSpeedMultiplier(int speedPercent) {
        int clamped = clampSpeedPercent(speedPercent);
        float mult = clamped / 100f;
        return String.format(java.util.Locale.US, "%.2fx", mult);
    }
}
