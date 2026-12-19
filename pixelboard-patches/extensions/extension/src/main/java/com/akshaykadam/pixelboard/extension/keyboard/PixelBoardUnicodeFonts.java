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
import android.text.InputType;
import android.view.inputmethod.EditorInfo;

import com.akshaykadam.pixelboard.extension.settings.GboardPatchesSettings;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Offline Stylish Unicode Font Switcher for PixelBoard.
 * Maps ASCII Latin letters (A-Z, a-z) across 13 distinct Unicode styles while leaving
 * digits, punctuation, whitespace, emojis, and non-Latin scripts untouched.
 */
public final class PixelBoardUnicodeFonts {
    public static final String PREF_KEY_UNICODE_FONT_STYLE = "pref_pb_unicode_font_style";

    public static final String STYLE_NORMAL = "normal";
    public static final String STYLE_BOLD = "bold";
    public static final String STYLE_ITALIC = "italic";
    public static final String STYLE_BOLD_ITALIC = "bold_italic";
    public static final String STYLE_SCRIPT = "script";
    public static final String STYLE_FRAKTUR = "fraktur";
    public static final String STYLE_MONOSPACE = "monospace";
    public static final String STYLE_DOUBLE_STRUCK = "double_struck";
    public static final String STYLE_SANS_BOLD = "sans_bold";
    public static final String STYLE_SMALL_CAPS = "small_caps";
    public static final String STYLE_CIRCLED = "circled";
    public static final String STYLE_SQUARED = "squared";
    public static final String STYLE_BUBBLE = "bubble";

    public static final String DEFAULT_STYLE = STYLE_NORMAL;

    private static final List<String> ALL_STYLES = Collections.unmodifiableList(Arrays.asList(
            STYLE_NORMAL,
            STYLE_BOLD,
            STYLE_ITALIC,
            STYLE_BOLD_ITALIC,
            STYLE_SCRIPT,
            STYLE_FRAKTUR,
            STYLE_MONOSPACE,
            STYLE_DOUBLE_STRUCK,
            STYLE_SANS_BOLD,
            STYLE_SMALL_CAPS,
            STYLE_CIRCLED,
            STYLE_SQUARED,
            STYLE_BUBBLE
    ));

    // Unicode Small Capitals for a..z (distinct phonetic small caps, Latin letters only).
    private static final String[] SMALL_CAPS_LOWER = new String[]{
            "\u1D00", "\u0299", "\u1D04", "\u1D05", "\u1D07", "\uA730", "\u0262", "\u029C", "\u026A",
            "\u1D0A", "\u1D0B", "\u029F", "\u1D0D", "\u0274", "\u1D0F", "\u1D18", "\u01EB", "\u0280",
            "\uA731", "\u1D1B", "\u1D1C", "\u1D20", "\u1D21", "x", "\u028F", "\u1D22"
    };

    private static volatile String cachedStyle;

    private PixelBoardUnicodeFonts() {
    }

    public static List<String> allStyleIds() {
        return ALL_STYLES;
    }

    public static void ensureDefaults(SharedPreferences preferences) {
        if (preferences == null) {
            return;
        }
        if (!preferences.contains(PREF_KEY_UNICODE_FONT_STYLE)) {
            preferences.edit().putString(PREF_KEY_UNICODE_FONT_STYLE, DEFAULT_STYLE).apply();
        }
    }

    public static void invalidateCache() {
        cachedStyle = null;
    }

    public static String normalizeStyle(String style) {
        if (style == null) {
            return DEFAULT_STYLE;
        }
        String trimmed = style.trim().toLowerCase(java.util.Locale.US);
        for (int i = 0; i < ALL_STYLES.size(); i++) {
            String candidate = ALL_STYLES.get(i);
            if (candidate.equals(trimmed)) {
                return candidate;
            }
        }
        return DEFAULT_STYLE;
    }

    public static String readStyle(SharedPreferences preferences) {
        if (preferences == null) {
            return DEFAULT_STYLE;
        }
        return normalizeStyle(preferences.getString(PREF_KEY_UNICODE_FONT_STYLE, DEFAULT_STYLE));
    }

    public static String getStyle(Context context) {
        String cached = cachedStyle;
        if (cached != null) {
            return cached;
        }
        if (context == null) {
            return DEFAULT_STYLE;
        }
        try {
            String value = readStyle(GboardPatchesSettings.preferences(context));
            cachedStyle = value;
            return value;
        } catch (Throwable ignored) {
            return DEFAULT_STYLE;
        }
    }

    public static boolean writeStyle(SharedPreferences preferences, String style) {
        if (preferences == null) {
            return false;
        }
        String normalized = normalizeStyle(style);
        boolean saved = preferences.edit().putString(PREF_KEY_UNICODE_FONT_STYLE, normalized).commit();
        cachedStyle = normalized;
        return saved;
    }

    public static boolean resetToNormal(SharedPreferences preferences) {
        return writeStyle(preferences, STYLE_NORMAL);
    }

    public static boolean isStyledActive(Context context) {
        return !STYLE_NORMAL.equals(getStyle(context));
    }

    public static String samplePreview(String style) {
        return transform("PixelBoard", style);
    }

    /**
     * Returns {@code true} for sensitive or structured input fields (passwords, emails, URIs,
     * numeric, phone, and date/time fields) where Stylish Unicode Fonts must automatically
     * bypass transformation so credentials and identifiers remain pure ASCII.
     */
    public static boolean shouldBypassForEditorInfo(EditorInfo editorInfo) {
        if (editorInfo == null) {
            return false;
        }
        int inputType = editorInfo.inputType;
        if (inputType == InputType.TYPE_NULL) {
            return false;
        }
        int inputClass = inputType & InputType.TYPE_MASK_CLASS;
        if (inputClass == InputType.TYPE_CLASS_NUMBER
                || inputClass == InputType.TYPE_CLASS_PHONE
                || inputClass == InputType.TYPE_CLASS_DATETIME) {
            return true;
        }
        if (inputClass == InputType.TYPE_CLASS_TEXT) {
            int variation = inputType & InputType.TYPE_MASK_VARIATION;
            return variation == InputType.TYPE_TEXT_VARIATION_PASSWORD
                    || variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                    || variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
                    || variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                    || variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS
                    || variation == InputType.TYPE_TEXT_VARIATION_URI;
        }
        return false;
    }

    /**
     * Transforms {@code input} using the active Unicode font style when appropriate for the
     * active editor, preserving original text and spans when Normal style or safety bypass applies.
     */
    public static CharSequence transformForEditor(
            CharSequence input,
            Context context,
            EditorInfo editorInfo) {
        if (input == null || input.length() == 0) {
            return input;
        }
        if (shouldBypassForEditorInfo(editorInfo)) {
            return input;
        }
        Context resolvedContext = context != null ? context : GboardPatchesSettings.resolveApplicationContext();
        String activeStyle = getStyle(resolvedContext);
        if (STYLE_NORMAL.equals(activeStyle)) {
            return input;
        }
        return transform(input, activeStyle);
    }

    /**
     * Transforms Latin A-Z / a-z characters in {@code input} using the given Unicode style id.
     * Digits, whitespace, punctuation, emojis, and non-Latin codepoints are preserved verbatim.
     */
    public static String transform(CharSequence input, String style) {
        if (input == null) {
            return "";
        }
        String resolved = normalizeStyle(style);
        String raw = input.toString();
        if (raw.isEmpty() || STYLE_NORMAL.equals(resolved)) {
            return raw;
        }
        StringBuilder sb = new StringBuilder(raw.length() * 2);
        int len = raw.length();
        for (int i = 0; i < len; ) {
            int cp = raw.codePointAt(i);
            i += Character.charCount(cp);
            if (cp >= 'A' && cp <= 'Z') {
                appendMappedUpper(sb, cp, resolved);
            } else if (cp >= 'a' && cp <= 'z') {
                appendMappedLower(sb, cp, resolved);
            } else {
                sb.appendCodePoint(cp);
            }
        }
        return sb.toString();
    }

    private static void appendMappedUpper(StringBuilder sb, int cp, String style) {
        int idx = cp - 'A';
        if (STYLE_BOLD.equals(style)) {
            sb.appendCodePoint(0x1D400 + idx);
        } else if (STYLE_ITALIC.equals(style)) {
            sb.appendCodePoint(0x1D434 + idx);
        } else if (STYLE_BOLD_ITALIC.equals(style)) {
            sb.appendCodePoint(0x1D468 + idx);
        } else if (STYLE_SCRIPT.equals(style)) {
            // Mathematical Bold Script is hole-free across A-Z and a-z.
            sb.appendCodePoint(0x1D4D0 + idx);
        } else if (STYLE_FRAKTUR.equals(style)) {
            sb.appendCodePoint(frakturUpper(cp, idx));
        } else if (STYLE_MONOSPACE.equals(style)) {
            sb.appendCodePoint(0x1D670 + idx);
        } else if (STYLE_DOUBLE_STRUCK.equals(style)) {
            sb.appendCodePoint(doubleStruckUpper(cp, idx));
        } else if (STYLE_SANS_BOLD.equals(style)) {
            sb.appendCodePoint(0x1D5D4 + idx);
        } else if (STYLE_SMALL_CAPS.equals(style)) {
            sb.appendCodePoint(cp);
        } else if (STYLE_CIRCLED.equals(style)) {
            sb.appendCodePoint(0x24B6 + idx);
        } else if (STYLE_SQUARED.equals(style)) {
            sb.appendCodePoint(0x1F130 + idx);
        } else if (STYLE_BUBBLE.equals(style)) {
            sb.appendCodePoint(0x1F150 + idx);
        } else {
            sb.appendCodePoint(cp);
        }
    }

    private static void appendMappedLower(StringBuilder sb, int cp, String style) {
        int idx = cp - 'a';
        if (STYLE_BOLD.equals(style)) {
            sb.appendCodePoint(0x1D41A + idx);
        } else if (STYLE_ITALIC.equals(style)) {
            // Mathematical Italic 'h' is U+210E (Planck constant).
            sb.appendCodePoint(cp == 'h' ? 0x210E : (0x1D44E + idx));
        } else if (STYLE_BOLD_ITALIC.equals(style)) {
            sb.appendCodePoint(0x1D482 + idx);
        } else if (STYLE_SCRIPT.equals(style)) {
            sb.appendCodePoint(0x1D4EA + idx);
        } else if (STYLE_FRAKTUR.equals(style)) {
            sb.appendCodePoint(0x1D51E + idx);
        } else if (STYLE_MONOSPACE.equals(style)) {
            sb.appendCodePoint(0x1D68A + idx);
        } else if (STYLE_DOUBLE_STRUCK.equals(style)) {
            sb.appendCodePoint(0x1D552 + idx);
        } else if (STYLE_SANS_BOLD.equals(style)) {
            sb.appendCodePoint(0x1D5EE + idx);
        } else if (STYLE_SMALL_CAPS.equals(style)) {
            sb.append(SMALL_CAPS_LOWER[idx]);
        } else if (STYLE_CIRCLED.equals(style)) {
            sb.appendCodePoint(0x24D0 + idx);
        } else if (STYLE_SQUARED.equals(style)) {
            sb.appendCodePoint(0x1F130 + idx);
        } else if (STYLE_BUBBLE.equals(style)) {
            sb.appendCodePoint(0x1F150 + idx);
        } else {
            sb.appendCodePoint(cp);
        }
    }

    private static int doubleStruckUpper(int cp, int idx) {
        switch (cp) {
            case 'C': return 0x2102;
            case 'H': return 0x210D;
            case 'N': return 0x2115;
            case 'P': return 0x2119;
            case 'Q': return 0x211A;
            case 'R': return 0x211D;
            case 'Z': return 0x2124;
            default: return 0x1D538 + idx;
        }
    }

    private static int frakturUpper(int cp, int idx) {
        switch (cp) {
            case 'C': return 0x212D;
            case 'H': return 0x210C;
            case 'I': return 0x2111;
            case 'R': return 0x211C;
            case 'Z': return 0x2128;
            default: return 0x1D504 + idx;
        }
    }
}
