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

import com.akshaykadam.pixelboard.extension.R;
import com.akshaykadam.pixelboard.extension.settings.GboardPatchesSettings;
import com.akshaykadam.pixelboard.extension.settings.GboardPatchesSettingsContract;
import com.akshaykadam.pixelboard.extension.settings.GboardSettingsText;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Interactive settings screen for PixelBoard's Neo RGB LED keyboard theme,
 * reactive tap wave animations, color palettes, and custom animation speed slider.
 */
public final class GboardNeoRgbSettingsFeature implements GboardPatchesSettingsContract.Feature {
    private final Context appContext;

    public GboardNeoRgbSettingsFeature(Context context) {
        this.appContext = context == null ? null : context.getApplicationContext();
    }

    @Override
    public String getEntryTitle() {
        return text(appContext, R.string.gboard_patches_neo_rgb_title);
    }

    @Override
    public String getEntrySummary() {
        return text(appContext, R.string.gboard_patches_neo_rgb_summary);
    }

    @Override
    public GboardPatchesSettingsContract.Screen buildScreen(
            GboardPatchesSettingsContract.FeatureHost host) {
        Context context = host != null && host.getContext() != null ? host.getContext() : appContext;
        SharedPreferences prefs = context == null ? null : GboardPatchesSettings.preferences(context);
        GboardNeoRgbSettings.ensureDefaults(prefs);

        boolean enabled = GboardNeoRgbSettings.readEnabled(prefs);
        String mode = GboardNeoRgbSettings.readMode(prefs);
        String tapEffect = GboardNeoRgbSettings.readTapEffect(prefs);
        String palette = GboardNeoRgbSettings.readPalette(prefs);
        String singleColor = GboardNeoRgbSettings.readSingleColor(prefs);
        int speedPercent = GboardNeoRgbSettings.readSpeedPercent(prefs);
        int brightnessPercent = GboardNeoRgbSettings.readBrightnessPercent(prefs);
        int waveRadiusPercent = GboardNeoRgbSettings.readWaveRadiusPercent(prefs);
        boolean oledBacking = GboardNeoRgbSettings.readOledBacking(prefs);
        boolean batterySaverPause = GboardNeoRgbSettings.readBatterySaverPause(prefs);
        boolean swipeTrailEnabled = GboardNeoRgbSettings.readSwipeTrailEnabled(prefs);
        boolean longPressFullRgb = GboardNeoRgbSettings.readLongPressFullRgbEnabled(prefs);

        List<GboardPatchesSettingsContract.Section> sections =
                new ArrayList<GboardPatchesSettingsContract.Section>();

        // 1. Live Interactive Preview Card
        sections.add(new GboardPatchesSettingsContract.Section(
                text(context, R.string.gboard_patches_neo_rgb_section_preview),
                Collections.singletonList(new GboardPatchesSettingsContract.NeoRgbPreviewRow(
                        text(context, R.string.gboard_patches_neo_rgb_preview_title),
                        text(context, R.string.gboard_patches_neo_rgb_preview_summary),
                        true))));

        // 2. Master Toggle
        sections.add(new GboardPatchesSettingsContract.Section(
                null,
                Collections.singletonList(new GboardPatchesSettingsContract.ToggleRow(
                        text(context, R.string.gboard_patches_neo_rgb_enabled_title),
                        text(context, R.string.gboard_patches_neo_rgb_enabled_summary),
                        true,
                        enabled,
                        value -> {
                            GboardNeoRgbSettings.writeEnabled(prefs, value);
                            GboardNeoRgbRuntime.refreshAttachedOverlays();
                            GboardPatchesSettingsContract.refresh(host);
                        }))));

        // 3. Appearance (Mode, Tap Wave Animation, Color Palette, Optional Single Neon Color)
        List<GboardPatchesSettingsContract.Row> appearanceRows =
                new ArrayList<GboardPatchesSettingsContract.Row>();
        appearanceRows.add(new GboardPatchesSettingsContract.SelectorRow(
                text(context, R.string.gboard_patches_neo_rgb_mode_title),
                text(context, R.string.gboard_patches_neo_rgb_mode_summary),
                modeLabel(context, mode),
                enabled,
                () -> showModeDialog(host, context, prefs, mode)));

        appearanceRows.add(new GboardPatchesSettingsContract.SelectorRow(
                text(context, R.string.gboard_patches_neo_rgb_tap_effect_title),
                text(context, R.string.gboard_patches_neo_rgb_tap_effect_summary),
                tapEffectLabel(context, tapEffect),
                enabled,
                () -> showTapEffectDialog(host, context, prefs, tapEffect)));

        appearanceRows.add(new GboardPatchesSettingsContract.ToggleRow(
                text(context, R.string.gboard_patches_neo_rgb_swipe_trail_title),
                text(context, R.string.gboard_patches_neo_rgb_swipe_trail_summary),
                true,
                swipeTrailEnabled,
                value -> {
                    GboardNeoRgbSettings.writeSwipeTrailEnabled(prefs, value);
                    GboardNeoRgbRuntime.refreshAttachedOverlays();
                }));

        appearanceRows.add(new GboardPatchesSettingsContract.ToggleRow(
                text(context, R.string.gboard_patches_neo_rgb_long_press_title),
                text(context, R.string.gboard_patches_neo_rgb_long_press_summary),
                true,
                longPressFullRgb,
                value -> {
                    GboardNeoRgbSettings.writeLongPressFullRgbEnabled(prefs, value);
                    GboardNeoRgbRuntime.refreshAttachedOverlays();
                }));

        appearanceRows.add(new GboardPatchesSettingsContract.SelectorRow(
                text(context, R.string.gboard_patches_neo_rgb_palette_title),
                text(context, R.string.gboard_patches_neo_rgb_palette_summary),
                paletteLabel(context, palette),
                enabled,
                () -> showPaletteDialog(host, context, prefs, palette)));

        if (GboardNeoRgbSettings.PALETTE_SINGLE_NEON.equals(palette)) {
            appearanceRows.add(new GboardPatchesSettingsContract.SelectorRow(
                    text(context, R.string.gboard_patches_neo_rgb_single_color_title),
                    text(context, R.string.gboard_patches_neo_rgb_single_color_summary),
                    singleColorLabel(context, singleColor),
                    enabled,
                    () -> showSingleColorDialog(host, context, prefs, singleColor)));
        }

        sections.add(new GboardPatchesSettingsContract.Section(
                text(context, R.string.gboard_patches_neo_rgb_section_appearance),
                appearanceRows));

        // 4. Speed & Glow Sliders
        List<GboardPatchesSettingsContract.Row> controlRows =
                new ArrayList<GboardPatchesSettingsContract.Row>();
        controlRows.add(new GboardPatchesSettingsContract.SliderRow(
                text(context, R.string.gboard_patches_neo_rgb_speed_title),
                text(context, R.string.gboard_patches_neo_rgb_speed_summary),
                enabled,
                GboardNeoRgbSettings.MIN_SPEED_PERCENT,
                GboardNeoRgbSettings.MAX_SPEED_PERCENT,
                GboardNeoRgbSettings.SPEED_STEP_PERCENT,
                speedPercent,
                GboardNeoRgbSettings::formatSpeedMultiplier,
                liveValue -> {
                    GboardNeoRgbSettings.writeSpeedPercent(prefs, liveValue);
                    GboardNeoRgbRuntime.refreshAttachedOverlays();
                },
                finalValue -> {
                    GboardNeoRgbSettings.writeSpeedPercent(prefs, finalValue);
                    GboardNeoRgbRuntime.refreshAttachedOverlays();
                }));

        controlRows.add(new GboardPatchesSettingsContract.SliderRow(
                text(context, R.string.gboard_patches_neo_rgb_brightness_title),
                text(context, R.string.gboard_patches_neo_rgb_brightness_summary),
                enabled,
                GboardNeoRgbSettings.MIN_BRIGHTNESS_PERCENT,
                GboardNeoRgbSettings.MAX_BRIGHTNESS_PERCENT,
                GboardNeoRgbSettings.BRIGHTNESS_STEP_PERCENT,
                brightnessPercent,
                value -> value + "%",
                liveValue -> {
                    GboardNeoRgbSettings.writeBrightnessPercent(prefs, liveValue);
                    GboardNeoRgbRuntime.refreshAttachedOverlays();
                },
                finalValue -> {
                    GboardNeoRgbSettings.writeBrightnessPercent(prefs, finalValue);
                    GboardNeoRgbRuntime.refreshAttachedOverlays();
                }));

        controlRows.add(new GboardPatchesSettingsContract.SliderRow(
                text(context, R.string.gboard_patches_neo_rgb_wave_radius_title),
                text(context, R.string.gboard_patches_neo_rgb_wave_radius_summary),
                enabled,
                GboardNeoRgbSettings.MIN_WAVE_RADIUS_PERCENT,
                GboardNeoRgbSettings.MAX_WAVE_RADIUS_PERCENT,
                GboardNeoRgbSettings.WAVE_RADIUS_STEP_PERCENT,
                waveRadiusPercent,
                value -> value + "%",
                liveValue -> {
                    GboardNeoRgbSettings.writeWaveRadiusPercent(prefs, liveValue);
                    GboardNeoRgbRuntime.refreshAttachedOverlays();
                },
                finalValue -> {
                    GboardNeoRgbSettings.writeWaveRadiusPercent(prefs, finalValue);
                    GboardNeoRgbRuntime.refreshAttachedOverlays();
                }));

        sections.add(new GboardPatchesSettingsContract.Section(
                text(context, R.string.gboard_patches_neo_rgb_section_controls),
                controlRows));

        // 5. Performance & Surface
        List<GboardPatchesSettingsContract.Row> performanceRows = Arrays.asList(
                new GboardPatchesSettingsContract.ToggleRow(
                        text(context, R.string.gboard_patches_neo_rgb_oled_backing_title),
                        text(context, R.string.gboard_patches_neo_rgb_oled_backing_summary),
                        enabled,
                        oledBacking,
                        value -> {
                            GboardNeoRgbSettings.writeOledBacking(prefs, value);
                            GboardNeoRgbRuntime.refreshAttachedOverlays();
                        }),
                new GboardPatchesSettingsContract.ToggleRow(
                        text(context, R.string.gboard_patches_neo_rgb_battery_saver_title),
                        text(context, R.string.gboard_patches_neo_rgb_battery_saver_summary),
                        enabled,
                        batterySaverPause,
                        value -> {
                            GboardNeoRgbSettings.writeBatterySaverPause(prefs, value);
                            GboardNeoRgbRuntime.refreshAttachedOverlays();
                        }),
                new GboardPatchesSettingsContract.CommandRow(
                        text(context, R.string.gboard_patches_neo_rgb_reset_title),
                        text(context, R.string.gboard_patches_neo_rgb_reset_summary),
                        true,
                        () -> {
                            GboardNeoRgbSettings.resetDefaults(prefs);
                            GboardNeoRgbRuntime.refreshAttachedOverlays();
                            GboardPatchesSettingsContract.refresh(host);
                        }));

        sections.add(new GboardPatchesSettingsContract.Section(
                text(context, R.string.gboard_patches_neo_rgb_section_performance),
                performanceRows));

        return new GboardPatchesSettingsContract.Screen(
                text(context, R.string.gboard_patches_neo_rgb_title),
                text(context, R.string.gboard_patches_header_badge),
                text(context, R.string.gboard_patches_neo_rgb_title),
                text(context, R.string.gboard_patches_neo_rgb_header_summary),
                Collections.emptyList(),
                sections);
    }

    private static void showModeDialog(
            GboardPatchesSettingsContract.FeatureHost host,
            Context context,
            SharedPreferences prefs,
            String currentValue) {
        String[] values = new String[] {
                GboardNeoRgbSettings.MODE_NEO_WAVE,
                GboardNeoRgbSettings.MODE_TAP_WAVE,
                GboardNeoRgbSettings.MODE_BREATHING,
                GboardNeoRgbSettings.MODE_DIAGONAL_SPECTRUM,
                GboardNeoRgbSettings.MODE_EDGE_NEON_GLOW,
                GboardNeoRgbSettings.MODE_STATIC_NEO
        };
        String[] labels = new String[values.length];
        for (int i = 0; i < values.length; i++) {
            labels[i] = modeLabel(context, values[i]);
        }
        GboardPatchesSettingsContract.showChoiceDialog(
                host,
                text(context, R.string.gboard_patches_neo_rgb_mode_title),
                labels,
                values,
                currentValue,
                null,
                null,
                selected -> {
                    GboardNeoRgbSettings.writeMode(prefs, selected);
                    GboardNeoRgbRuntime.refreshAttachedOverlays();
                    GboardPatchesSettingsContract.refresh(host);
                });
    }

    private static void showTapEffectDialog(
            GboardPatchesSettingsContract.FeatureHost host,
            Context context,
            SharedPreferences prefs,
            String currentValue) {
        String[] values = new String[] {
                GboardNeoRgbSettings.TAP_RADIAL_WAVE,
                GboardNeoRgbSettings.TAP_NEON_BURST,
                GboardNeoRgbSettings.TAP_ROW_COL_CROSS,
                GboardNeoRgbSettings.TAP_WAVE_AND_BURST,
                GboardNeoRgbSettings.TAP_OFF
        };
        String[] labels = new String[values.length];
        for (int i = 0; i < values.length; i++) {
            labels[i] = tapEffectLabel(context, values[i]);
        }
        GboardPatchesSettingsContract.showChoiceDialog(
                host,
                text(context, R.string.gboard_patches_neo_rgb_tap_effect_title),
                labels,
                values,
                currentValue,
                null,
                null,
                selected -> {
                    GboardNeoRgbSettings.writeTapEffect(prefs, selected);
                    GboardNeoRgbRuntime.refreshAttachedOverlays();
                    GboardPatchesSettingsContract.refresh(host);
                });
    }

    private static void showPaletteDialog(
            GboardPatchesSettingsContract.FeatureHost host,
            Context context,
            SharedPreferences prefs,
            String currentValue) {
        String[] values = new String[] {
                GboardNeoRgbSettings.PALETTE_NEO_RAINBOW,
                GboardNeoRgbSettings.PALETTE_CYBER_NEO,
                GboardNeoRgbSettings.PALETTE_HYPER_PLASMA,
                GboardNeoRgbSettings.PALETTE_EMERALD_MATRIX,
                GboardNeoRgbSettings.PALETTE_SOLAR_FLARE,
                GboardNeoRgbSettings.PALETTE_SINGLE_NEON
        };
        String[] labels = new String[values.length];
        for (int i = 0; i < values.length; i++) {
            labels[i] = paletteLabel(context, values[i]);
        }
        GboardPatchesSettingsContract.showChoiceDialog(
                host,
                text(context, R.string.gboard_patches_neo_rgb_palette_title),
                labels,
                values,
                currentValue,
                null,
                null,
                selected -> {
                    GboardNeoRgbSettings.writePalette(prefs, selected);
                    GboardNeoRgbRuntime.refreshAttachedOverlays();
                    GboardPatchesSettingsContract.refresh(host);
                });
    }

    private static void showSingleColorDialog(
            GboardPatchesSettingsContract.FeatureHost host,
            Context context,
            SharedPreferences prefs,
            String currentValue) {
        String[] values = new String[] {
                GboardNeoRgbSettings.SINGLE_COLOR_CYAN,
                GboardNeoRgbSettings.SINGLE_COLOR_MAGENTA,
                GboardNeoRgbSettings.SINGLE_COLOR_LIME,
                GboardNeoRgbSettings.SINGLE_COLOR_BLUE,
                GboardNeoRgbSettings.SINGLE_COLOR_CRIMSON,
                GboardNeoRgbSettings.SINGLE_COLOR_GOLD
        };
        String[] labels = new String[values.length];
        for (int i = 0; i < values.length; i++) {
            labels[i] = singleColorLabel(context, values[i]);
        }
        GboardPatchesSettingsContract.showChoiceDialog(
                host,
                text(context, R.string.gboard_patches_neo_rgb_single_color_title),
                labels,
                values,
                currentValue,
                null,
                null,
                selected -> {
                    GboardNeoRgbSettings.writeSingleColor(prefs, selected);
                    GboardNeoRgbRuntime.refreshAttachedOverlays();
                    GboardPatchesSettingsContract.refresh(host);
                });
    }

    static String modeLabel(Context context, String mode) {
        if (GboardNeoRgbSettings.MODE_TAP_WAVE.equals(mode)) {
            return text(context, R.string.gboard_patches_neo_rgb_mode_tap_wave);
        }
        if (GboardNeoRgbSettings.MODE_BREATHING.equals(mode)) {
            return text(context, R.string.gboard_patches_neo_rgb_mode_breathing);
        }
        if (GboardNeoRgbSettings.MODE_DIAGONAL_SPECTRUM.equals(mode)) {
            return text(context, R.string.gboard_patches_neo_rgb_mode_diagonal_spectrum);
        }
        if (GboardNeoRgbSettings.MODE_EDGE_NEON_GLOW.equals(mode)) {
            return text(context, R.string.gboard_patches_neo_rgb_mode_edge_neon_glow);
        }
        if (GboardNeoRgbSettings.MODE_STATIC_NEO.equals(mode)) {
            return text(context, R.string.gboard_patches_neo_rgb_mode_static_neo);
        }
        return text(context, R.string.gboard_patches_neo_rgb_mode_neo_wave);
    }

    static String tapEffectLabel(Context context, String tapEffect) {
        if (GboardNeoRgbSettings.TAP_RADIAL_WAVE.equals(tapEffect)) {
            return text(context, R.string.gboard_patches_neo_rgb_tap_radial_wave);
        }
        if (GboardNeoRgbSettings.TAP_NEON_BURST.equals(tapEffect)) {
            return text(context, R.string.gboard_patches_neo_rgb_tap_neon_burst);
        }
        if (GboardNeoRgbSettings.TAP_ROW_COL_CROSS.equals(tapEffect)) {
            return text(context, R.string.gboard_patches_neo_rgb_tap_row_col_cross);
        }
        if (GboardNeoRgbSettings.TAP_OFF.equals(tapEffect)) {
            return text(context, R.string.gboard_patches_neo_rgb_tap_off);
        }
        return text(context, R.string.gboard_patches_neo_rgb_tap_wave_and_burst);
    }

    static String paletteLabel(Context context, String palette) {
        if (GboardNeoRgbSettings.PALETTE_CYBER_NEO.equals(palette)) {
            return text(context, R.string.gboard_patches_neo_rgb_palette_cyber_neo);
        }
        if (GboardNeoRgbSettings.PALETTE_HYPER_PLASMA.equals(palette)) {
            return text(context, R.string.gboard_patches_neo_rgb_palette_hyper_plasma);
        }
        if (GboardNeoRgbSettings.PALETTE_EMERALD_MATRIX.equals(palette)) {
            return text(context, R.string.gboard_patches_neo_rgb_palette_emerald_matrix);
        }
        if (GboardNeoRgbSettings.PALETTE_SOLAR_FLARE.equals(palette)) {
            return text(context, R.string.gboard_patches_neo_rgb_palette_solar_flare);
        }
        if (GboardNeoRgbSettings.PALETTE_SINGLE_NEON.equals(palette)) {
            return text(context, R.string.gboard_patches_neo_rgb_palette_single_neon);
        }
        return text(context, R.string.gboard_patches_neo_rgb_palette_neo_rainbow);
    }

    static String singleColorLabel(Context context, String colorHex) {
        if (GboardNeoRgbSettings.SINGLE_COLOR_MAGENTA.equals(colorHex)) {
            return text(context, R.string.gboard_patches_neo_rgb_color_magenta);
        }
        if (GboardNeoRgbSettings.SINGLE_COLOR_LIME.equals(colorHex)) {
            return text(context, R.string.gboard_patches_neo_rgb_color_lime);
        }
        if (GboardNeoRgbSettings.SINGLE_COLOR_BLUE.equals(colorHex)) {
            return text(context, R.string.gboard_patches_neo_rgb_color_blue);
        }
        if (GboardNeoRgbSettings.SINGLE_COLOR_CRIMSON.equals(colorHex)) {
            return text(context, R.string.gboard_patches_neo_rgb_color_crimson);
        }
        if (GboardNeoRgbSettings.SINGLE_COLOR_GOLD.equals(colorHex)) {
            return text(context, R.string.gboard_patches_neo_rgb_color_gold);
        }
        return text(context, R.string.gboard_patches_neo_rgb_color_cyan);
    }

    private static String text(Context context, int resId) {
        return GboardSettingsText.get(context, resId);
    }
}
