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
import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.ExtractedTextRequest;
import android.view.inputmethod.InputConnection;

import com.akshaykadam.pixelboard.extension.settings.GboardPatchesSettings;

/**
 * Preferences & pure gesture classification runtime for PixelBoard's
 * 6 core gestures & smart suggestions without interfering with Glide Typing.
 */
public final class PixelBoardGesturesRuntime {
    public static final String PREF_SWIPE_UP_ACCEPT = "pref_pb_swipe_up_accept";
    public static final String PREF_WORDS_ABOVE_LETTERS = "pref_pb_words_above_letters";
    public static final String PREF_SWIPE_DELETE_WORD = "pref_pb_swipe_delete_word";
    public static final String PREF_SWIPE_SELECT_ALL = "pref_pb_swipe_select_all";
    public static final String PREF_SPACEBAR_CURSOR = "pref_pb_spacebar_cursor";
    public static final String PREF_AUTO_EMOJI_SUGGEST = "pref_pb_auto_emoji_suggest";

    public static final boolean DEFAULT_SWIPE_UP_ACCEPT = true;
    public static final boolean DEFAULT_WORDS_ABOVE_LETTERS = false;
    public static final boolean DEFAULT_SWIPE_DELETE_WORD = true;
    public static final boolean DEFAULT_SWIPE_SELECT_ALL = true;
    public static final boolean DEFAULT_SPACEBAR_CURSOR = true;
    public static final boolean DEFAULT_AUTO_EMOJI_SUGGEST = true;

    public static final float SWIPE_UP_THRESHOLD_DP = 32f;
    public static final float SWIPE_UP_VERTICAL_DOMINANCE = 1.05f;
    public static final float HORIZONTAL_BAND_DP = 40f;
    public static final float SWIPE_DELETE_THRESHOLD_DP = 65f;
    public static final float SWIPE_SELECT_ALL_THRESHOLD_DP = 75f;
    public static final float HORIZONTAL_DOMINANCE_RATIO = 1.5f;
    public static final float SPACEBAR_CURSOR_ENGAGE_DP = 27f;

    public enum GestureOrigin {
        KEY,
        BACKSPACE,
        SPACE
    }

    public enum GestureAction {
        NONE,
        SWIPE_UP_ACCEPT_LEFT,
        SWIPE_UP_ACCEPT_CENTER,
        SWIPE_UP_ACCEPT_RIGHT,
        SWIPE_DELETE_WORD,
        SWIPE_SELECT_ALL,
        SPACEBAR_CURSOR,
        GLIDE_TYPING
    }

    public static final class GestureConfig {
        public final boolean swipeUpAccept;
        public final boolean swipeDeleteWord;
        public final boolean swipeSelectAll;
        public final boolean spacebarCursor;

        public GestureConfig(boolean swipeUpAccept, boolean swipeDeleteWord,
                boolean swipeSelectAll, boolean spacebarCursor) {
            this.swipeUpAccept = swipeUpAccept;
            this.swipeDeleteWord = swipeDeleteWord;
            this.swipeSelectAll = swipeSelectAll;
            this.spacebarCursor = spacebarCursor;
        }
    }

    private static volatile Boolean cachedSwipeUpAccept;
    private static volatile Boolean cachedWordsAboveLetters;
    private static volatile Boolean cachedSwipeDeleteWord;
    private static volatile Boolean cachedSwipeSelectAll;
    private static volatile Boolean cachedSpacebarCursor;
    private static volatile Boolean cachedAutoEmojiSuggest;

    private PixelBoardGesturesRuntime() {
    }

    public static void ensureDefaults(SharedPreferences preferences) {
        if (preferences == null) {
            return;
        }
        SharedPreferences.Editor editor = null;
        if (!preferences.contains(PREF_SWIPE_UP_ACCEPT)) {
            editor = edit(editor, preferences).putBoolean(PREF_SWIPE_UP_ACCEPT, DEFAULT_SWIPE_UP_ACCEPT);
        }
        if (!preferences.contains(PREF_WORDS_ABOVE_LETTERS)) {
            editor = edit(editor, preferences).putBoolean(PREF_WORDS_ABOVE_LETTERS, DEFAULT_WORDS_ABOVE_LETTERS);
        }
        if (!preferences.contains(PREF_SWIPE_DELETE_WORD)) {
            editor = edit(editor, preferences).putBoolean(PREF_SWIPE_DELETE_WORD, DEFAULT_SWIPE_DELETE_WORD);
        }
        if (!preferences.contains(PREF_SWIPE_SELECT_ALL)) {
            editor = edit(editor, preferences).putBoolean(PREF_SWIPE_SELECT_ALL, DEFAULT_SWIPE_SELECT_ALL);
        }
        if (!preferences.contains(PREF_SPACEBAR_CURSOR)) {
            editor = edit(editor, preferences).putBoolean(PREF_SPACEBAR_CURSOR, DEFAULT_SPACEBAR_CURSOR);
        }
        if (!preferences.contains(PREF_AUTO_EMOJI_SUGGEST)) {
            editor = edit(editor, preferences).putBoolean(PREF_AUTO_EMOJI_SUGGEST, DEFAULT_AUTO_EMOJI_SUGGEST);
        }
        if (editor != null) {
            editor.apply();
        }
    }

    private static SharedPreferences.Editor edit(SharedPreferences.Editor current, SharedPreferences prefs) {
        return current != null ? current : prefs.edit();
    }

    public static void invalidateCache() {
        cachedSwipeUpAccept = null;
        cachedWordsAboveLetters = null;
        cachedSwipeDeleteWord = null;
        cachedSwipeSelectAll = null;
        cachedSpacebarCursor = null;
        cachedAutoEmojiSuggest = null;
    }

    public static boolean isSwipeUpAcceptEnabled(Context context) {
        Boolean cached = cachedSwipeUpAccept;
        if (cached != null) return cached.booleanValue();
        boolean value = readBoolean(context, PREF_SWIPE_UP_ACCEPT, DEFAULT_SWIPE_UP_ACCEPT);
        cachedSwipeUpAccept = Boolean.valueOf(value);
        return value;
    }

    public static boolean isWordsAboveLettersEnabled(Context context) {
        Boolean cached = cachedWordsAboveLetters;
        if (cached != null) return cached.booleanValue();
        boolean value = readBoolean(context, PREF_WORDS_ABOVE_LETTERS, DEFAULT_WORDS_ABOVE_LETTERS);
        cachedWordsAboveLetters = Boolean.valueOf(value);
        return value;
    }

    public static boolean isSwipeDeleteWordEnabled(Context context) {
        Boolean cached = cachedSwipeDeleteWord;
        if (cached != null) return cached.booleanValue();
        boolean value = readBoolean(context, PREF_SWIPE_DELETE_WORD, DEFAULT_SWIPE_DELETE_WORD);
        cachedSwipeDeleteWord = Boolean.valueOf(value);
        return value;
    }

    public static boolean isSwipeSelectAllEnabled(Context context) {
        Boolean cached = cachedSwipeSelectAll;
        if (cached != null) return cached.booleanValue();
        boolean value = readBoolean(context, PREF_SWIPE_SELECT_ALL, DEFAULT_SWIPE_SELECT_ALL);
        cachedSwipeSelectAll = Boolean.valueOf(value);
        return value;
    }

    public static boolean isSpacebarCursorEnabled(Context context) {
        Boolean cached = cachedSpacebarCursor;
        if (cached != null) return cached.booleanValue();
        boolean value = readBoolean(context, PREF_SPACEBAR_CURSOR, DEFAULT_SPACEBAR_CURSOR);
        cachedSpacebarCursor = Boolean.valueOf(value);
        return value;
    }

    public static boolean isAutoEmojiSuggestEnabled(Context context) {
        Boolean cached = cachedAutoEmojiSuggest;
        if (cached != null) return cached.booleanValue();
        boolean value = readBoolean(context, PREF_AUTO_EMOJI_SUGGEST, DEFAULT_AUTO_EMOJI_SUGGEST);
        cachedAutoEmojiSuggest = Boolean.valueOf(value);
        return value;
    }

    public static boolean isAnyGestureAnimationActive(Context context) {
        return isSwipeUpAcceptEnabled(context)
                || isSwipeDeleteWordEnabled(context)
                || isSwipeSelectAllEnabled(context)
                || isSpacebarCursorEnabled(context);
    }

    public static boolean writeSwipeUpAccept(SharedPreferences preferences, boolean value) {
        boolean saved = writeBoolean(preferences, PREF_SWIPE_UP_ACCEPT, value);
        cachedSwipeUpAccept = Boolean.valueOf(value);
        return saved;
    }

    public static boolean writeWordsAboveLetters(SharedPreferences preferences, boolean value) {
        boolean saved = writeBoolean(preferences, PREF_WORDS_ABOVE_LETTERS, value);
        cachedWordsAboveLetters = Boolean.valueOf(value);
        return saved;
    }

    public static boolean writeSwipeDeleteWord(SharedPreferences preferences, boolean value) {
        boolean saved = writeBoolean(preferences, PREF_SWIPE_DELETE_WORD, value);
        cachedSwipeDeleteWord = Boolean.valueOf(value);
        return saved;
    }

    public static boolean writeSwipeSelectAll(SharedPreferences preferences, boolean value) {
        boolean saved = writeBoolean(preferences, PREF_SWIPE_SELECT_ALL, value);
        cachedSwipeSelectAll = Boolean.valueOf(value);
        return saved;
    }

    public static boolean writeSpacebarCursor(SharedPreferences preferences, boolean value) {
        boolean saved = writeBoolean(preferences, PREF_SPACEBAR_CURSOR, value);
        cachedSpacebarCursor = Boolean.valueOf(value);
        return saved;
    }

    public static boolean writeAutoEmojiSuggest(SharedPreferences preferences, boolean value) {
        boolean saved = writeBoolean(preferences, PREF_AUTO_EMOJI_SUGGEST, value);
        cachedAutoEmojiSuggest = Boolean.valueOf(value);
        return saved;
    }

    private static boolean readBoolean(Context context, String key, boolean fallback) {
        if (context == null) {
            return fallback;
        }
        try {
            return GboardPatchesSettings.preferences(context).getBoolean(key, fallback);
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    private static boolean writeBoolean(SharedPreferences preferences, String key, boolean value) {
        if (preferences == null) {
            return false;
        }
        return preferences.edit().putBoolean(key, value).commit();
    }

    public static GestureConfig snapshotConfig(Context context) {
        return new GestureConfig(
                isSwipeUpAcceptEnabled(context),
                isSwipeDeleteWordEnabled(context),
                isSwipeSelectAllEnabled(context),
                isSpacebarCursorEnabled(context)
        );
    }

    /**
     * Classifies a completed or in-progress gesture strictly separating Glide Typing
     * from straight-band flicks:
     * <ul>
     *   <li>Spacebar drag (&ge; 27dp horizontal) -&gt; {@link GestureAction#SPACEBAR_CURSOR}</li>
     *   <li>Upward flick (dy &le; -32dp, |dy| &gt; |dx| * 1.05) -&gt; Left/Center/Right accept slot</li>
     *   <li>Leftward straight flick (dx &le; -65dp, |dy| &le; 40dp, |dx| &gt; |dy| * 1.5, &le;2 distinct keys) -&gt; Delete word</li>
     *   <li>Rightward straight flick (dx &ge; +75dp, |dy| &le; 40dp, |dx| &gt; |dy| * 1.5, &le;2 distinct keys) -&gt; Select all</li>
     *   <li>Curved/multi-key drag -&gt; {@link GestureAction#GLIDE_TYPING}</li>
     * </ul>
     */
    public static GestureAction classifySwipeGesture(
            GestureOrigin origin,
            float startX,
            float startY,
            float endX,
            float endY,
            int viewWidth,
            float density,
            int distinctKeysTraversed,
            boolean hasHorizontalReversal,
            GestureConfig config) {
        GestureConfig cfg = config != null
                ? config
                : new GestureConfig(true, true, true, true);
        float d = Math.max(1f, density);
        float dx = endX - startX;
        float dy = endY - startY;
        float absDx = Math.abs(dx);
        float absDy = Math.abs(dy);

        if (origin == GestureOrigin.SPACE && cfg.spacebarCursor
                && absDx >= SPACEBAR_CURSOR_ENGAGE_DP * d) {
            return GestureAction.SPACEBAR_CURSOR;
        }

        if (cfg.swipeUpAccept
                && dy <= -(SWIPE_UP_THRESHOLD_DP * d)
                && absDy > absDx * SWIPE_UP_VERTICAL_DOMINANCE
                && !hasHorizontalReversal
                && distinctKeysTraversed <= 2) {
            float fraction = viewWidth > 0 ? Math.max(0f, Math.min(1f, startX / viewWidth)) : 0.5f;
            if (fraction < 0.33f) {
                return GestureAction.SWIPE_UP_ACCEPT_LEFT;
            }
            if (fraction < 0.67f) {
                return GestureAction.SWIPE_UP_ACCEPT_CENTER;
            }
            return GestureAction.SWIPE_UP_ACCEPT_RIGHT;
        }

        boolean inHorizontalBand = absDy <= HORIZONTAL_BAND_DP * d
                && absDx > absDy * HORIZONTAL_DOMINANCE_RATIO;
        if (inHorizontalBand && !hasHorizontalReversal && distinctKeysTraversed <= 2) {
            if (cfg.swipeDeleteWord && dx <= -(SWIPE_DELETE_THRESHOLD_DP * d)) {
                return GestureAction.SWIPE_DELETE_WORD;
            }
            if (cfg.swipeSelectAll && origin != GestureOrigin.SPACE
                    && dx >= (SWIPE_SELECT_ALL_THRESHOLD_DP * d)) {
                return GestureAction.SWIPE_SELECT_ALL;
            }
        }

        if (distinctKeysTraversed >= 2 || hasHorizontalReversal || absDx > 36f * d) {
            return GestureAction.GLIDE_TYPING;
        }
        return GestureAction.NONE;
    }

    /**
     * Safely triggers Select All on an active {@link InputConnection} via standard context menu action,
     * falling back to {@link ExtractedText} selection when the target editor returns false.
     */
    public static boolean performSelectAll(InputConnection ic) {
        if (ic == null) {
            return false;
        }
        try {
            if (ic.performContextMenuAction(android.R.id.selectAll)) {
                return true;
            }
        } catch (Throwable ignored) {
        }
        try {
            ExtractedText extracted = ic.getExtractedText(new ExtractedTextRequest(), 0);
            if (extracted != null && extracted.text != null) {
                return ic.setSelection(0, extracted.text.length());
            }
        } catch (Throwable ignored) {
        }
        return false;
    }
}
