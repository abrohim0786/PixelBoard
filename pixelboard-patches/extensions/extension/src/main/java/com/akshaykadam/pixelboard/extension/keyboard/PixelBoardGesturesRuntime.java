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
import android.inputmethodservice.InputMethodService;
import android.os.Build;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.ExtractedTextRequest;
import android.view.inputmethod.InputConnection;

import com.akshaykadam.pixelboard.extension.emoji.GboardCandidateEmojiRuntime;
import com.akshaykadam.pixelboard.extension.settings.GboardPatchesSettings;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Preferences &amp; live gesture/IME execution runtime for PixelBoard's
 * 6 core gestures, smart suggestions, and Stylish Unicode Fonts without
 * interfering with Glide Typing.
 */
public final class PixelBoardGesturesRuntime {
    public static final String PREF_SWIPE_UP_ACCEPT = "pref_pb_swipe_up_accept";
    public static final String PREF_WORDS_ABOVE_LETTERS = "pref_pb_words_above_letters";
    public static final String PREF_SWIPE_DELETE_WORD = "pref_pb_swipe_delete_word";
    public static final String PREF_SWIPE_SELECT_ALL = "pref_pb_swipe_select_all";
    public static final String PREF_SPACEBAR_CURSOR = "pref_pb_spacebar_cursor";
    public static final String PREF_AUTO_EMOJI_SUGGEST = "pref_pb_auto_emoji_suggest";

    public static final String GBOARD_PREF_CURSOR_CONTROL = "enable_gesture_cursor_control";
    public static final String GBOARD_PREF_CURSOR_CONTROL_ALT = "pref_key_enable_gesture_cursor_control";
    public static final String GBOARD_PREF_GESTURE_DELETE = "enable_gesture_delete";
    public static final String GBOARD_PREF_GESTURE_DELETE_ALT = "pref_key_enable_gesture_delete";
    public static final String GBOARD_PREF_EMOJI_SUGGESTION = "pref_key_enable_emoji_suggestion";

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

    private static volatile WeakReference<Object> activeImeServiceRef =
            new WeakReference<Object>(null);
    private static volatile WeakReference<InputConnection> activeInputConnectionRef =
            new WeakReference<InputConnection>(null);
    private static volatile EditorInfo activeEditorInfo;
    private static volatile List<String> latestCandidates = Collections.emptyList();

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

    public static boolean isAnyGestureOrOverlayFeatureActive(Context context) {
        return isAnyGestureAnimationActive(context)
                || isWordsAboveLettersEnabled(context);
    }

    public static int countEnabledGestures(SharedPreferences prefs) {
        int count = 0;
        if (prefs == null) {
            if (DEFAULT_SWIPE_UP_ACCEPT) count++;
            if (DEFAULT_WORDS_ABOVE_LETTERS) count++;
            if (DEFAULT_SWIPE_DELETE_WORD) count++;
            if (DEFAULT_SWIPE_SELECT_ALL) count++;
            if (DEFAULT_SPACEBAR_CURSOR) count++;
            if (DEFAULT_AUTO_EMOJI_SUGGEST) count++;
            return count;
        }
        if (prefs.getBoolean(PREF_SWIPE_UP_ACCEPT, DEFAULT_SWIPE_UP_ACCEPT)) count++;
        if (prefs.getBoolean(PREF_WORDS_ABOVE_LETTERS, DEFAULT_WORDS_ABOVE_LETTERS)) count++;
        if (prefs.getBoolean(PREF_SWIPE_DELETE_WORD, DEFAULT_SWIPE_DELETE_WORD)) count++;
        if (prefs.getBoolean(PREF_SWIPE_SELECT_ALL, DEFAULT_SWIPE_SELECT_ALL)) count++;
        if (prefs.getBoolean(PREF_SPACEBAR_CURSOR, DEFAULT_SPACEBAR_CURSOR)) count++;
        if (prefs.getBoolean(PREF_AUTO_EMOJI_SUGGEST, DEFAULT_AUTO_EMOJI_SUGGEST)) count++;
        return count;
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

    /**
     * Synchronizes PixelBoard's Spacebar Cursor Control, Swipe Delete, and Auto Emoji
     * toggles into Gboard's own default SharedPreferences (credential + device-protected
     * storage when available) so native Gboard settings and PixelBoard stay aligned.
     */
    public static void syncToGboardPreferences(Context context, SharedPreferences pixelBoardPrefs) {
        if (context == null) {
            return;
        }
        try {
            SharedPreferences source = pixelBoardPrefs != null
                    ? pixelBoardPrefs
                    : GboardPatchesSettings.preferences(context);
            ensureDefaults(source);
            boolean spacebarCursor = source.getBoolean(PREF_SPACEBAR_CURSOR, DEFAULT_SPACEBAR_CURSOR);
            boolean swipeDelete = source.getBoolean(PREF_SWIPE_DELETE_WORD, DEFAULT_SWIPE_DELETE_WORD);
            boolean autoEmoji = source.getBoolean(PREF_AUTO_EMOJI_SUGGEST, DEFAULT_AUTO_EMOJI_SUGGEST);

            Context appContext = context.getApplicationContext() != null
                    ? context.getApplicationContext()
                    : context;
            String prefsName = appContext.getPackageName() + "_preferences";
            applySyncedGesturePrefs(
                    appContext.getSharedPreferences(prefsName, Context.MODE_PRIVATE),
                    spacebarCursor, swipeDelete, autoEmoji);

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                try {
                    if (!appContext.isDeviceProtectedStorage()) {
                        Context deContext = appContext.createDeviceProtectedStorageContext();
                        if (deContext != null) {
                            applySyncedGesturePrefs(
                                    deContext.getSharedPreferences(prefsName, Context.MODE_PRIVATE),
                                    spacebarCursor, swipeDelete, autoEmoji);
                        }
                    }
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static void applySyncedGesturePrefs(
            SharedPreferences gboardPrefs,
            boolean spacebarCursor,
            boolean swipeDelete,
            boolean autoEmoji) {
        if (gboardPrefs == null) {
            return;
        }
        gboardPrefs.edit()
                .putBoolean(GBOARD_PREF_CURSOR_CONTROL, spacebarCursor)
                .putBoolean(GBOARD_PREF_CURSOR_CONTROL_ALT, spacebarCursor)
                .putBoolean(GBOARD_PREF_GESTURE_DELETE, swipeDelete)
                .putBoolean(GBOARD_PREF_GESTURE_DELETE_ALT, swipeDelete)
                .putBoolean(GBOARD_PREF_EMOJI_SUGGESTION, autoEmoji)
                .apply();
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

    // ---- Live IME lifecycle & Stylish Unicode Fonts InputConnection hooks ---

    /**
     * Hooked into Gboard's {@code InputMethodService#onStartInputView(EditorInfo, boolean)}
     * and {@code onStartInput(EditorInfo, boolean)} to capture the live {@link InputConnection}
     * and active {@link EditorInfo} for password/email/URI/number bypass checks.
     */
    public static void onStartInputView(Object imeService, EditorInfo editorInfo) {
        try {
            if (imeService != null) {
                activeImeServiceRef = new WeakReference<Object>(imeService);
                if (imeService instanceof InputMethodService) {
                    InputMethodService service = (InputMethodService) imeService;
                    InputConnection ic = service.getCurrentInputConnection();
                    if (ic != null) {
                        activeInputConnectionRef = new WeakReference<InputConnection>(ic);
                    }
                    Context ctx = service.getApplicationContext();
                    if (ctx != null) {
                        GboardPatchesSettings.ensureDefaults(ctx);
                        SharedPreferences prefs = GboardPatchesSettings.preferences(ctx);
                        ensureDefaults(prefs);
                        PixelBoardUnicodeFonts.ensureDefaults(prefs);
                    }
                }
            }
            if (editorInfo != null) {
                activeEditorInfo = editorInfo;
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * Hooked into {@code InputMethodService#onFinishInput()}.
     */
    public static void onFinishInput() {
        latestCandidates = Collections.emptyList();
        activeEditorInfo = null;
        activeInputConnectionRef = new WeakReference<InputConnection>(null);
    }

    public static void bindInputConnectionForTest(InputConnection ic, EditorInfo editorInfo) {
        activeInputConnectionRef = new WeakReference<InputConnection>(ic);
        activeEditorInfo = editorInfo;
    }

    public static InputConnection resolveActiveInputConnection() {
        InputConnection ic = activeInputConnectionRef.get();
        if (ic != null) {
            return ic;
        }
        Object service = activeImeServiceRef.get();
        if (service instanceof InputMethodService) {
            try {
                ic = ((InputMethodService) service).getCurrentInputConnection();
                if (ic != null) {
                    activeInputConnectionRef = new WeakReference<InputConnection>(ic);
                    return ic;
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    public static EditorInfo resolveActiveEditorInfo() {
        EditorInfo info = activeEditorInfo;
        if (info != null) {
            return info;
        }
        Object service = activeImeServiceRef.get();
        if (service instanceof InputMethodService) {
            try {
                info = ((InputMethodService) service).getCurrentInputEditorInfo();
                if (info != null) {
                    activeEditorInfo = info;
                    return info;
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    /**
     * Drop-in replacement wrapper for {@link InputConnection#commitText(CharSequence, int)}
     * invoked from Gboard bytecode. Captures the active {@link InputConnection} and applies
     * the active Stylish Unicode Font unless {@link PixelBoardUnicodeFonts#shouldBypassForEditorInfo}
     * applies (passwords, emails, URIs, numbers, phone, date/time).
     */
    public static boolean commitTextWithStylishFont(
            InputConnection ic,
            CharSequence text,
            int newCursorPosition) {
        if (ic == null) {
            return false;
        }
        activeInputConnectionRef = new WeakReference<InputConnection>(ic);
        CharSequence transformed = text;
        try {
            transformed = PixelBoardUnicodeFonts.transformForEditor(
                    text,
                    GboardPatchesSettings.resolveApplicationContext(),
                    resolveActiveEditorInfo());
        } catch (Throwable ignored) {
            transformed = text;
        }
        try {
            boolean result = ic.commitText(transformed, newCursorPosition);
            GboardNeoRgbRuntime.refreshWordOverlaysOnActiveViews();
            return result;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static void updateLatestCandidates(List<String> candidates) {
        if (candidates == null || candidates.isEmpty()) {
            latestCandidates = Collections.emptyList();
        } else {
            List<String> copy = new ArrayList<String>(candidates.size());
            for (int i = 0; i < candidates.size(); i++) {
                String c = candidates.get(i);
                if (c != null && !c.isEmpty()) {
                    copy.add(c);
                }
            }
            latestCandidates = Collections.unmodifiableList(copy);
        }
        GboardNeoRgbRuntime.refreshWordOverlaysOnActiveViews();
    }

    public static List<String> getLatestCandidates() {
        return latestCandidates;
    }

    public static String extractCurrentTypedPrefix() {
        return extractCurrentTypedPrefix(resolveActiveInputConnection());
    }

    public static String extractCurrentTypedPrefix(InputConnection ic) {
        if (ic == null) {
            return "";
        }
        try {
            CharSequence before = ic.getTextBeforeCursor(48, 0);
            if (before == null || before.length() == 0) {
                return "";
            }
            int end = before.length();
            int start = end;
            while (start > 0) {
                int cp = Character.codePointBefore(before, start);
                if (Character.isLetter(cp) || cp == '\'') {
                    start -= Character.charCount(cp);
                } else {
                    break;
                }
            }
            return before.subSequence(start, end).toString();
        } catch (Throwable ignored) {
            return "";
        }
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

    public static boolean performSelectAll() {
        return performSelectAll(resolveActiveInputConnection());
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

    public static boolean performDeleteWord() {
        return performDeleteWord(resolveActiveInputConnection());
    }

    /**
     * Safely deletes the whole word (or trailing token) immediately before the cursor
     * while preserving UTF-16 surrogate boundaries for emojis and Stylish Unicode letters.
     */
    public static boolean performDeleteWord(InputConnection ic) {
        if (ic == null) {
            return false;
        }
        try {
            ic.beginBatchEdit();
            try {
                ic.finishComposingText();
                CharSequence before = ic.getTextBeforeCursor(64, 0);
                if (before == null || before.length() == 0) {
                    return false;
                }
                int len = before.length();
                int idx = len;

                // 1. Trim trailing horizontal spaces/tabs before the word.
                while (idx > 0) {
                    int cp = Character.codePointBefore(before, idx);
                    if (cp == ' ' || cp == '\t') {
                        idx -= Character.charCount(cp);
                    } else {
                        break;
                    }
                }

                // 2. Delete contiguous word codepoints (or a single punctuation/symbol unit).
                int wordEnd = idx;
                while (idx > 0) {
                    int cp = Character.codePointBefore(before, idx);
                    if (Character.isLetterOrDigit(cp) || cp == '\'' || cp == '_') {
                        idx -= Character.charCount(cp);
                    } else {
                        break;
                    }
                }
                if (idx == wordEnd && idx > 0) {
                    int cp = Character.codePointBefore(before, idx);
                    idx -= Character.charCount(cp);
                }

                int deleteChars = len - idx;
                if (deleteChars <= 0) {
                    return false;
                }
                return ic.deleteSurroundingText(deleteChars, 0);
            } finally {
                ic.endBatchEdit();
            }
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean performAcceptSuggestion(int slotIndex) {
        return performAcceptSuggestion(resolveActiveInputConnection(), slotIndex);
    }

    /**
     * Accepts candidate slot {@code 0} (left), {@code 1} (center), or {@code 2} (right),
     * falling back cleanly to contextual offline emoji suggestions on Slot 2 when enabled.
     */
    public static boolean performAcceptSuggestion(InputConnection ic, int slotIndex) {
        if (ic == null) {
            return false;
        }
        List<String> candidates = latestCandidates;
        String chosen = null;
        if (candidates != null && !candidates.isEmpty()) {
            int clamped = Math.max(0, Math.min(candidates.size() - 1, slotIndex));
            chosen = candidates.get(clamped);
        }
        Context ctx = GboardPatchesSettings.resolveApplicationContext();
        String currentPrefix = extractCurrentTypedPrefix(ic);
        if ((chosen == null || chosen.isEmpty()) && slotIndex >= 2) {
            chosen = GboardCandidateEmojiRuntime.suggestContextualEmoji(ctx, currentPrefix, "en_in");
        }
        if (chosen == null || chosen.isEmpty()) {
            return false;
        }

        CharSequence out = chosen;
        try {
            out = PixelBoardUnicodeFonts.transformForEditor(chosen, ctx, resolveActiveEditorInfo());
        } catch (Throwable ignored) {
            out = chosen;
        }

        try {
            ic.beginBatchEdit();
            try {
                ic.finishComposingText();
                String refreshedPrefix = extractCurrentTypedPrefix(ic);
                boolean appendEmojiOnly = GboardCandidateEmojiRuntime.containsEmoji(chosen)
                        && !refreshedPrefix.isEmpty();
                if (!appendEmojiOnly && !refreshedPrefix.isEmpty()) {
                    String foldedPrefix = refreshedPrefix.toLowerCase(Locale.US);
                    String foldedChosen = chosen.toLowerCase(Locale.US);
                    String slotZero = (candidates != null && !candidates.isEmpty())
                            ? candidates.get(0).toLowerCase(Locale.US)
                            : "";
                    if (foldedChosen.startsWith(foldedPrefix)
                            || foldedPrefix.equals(slotZero)
                            || refreshedPrefix.length() > 0) {
                        ic.deleteSurroundingText(refreshedPrefix.length(), 0);
                    }
                } else if (appendEmojiOnly) {
                    ic.commitText(" " + out + " ", 1);
                    return true;
                }
                return ic.commitText(out + " ", 1);
            } finally {
                ic.endBatchEdit();
            }
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean moveCursorBySteps(int steps) {
        return moveCursorBySteps(resolveActiveInputConnection(), steps);
    }

    /**
     * Moves the editor cursor horizontally by {@code steps} codepoints (negative = left,
     * positive = right), respecting UTF-16 surrogate pairs and falling back to DPAD events
     * when {@link ExtractedText} is unavailable.
     */
    public static boolean moveCursorBySteps(InputConnection ic, int steps) {
        if (ic == null || steps == 0) {
            return false;
        }
        try {
            ic.finishComposingText();
        } catch (Throwable ignored) {
        }
        try {
            ExtractedText extracted = ic.getExtractedText(new ExtractedTextRequest(), 0);
            if (extracted != null && extracted.text != null && extracted.selectionEnd >= 0) {
                CharSequence text = extracted.text;
                int len = text.length();
                int pos = Math.max(0, Math.min(len, extracted.selectionEnd));
                int remaining = Math.abs(steps);
                if (steps < 0) {
                    while (remaining > 0 && pos > 0) {
                        pos -= Character.charCount(Character.codePointBefore(text, pos));
                        remaining--;
                    }
                } else {
                    while (remaining > 0 && pos < len) {
                        pos += Character.charCount(Character.codePointAt(text, pos));
                        remaining--;
                    }
                }
                if (ic.setSelection(pos, pos)) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }

        try {
            int keyCode = steps < 0 ? KeyEvent.KEYCODE_DPAD_LEFT : KeyEvent.KEYCODE_DPAD_RIGHT;
            int count = Math.min(20, Math.abs(steps));
            long now = SystemClock.uptimeMillis();
            boolean ok = true;
            for (int i = 0; i < count; i++) {
                ok &= ic.sendKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0));
                ok &= ic.sendKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0));
            }
            return ok;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
