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

    public static final float SWIPE_UP_THRESHOLD_DP = 34f;
    public static final float SWIPE_UP_VERTICAL_DOMINANCE = 1.35f;
    public static final float HORIZONTAL_BAND_DP = 42f;
    public static final float SWIPE_DELETE_THRESHOLD_DP = 60f;
    public static final float SWIPE_SELECT_ALL_THRESHOLD_DP = 72f;
    public static final float HORIZONTAL_DOMINANCE_RATIO = 1.8f;
    public static final float SPACEBAR_CURSOR_ENGAGE_DP = 16f;
    public static final int MAX_HORIZONTAL_FLICK_KEYS = 6;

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
    private static volatile String latestComposingWord = "";

    // Strictly sorted alphabetically for O(log N) binary-search prefix completions.
    private static final String[] OFFLINE_COMMON_WORDS = new String[] {
            "about", "above", "accha", "acha", "actually", "address", "after", "again",
            "almost", "alone", "along", "already", "always", "amazing", "android", "angry",
            "answer", "anything", "anyway", "apply", "around", "ask", "awesome", "baarish",
            "baby", "back", "badhai", "badhiya", "badiya", "baki", "bangla", "bari",
            "barish", "beautiful", "because", "become", "before", "behind", "believe",
            "best", "better", "between", "bhai", "bhaiya", "bhalo", "bhalobashi", "bharat",
            "bhau", "biriyani", "birthday", "biryani", "bolna", "bondhu", "bring", "brishti",
            "brother", "buddy", "burger", "business", "busy", "call", "called", "calling",
            "camera", "care", "chaand", "chahiye", "chai", "chalo", "chance", "change",
            "chat", "check", "chicken", "chocolate", "city", "class", "clear", "close",
            "coffee", "college", "color", "come", "coming", "complete", "congrats",
            "congratulations", "cool", "could", "couple", "crazy", "cricket", "cute",
            "dada", "daily", "dance", "darun", "deepavali", "delay", "delete", "design",
            "different", "dinner", "diwali", "diya", "doing", "done", "donut", "dost",
            "dream", "drink", "drive", "dukh", "duniya", "early", "easy", "either",
            "emoji", "enjoy", "enough", "evening", "every", "everyone", "everything",
            "exact", "excited", "family", "fatafati", "favorite", "feel", "feeling",
            "festival", "final", "find", "fine", "finish", "fire", "first", "flight",
            "flower", "follow", "food", "football", "forever", "forget", "forward",
            "free", "friday", "friend", "friends", "from", "funny", "future", "game",
            "gaming", "ganpati", "ghar", "ghum", "gift", "girl", "give", "given",
            "going", "good", "google", "great", "group", "guitar", "gussa", "guys",
            "haha", "hahaha", "half", "hand", "happen", "happens", "happy", "hard",
            "hashi", "hasi", "have", "head", "health", "hear", "heart", "hello",
            "help", "helping", "here", "hindi", "hinglish", "holi", "home", "hope",
            "hour", "house", "hungry", "hurry", "idea", "image", "important", "india",
            "inshallah", "inside", "install", "interest", "internet", "into", "ishq",
            "issue", "jaao", "jaldi", "jhakaas", "join", "just", "kaise", "kanna",
            "karna", "karo", "keep", "keyboard", "khabar", "khana", "khush", "khushi",
            "kind", "know", "kosto", "lakh", "language", "large", "last", "late",
            "later", "laugh", "learn", "leave", "left", "letter", "life", "light",
            "like", "line", "listen", "little", "live", "local", "location", "long",
            "look", "looking", "love", "lovely", "lunch", "macha", "machan", "majama",
            "make", "making", "many", "mashallah", "mast", "match", "matter", "maybe",
            "mazak", "mean", "meet", "meeting", "member", "message", "might", "mind",
            "minute", "mishti", "miss", "mithai", "mobile", "mohabbat", "moment", "monday",
            "money", "month", "more", "morning", "most", "mother", "move", "movie",
            "mubarak", "music", "must", "nahi", "namaskar", "namaste", "name", "near",
            "need", "neend", "never", "next", "nice", "night", "nomoshkar", "nothing",
            "notice", "number", "office", "okay", "once", "online", "only", "open",
            "order", "other", "outside", "over", "paaji", "paani", "paisa", "paise",
            "paratha", "part", "party", "password", "people", "perfect", "person", "phone",
            "photo", "picture", "pixel", "pixelboard", "pizza", "place", "plan", "play",
            "please", "point", "possible", "post", "power", "pranam", "pretty", "price",
            "problem", "profile", "project", "promise", "puja", "pujo", "pyaar", "pyar",
            "quick", "quite", "raat", "rain", "rakhi", "ramzan", "reach", "read",
            "ready", "real", "really", "reason", "receive", "reply", "report", "reset",
            "result", "return", "right", "rocket", "room", "rose", "roti", "rupee",
            "safe", "salam", "same", "samosa", "save", "school", "screen", "search",
            "second", "select", "send", "sense", "service", "settings", "share", "ship",
            "short", "should", "show", "shubho", "shukriya", "shuvo", "side", "simple",
            "since", "sleep", "sleepy", "small", "smart", "smile", "snow", "sokal",
            "some", "someone", "something", "sometimes", "song", "soon", "sorry", "sound",
            "space", "special", "start", "state", "status", "stay", "step", "still",
            "stop", "story", "strong", "study", "style", "subah", "such", "sukham",
            "sunday", "super", "support", "sure", "sweet", "swipe", "system", "tacos",
            "take", "taking", "talk", "talking", "team", "tell", "text", "thank",
            "thanks", "that", "theek", "their", "them", "then", "there", "these",
            "they", "thik", "thing", "things", "think", "this", "though", "thought",
            "three", "through", "throw", "tiffin", "time", "tired", "today", "together",
            "tomorrow", "tonight", "touch", "travel", "trip", "true", "trust", "tumhe",
            "turn", "type", "typing", "udaas", "under", "understand", "unit", "until",
            "update", "upload", "using", "valo", "vanakkam", "very", "video", "view",
            "voice", "wait", "waiting", "walk", "want", "watch", "water", "week",
            "weekend", "welcome", "well", "went", "were", "what", "when", "where",
            "which", "while", "will", "wish", "with", "without", "word", "words",
            "work", "working", "world", "worry", "worth", "would", "write", "wrong",
            "yaar", "yeah", "year", "yesterday", "your", "zabardast", "zero"
    };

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
                || isWordsAboveLettersEnabled(context)
                || isAutoEmojiSuggestEnabled(context);
    }

    public static boolean shouldRefreshWordOverlays(Context context) {
        return isWordsAboveLettersEnabled(context) || isAutoEmojiSuggestEnabled(context);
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
        latestComposingWord = "";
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
            String previousComposing = latestComposingWord;
            latestComposingWord = "";
            if (!previousComposing.isEmpty()
                    && shouldRefreshWordOverlays(GboardPatchesSettings.resolveApplicationContext())) {
                GboardNeoRgbRuntime.refreshWordOverlaysOnActiveViews();
            }
            return result;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Drop-in replacement wrapper for {@link InputConnection#setComposingText(CharSequence, int)}
     * invoked from Gboard bytecode. Captures the active {@link InputConnection} and tracks the
     * live composing word mid-keystroke in memory with zero Binder IPC or view-tree walks.
     */
    public static boolean setComposingTextWithLiveTracking(
            InputConnection ic,
            CharSequence text,
            int newCursorPosition) {
        if (ic == null) {
            return false;
        }
        activeInputConnectionRef = new WeakReference<InputConnection>(ic);
        String nextWord = extractTrailingWord(text);
        boolean changed = !nextWord.equals(latestComposingWord);
        latestComposingWord = nextWord;
        try {
            boolean result = ic.setComposingText(text, newCursorPosition);
            if (changed && shouldRefreshWordOverlays(GboardPatchesSettings.resolveApplicationContext())) {
                GboardNeoRgbRuntime.refreshWordOverlaysOnActiveViews();
            }
            return result;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static String getLatestComposingWord() {
        return latestComposingWord;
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
        if (shouldRefreshWordOverlays(GboardPatchesSettings.resolveApplicationContext())) {
            GboardNeoRgbRuntime.refreshWordOverlaysOnActiveViews();
        }
    }

    public static List<String> getLatestCandidates() {
        return latestCandidates;
    }

    /**
     * Zero-IPC, zero-view-walk candidate resolver for keystrokes and overlay rendering.
     * Prefers live hooked {@link #latestCandidates}, then performs an O(log N) binary-search
     * lookup against the offline English + Hinglish + Benglish vocabulary list.
     */
    public static List<String> resolveCandidatesForPrefix(String prefix) {
        List<String> live = latestCandidates;
        if (live != null && !live.isEmpty()) {
            return live;
        }
        if (prefix == null || prefix.isEmpty()) {
            return Collections.emptyList();
        }
        String trimmedPrefix = prefix.trim();
        if (trimmedPrefix.isEmpty()) {
            return Collections.emptyList();
        }
        String foldedPrefix = trimmedPrefix.toLowerCase(Locale.US);
        int startIdx = findFirstPrefixIndex(foldedPrefix);
        if (startIdx < 0) {
            return Collections.emptyList();
        }

        List<String> resolved = null;
        int prefixLen = foldedPrefix.length();
        for (int i = startIdx; i < OFFLINE_COMMON_WORDS.length; i++) {
            String word = OFFLINE_COMMON_WORDS[i];
            if (!word.startsWith(foldedPrefix)) {
                break;
            }
            if (word.length() > prefixLen) {
                if (resolved == null) {
                    resolved = new ArrayList<String>(8);
                }
                resolved.add(matchLeadingCase(trimmedPrefix, word));
                if (resolved.size() >= 8) {
                    break;
                }
            }
        }
        if (resolved == null || resolved.isEmpty()) {
            return Collections.emptyList();
        }
        return Collections.unmodifiableList(resolved);
    }

    /**
     * On-demand candidate resolver invoked strictly on {@code ACTION_UP} when accepting a
     * suggestion. Checks live candidates, scans visible top strip views once if needed,
     * and falls back to {@link #resolveCandidatesForPrefix(String)}.
     */
    static List<String> resolveCandidatesForAccept(String prefix) {
        List<String> live = latestCandidates;
        if (live != null && !live.isEmpty()) {
            return live;
        }
        try {
            List<String> stripWords = GboardNeoRgbRuntime.scanTopStripCandidates();
            if (stripWords != null && !stripWords.isEmpty()) {
                return stripWords;
            }
        } catch (Throwable ignored) {
        }
        return resolveCandidatesForPrefix(prefix);
    }

    private static int findFirstPrefixIndex(String foldedPrefix) {
        int lo = 0;
        int hi = OFFLINE_COMMON_WORDS.length - 1;
        int found = -1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            String word = OFFLINE_COMMON_WORDS[mid];
            if (word.compareTo(foldedPrefix) >= 0) {
                found = mid;
                hi = mid - 1;
            } else {
                lo = mid + 1;
            }
        }
        return found;
    }

    private static String matchLeadingCase(String prefix, String candidate) {
        if (prefix.isEmpty() || candidate.isEmpty()) {
            return candidate;
        }
        if (Character.isUpperCase(prefix.charAt(0))) {
            return Character.toUpperCase(candidate.charAt(0)) + candidate.substring(1);
        }
        return candidate;
    }

    public static String extractCurrentTypedPrefix() {
        return extractCurrentTypedPrefix(resolveActiveInputConnection());
    }

    public static String extractCurrentTypedPrefix(InputConnection ic) {
        if (ic != null) {
            try {
                CharSequence before = ic.getTextBeforeCursor(48, 0);
                String extracted = extractTrailingWord(before);
                if (!extracted.isEmpty()) {
                    return extracted;
                }
            } catch (Throwable ignored) {
            }
        }
        String composing = latestComposingWord;
        return composing != null ? composing : "";
    }

    private static String extractTrailingWord(CharSequence text) {
        if (text == null || text.length() == 0) {
            return "";
        }
        int end = text.length();
        int start = end;
        while (start > 0) {
            int cp = Character.codePointBefore(text, start);
            if (Character.isLetter(cp) || cp == '\'') {
                start -= Character.charCount(cp);
            } else {
                break;
            }
        }
        return text.subSequence(start, end).toString();
    }

    /**
     * Classifies a completed or in-progress gesture strictly separating Glide Typing
     * from straight single-direction flicks:
     * <ul>
     *   <li>Spacebar drag (&ge; 16dp horizontal) -&gt; {@link GestureAction#SPACEBAR_CURSOR}</li>
     *   <li>Upward flick (dy &le; -34dp, |dy| &gt; |dx| * 1.35, no reversal) -&gt; Left/Center/Right accept slot</li>
     *   <li>Leftward straight flick (dx &le; -60dp, |dy| &le; 42dp, |dx| &gt; |dy| * 1.8, &le;6 distinct keys, no reversal) -&gt; Delete word</li>
     *   <li>Rightward straight flick (dx &ge; +72dp, |dy| &le; 42dp, |dx| &gt; |dy| * 1.8, &le;6 distinct keys, no reversal) -&gt; Select all</li>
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
                && !hasHorizontalReversal) {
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
        if (inHorizontalBand && !hasHorizontalReversal && distinctKeysTraversed <= MAX_HORIZONTAL_FLICK_KEYS) {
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
                boolean deleted = ic.deleteSurroundingText(deleteChars, 0);
                if (deleted) {
                    latestComposingWord = "";
                }
                return deleted;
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
        Context ctx = GboardPatchesSettings.resolveApplicationContext();
        String currentPrefix = extractCurrentTypedPrefix(ic);
        String chosen = null;
        List<String> candidates = latestCandidates;

        // Right third (Slot 2): prioritize contextual Auto-Emoji suggestion when enabled.
        if (slotIndex >= 2 && isAutoEmojiSuggestEnabled(ctx) && !currentPrefix.isEmpty()) {
            chosen = GboardCandidateEmojiRuntime.suggestContextualEmoji(ctx, currentPrefix, "en_in");
        }
        if (chosen == null || chosen.isEmpty()) {
            if (candidates == null || candidates.isEmpty()) {
                candidates = resolveCandidatesForAccept(currentPrefix);
            }
            if (candidates != null && !candidates.isEmpty()) {
                int clamped = Math.max(0, Math.min(candidates.size() - 1, slotIndex));
                chosen = candidates.get(clamped);
            }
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
                    boolean committed = ic.commitText(" " + out + " ", 1);
                    latestComposingWord = "";
                    return committed;
                }
                boolean committed = ic.commitText(out + " ", 1);
                latestComposingWord = "";
                return committed;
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

    public static boolean dispatchCursorStepKeyEvent(int steps) {
        return dispatchCursorStepKeyEvent(resolveActiveInputConnection(), steps);
    }

    /**
     * Zero-IPC cursor stepping used inside {@code ACTION_MOVE} for smooth Spacebar Cursor Control.
     * Sends lightweight DPAD key events directly without calling {@code getExtractedText()}.
     */
    public static boolean dispatchCursorStepKeyEvent(InputConnection ic, int steps) {
        if (ic == null || steps == 0) {
            return false;
        }
        try {
            int keyCode = steps < 0 ? KeyEvent.KEYCODE_DPAD_LEFT : KeyEvent.KEYCODE_DPAD_RIGHT;
            int count = Math.min(8, Math.abs(steps));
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
