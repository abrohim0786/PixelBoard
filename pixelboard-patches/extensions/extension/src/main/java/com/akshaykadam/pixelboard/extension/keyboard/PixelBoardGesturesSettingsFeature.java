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
 * PixelBoard Settings screen for the 6 Core Gestures &amp; Smart Typing toggles
 * and the 13-style Offline Stylish Unicode Fonts Switcher.
 */
public final class PixelBoardGesturesSettingsFeature implements GboardPatchesSettingsContract.Feature {
    private final Context appContext;

    public PixelBoardGesturesSettingsFeature(Context context) {
        this.appContext = context == null ? null : context.getApplicationContext();
    }

    @Override
    public String getEntryTitle() {
        return text(appContext, R.string.gboard_patches_gestures_title);
    }

    @Override
    public String getEntrySummary() {
        return text(appContext, R.string.gboard_patches_gestures_summary);
    }

    @Override
    public GboardPatchesSettingsContract.Screen buildScreen(
            GboardPatchesSettingsContract.FeatureHost host) {
        Context context = host != null && host.getContext() != null ? host.getContext() : appContext;
        SharedPreferences prefs = context == null ? null : GboardPatchesSettings.preferences(context);
        PixelBoardGesturesRuntime.ensureDefaults(prefs);
        PixelBoardUnicodeFonts.ensureDefaults(prefs);
        PixelBoardGesturesRuntime.syncToGboardPreferences(context, prefs);

        boolean swipeUpAccept = prefs == null
                ? PixelBoardGesturesRuntime.DEFAULT_SWIPE_UP_ACCEPT
                : prefs.getBoolean(PixelBoardGesturesRuntime.PREF_SWIPE_UP_ACCEPT,
                        PixelBoardGesturesRuntime.DEFAULT_SWIPE_UP_ACCEPT);
        boolean wordsAbove = prefs == null
                ? PixelBoardGesturesRuntime.DEFAULT_WORDS_ABOVE_LETTERS
                : prefs.getBoolean(PixelBoardGesturesRuntime.PREF_WORDS_ABOVE_LETTERS,
                        PixelBoardGesturesRuntime.DEFAULT_WORDS_ABOVE_LETTERS);
        boolean swipeDelete = prefs == null
                ? PixelBoardGesturesRuntime.DEFAULT_SWIPE_DELETE_WORD
                : prefs.getBoolean(PixelBoardGesturesRuntime.PREF_SWIPE_DELETE_WORD,
                        PixelBoardGesturesRuntime.DEFAULT_SWIPE_DELETE_WORD);
        boolean swipeSelectAll = prefs == null
                ? PixelBoardGesturesRuntime.DEFAULT_SWIPE_SELECT_ALL
                : prefs.getBoolean(PixelBoardGesturesRuntime.PREF_SWIPE_SELECT_ALL,
                        PixelBoardGesturesRuntime.DEFAULT_SWIPE_SELECT_ALL);
        boolean spacebarCursor = prefs == null
                ? PixelBoardGesturesRuntime.DEFAULT_SPACEBAR_CURSOR
                : prefs.getBoolean(PixelBoardGesturesRuntime.PREF_SPACEBAR_CURSOR,
                        PixelBoardGesturesRuntime.DEFAULT_SPACEBAR_CURSOR);
        boolean autoEmoji = prefs == null
                ? PixelBoardGesturesRuntime.DEFAULT_AUTO_EMOJI_SUGGEST
                : prefs.getBoolean(PixelBoardGesturesRuntime.PREF_AUTO_EMOJI_SUGGEST,
                        PixelBoardGesturesRuntime.DEFAULT_AUTO_EMOJI_SUGGEST);

        String activeFont = PixelBoardUnicodeFonts.readStyle(prefs);

        List<GboardPatchesSettingsContract.Row> gestureRows = Arrays.asList(
                new GboardPatchesSettingsContract.ToggleRow(
                        text(context, R.string.gboard_patches_gestures_swipe_up_accept_title),
                        text(context, R.string.gboard_patches_gestures_swipe_up_accept_summary),
                        true,
                        swipeUpAccept,
                        value -> {
                            PixelBoardGesturesRuntime.writeSwipeUpAccept(prefs, value);
                            GboardNeoRgbRuntime.refreshAttachedOverlays();
                        }),
                new GboardPatchesSettingsContract.ToggleRow(
                        text(context, R.string.gboard_patches_gestures_words_above_title),
                        text(context, R.string.gboard_patches_gestures_words_above_summary),
                        true,
                        wordsAbove,
                        value -> {
                            PixelBoardGesturesRuntime.writeWordsAboveLetters(prefs, value);
                            GboardNeoRgbRuntime.refreshWordOverlaysOnActiveViews();
                            GboardNeoRgbRuntime.refreshAttachedOverlays();
                        }),
                new GboardPatchesSettingsContract.ToggleRow(
                        text(context, R.string.gboard_patches_gestures_swipe_delete_title),
                        text(context, R.string.gboard_patches_gestures_swipe_delete_summary),
                        true,
                        swipeDelete,
                        value -> {
                            PixelBoardGesturesRuntime.writeSwipeDeleteWord(prefs, value);
                            PixelBoardGesturesRuntime.syncToGboardPreferences(context, prefs);
                            GboardNeoRgbRuntime.refreshAttachedOverlays();
                        }),
                new GboardPatchesSettingsContract.ToggleRow(
                        text(context, R.string.gboard_patches_gestures_swipe_select_all_title),
                        text(context, R.string.gboard_patches_gestures_swipe_select_all_summary),
                        true,
                        swipeSelectAll,
                        value -> {
                            PixelBoardGesturesRuntime.writeSwipeSelectAll(prefs, value);
                            GboardNeoRgbRuntime.refreshAttachedOverlays();
                        }),
                new GboardPatchesSettingsContract.ToggleRow(
                        text(context, R.string.gboard_patches_gestures_spacebar_cursor_title),
                        text(context, R.string.gboard_patches_gestures_spacebar_cursor_summary),
                        true,
                        spacebarCursor,
                        value -> {
                            PixelBoardGesturesRuntime.writeSpacebarCursor(prefs, value);
                            PixelBoardGesturesRuntime.syncToGboardPreferences(context, prefs);
                            GboardNeoRgbRuntime.refreshAttachedOverlays();
                        }),
                new GboardPatchesSettingsContract.ToggleRow(
                        text(context, R.string.gboard_patches_gestures_auto_emoji_title),
                        text(context, R.string.gboard_patches_gestures_auto_emoji_summary),
                        true,
                        autoEmoji,
                        value -> {
                            PixelBoardGesturesRuntime.writeAutoEmojiSuggest(prefs, value);
                            PixelBoardGesturesRuntime.syncToGboardPreferences(context, prefs);
                        })
        );

        String sampleString = PixelBoardUnicodeFonts.transform("PixelBoard 123!", activeFont);
        List<GboardPatchesSettingsContract.Row> fontRows = Arrays.asList(
                new GboardPatchesSettingsContract.SelectorRow(
                        text(context, R.string.gboard_patches_fonts_style_title),
                        text(context, R.string.gboard_patches_fonts_style_summary),
                        fontLabel(context, activeFont),
                        true,
                        () -> showFontStyleDialog(host, context, prefs, activeFont)),
                new GboardPatchesSettingsContract.DetailRow(
                        text(context, R.string.gboard_patches_fonts_preview_title),
                        sampleString,
                        true),
                new GboardPatchesSettingsContract.CommandRow(
                        text(context, R.string.gboard_patches_fonts_reset_title),
                        text(context, R.string.gboard_patches_fonts_reset_summary),
                        !PixelBoardUnicodeFonts.STYLE_NORMAL.equals(activeFont),
                        () -> {
                            PixelBoardUnicodeFonts.resetToNormal(prefs);
                            GboardPatchesSettingsContract.refresh(host);
                        })
        );

        List<GboardPatchesSettingsContract.Section> sections =
                new ArrayList<GboardPatchesSettingsContract.Section>(2);
        sections.add(new GboardPatchesSettingsContract.Section(
                text(context, R.string.gboard_patches_gestures_section_gestures),
                gestureRows));
        sections.add(new GboardPatchesSettingsContract.Section(
                text(context, R.string.gboard_patches_gestures_section_fonts),
                fontRows));

        return new GboardPatchesSettingsContract.Screen(
                text(context, R.string.gboard_patches_gestures_title),
                text(context, R.string.gboard_patches_header_badge),
                text(context, R.string.gboard_patches_gestures_title),
                text(context, R.string.gboard_patches_gestures_header_summary),
                Collections.emptyList(),
                sections);
    }

    private static void showFontStyleDialog(
            GboardPatchesSettingsContract.FeatureHost host,
            Context context,
            SharedPreferences prefs,
            String currentStyle) {
        List<String> styles = PixelBoardUnicodeFonts.allStyleIds();
        String[] values = styles.toArray(new String[styles.size()]);
        String[] labels = new String[values.length];
        for (int i = 0; i < values.length; i++) {
            String styleId = values[i];
            labels[i] = fontLabel(context, styleId)
                    + "  (" + PixelBoardUnicodeFonts.samplePreview(styleId) + ")";
        }
        GboardPatchesSettingsContract.showChoiceDialog(
                host,
                text(context, R.string.gboard_patches_fonts_style_title),
                labels,
                values,
                currentStyle,
                null,
                null,
                selected -> {
                    PixelBoardUnicodeFonts.writeStyle(prefs, selected);
                    GboardPatchesSettingsContract.refresh(host);
                });
    }

    public static String formatHomeSummaryBadge(Context context, SharedPreferences prefs) {
        String activeFont = PixelBoardUnicodeFonts.readStyle(prefs);
        int enabledCount = PixelBoardGesturesRuntime.countEnabledGestures(prefs);
        return GboardSettingsText.format(
                context,
                R.string.gboard_patches_gestures_badge,
                fontLabel(context, activeFont),
                enabledCount);
    }

    public static String fontLabel(Context context, String styleId) {
        if (PixelBoardUnicodeFonts.STYLE_BOLD.equals(styleId)) {
            return text(context, R.string.gboard_patches_font_bold);
        }
        if (PixelBoardUnicodeFonts.STYLE_ITALIC.equals(styleId)) {
            return text(context, R.string.gboard_patches_font_italic);
        }
        if (PixelBoardUnicodeFonts.STYLE_BOLD_ITALIC.equals(styleId)) {
            return text(context, R.string.gboard_patches_font_bold_italic);
        }
        if (PixelBoardUnicodeFonts.STYLE_SCRIPT.equals(styleId)) {
            return text(context, R.string.gboard_patches_font_script);
        }
        if (PixelBoardUnicodeFonts.STYLE_FRAKTUR.equals(styleId)) {
            return text(context, R.string.gboard_patches_font_fraktur);
        }
        if (PixelBoardUnicodeFonts.STYLE_MONOSPACE.equals(styleId)) {
            return text(context, R.string.gboard_patches_font_monospace);
        }
        if (PixelBoardUnicodeFonts.STYLE_DOUBLE_STRUCK.equals(styleId)) {
            return text(context, R.string.gboard_patches_font_double_struck);
        }
        if (PixelBoardUnicodeFonts.STYLE_SANS_BOLD.equals(styleId)) {
            return text(context, R.string.gboard_patches_font_sans_bold);
        }
        if (PixelBoardUnicodeFonts.STYLE_SMALL_CAPS.equals(styleId)) {
            return text(context, R.string.gboard_patches_font_small_caps);
        }
        if (PixelBoardUnicodeFonts.STYLE_CIRCLED.equals(styleId)) {
            return text(context, R.string.gboard_patches_font_circled);
        }
        if (PixelBoardUnicodeFonts.STYLE_SQUARED.equals(styleId)) {
            return text(context, R.string.gboard_patches_font_squared);
        }
        if (PixelBoardUnicodeFonts.STYLE_BUBBLE.equals(styleId)) {
            return text(context, R.string.gboard_patches_font_bubble);
        }
        return text(context, R.string.gboard_patches_font_normal);
    }

    private static String text(Context context, int resId) {
        return GboardSettingsText.get(context, resId);
    }
}
