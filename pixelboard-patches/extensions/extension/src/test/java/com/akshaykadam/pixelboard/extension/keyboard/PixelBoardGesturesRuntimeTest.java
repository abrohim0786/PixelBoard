package com.akshaykadam.pixelboard.extension.keyboard;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.text.Editable;
import android.text.InputType;
import android.text.Selection;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.BaseInputConnection;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.ExtractedTextRequest;

import com.akshaykadam.pixelboard.extension.emoji.PixelBoardEmojiSuggester;
import com.akshaykadam.pixelboard.extension.settings.GboardPatchesSettings;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
public final class PixelBoardGesturesRuntimeTest {
    @Test
    public void defaultsMatchRequestedGestureConfiguration() {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences prefs = GboardPatchesSettings.preferences(context);
        prefs.edit().clear().commit();
        PixelBoardGesturesRuntime.invalidateCache();

        PixelBoardGesturesRuntime.ensureDefaults(prefs);

        Assert.assertTrue(PixelBoardGesturesRuntime.isSwipeUpAcceptEnabled(context));
        Assert.assertFalse(PixelBoardGesturesRuntime.isWordsAboveLettersEnabled(context));
        Assert.assertTrue(PixelBoardGesturesRuntime.isSwipeDeleteWordEnabled(context));
        Assert.assertTrue(PixelBoardGesturesRuntime.isSwipeSelectAllEnabled(context));
        Assert.assertTrue(PixelBoardGesturesRuntime.isSpacebarCursorEnabled(context));
        Assert.assertTrue(PixelBoardGesturesRuntime.isAutoEmojiSuggestEnabled(context));
    }

    @Test
    public void classifiesAllSixGesturesWithoutGlideConflict() {
        PixelBoardGesturesRuntime.GestureConfig cfg =
                new PixelBoardGesturesRuntime.GestureConfig(true, true, true, true);

        // Spacebar cursor engages smoothly at >= 16dp
        Assert.assertEquals(
                PixelBoardGesturesRuntime.GestureAction.SPACEBAR_CURSOR,
                PixelBoardGesturesRuntime.classifySwipeGesture(
                        PixelBoardGesturesRuntime.GestureOrigin.SPACE,
                        500f, 800f, 520f, 802f, 1080, 1f, 1, false, cfg));

        // Swipe up works from any key row regardless of distinctKeysTraversed
        Assert.assertEquals(
                PixelBoardGesturesRuntime.GestureAction.SWIPE_UP_ACCEPT_LEFT,
                PixelBoardGesturesRuntime.classifySwipeGesture(
                        PixelBoardGesturesRuntime.GestureOrigin.KEY,
                        150f, 600f, 155f, 540f, 1080, 1f, 3, false, cfg));

        Assert.assertEquals(
                PixelBoardGesturesRuntime.GestureAction.SWIPE_UP_ACCEPT_CENTER,
                PixelBoardGesturesRuntime.classifySwipeGesture(
                        PixelBoardGesturesRuntime.GestureOrigin.KEY,
                        540f, 600f, 545f, 540f, 1080, 1f, 4, false, cfg));

        Assert.assertEquals(
                PixelBoardGesturesRuntime.GestureAction.SWIPE_UP_ACCEPT_RIGHT,
                PixelBoardGesturesRuntime.classifySwipeGesture(
                        PixelBoardGesturesRuntime.GestureOrigin.KEY,
                        920f, 600f, 922f, 540f, 1080, 1f, 5, false, cfg));

        // Crisp straight leftward flick across 3-5 keys deletes word (from Backspace or keys)
        Assert.assertEquals(
                PixelBoardGesturesRuntime.GestureAction.SWIPE_DELETE_WORD,
                PixelBoardGesturesRuntime.classifySwipeGesture(
                        PixelBoardGesturesRuntime.GestureOrigin.BACKSPACE,
                        960f, 620f, 880f, 625f, 1080, 1f, 3, false, cfg));
        Assert.assertEquals(
                PixelBoardGesturesRuntime.GestureAction.SWIPE_DELETE_WORD,
                PixelBoardGesturesRuntime.classifySwipeGesture(
                        PixelBoardGesturesRuntime.GestureOrigin.KEY,
                        720f, 620f, 640f, 625f, 1080, 1f, 4, false, cfg));

        // Crisp straight rightward flick across 3-5 keys selects all
        Assert.assertEquals(
                PixelBoardGesturesRuntime.GestureAction.SWIPE_SELECT_ALL,
                PixelBoardGesturesRuntime.classifySwipeGesture(
                        PixelBoardGesturesRuntime.GestureOrigin.KEY,
                        140f, 560f, 240f, 565f, 1080, 1f, 5, false, cfg));

        // Curved, diagonal, or >6-key drags stay GLIDE_TYPING (no accidental delete or select-all)
        Assert.assertEquals(
                PixelBoardGesturesRuntime.GestureAction.GLIDE_TYPING,
                PixelBoardGesturesRuntime.classifySwipeGesture(
                        PixelBoardGesturesRuntime.GestureOrigin.KEY,
                        500f, 560f, 410f, 562f, 1080, 1f, 3, true, cfg));
        Assert.assertEquals(
                PixelBoardGesturesRuntime.GestureAction.GLIDE_TYPING,
                PixelBoardGesturesRuntime.classifySwipeGesture(
                        PixelBoardGesturesRuntime.GestureOrigin.KEY,
                        140f, 560f, 280f, 495f, 1080, 1f, 3, false, cfg));
        Assert.assertEquals(
                PixelBoardGesturesRuntime.GestureAction.GLIDE_TYPING,
                PixelBoardGesturesRuntime.classifySwipeGesture(
                        PixelBoardGesturesRuntime.GestureOrigin.KEY,
                        140f, 560f, 420f, 562f, 1080, 1f, 7, false, cfg));
    }

    @Test
    public void wordsAboveLettersCapsAtFiveAndAvoidsAdjacentKeys() {
        List<PixelBoardKeyWordOverlay.KeySlot> slots = new ArrayList<PixelBoardKeyWordOverlay.KeySlot>();
        String[] row0 = new String[]{"q", "w", "e", "r", "t", "y", "u", "i", "o", "p"};
        for (int c = 0; c < row0.length; c++) {
            slots.add(new PixelBoardKeyWordOverlay.KeySlot(row0[c], 0, c, c * 100f + 50f, 100f));
        }

        List<String> candidates = Arrays.asList(
                "aq", "aw", "ae", "ar", "at", "ay", "au", "ai", "ao", "ap"
        );
        List<PixelBoardKeyWordOverlay.Placement> placed =
                PixelBoardKeyWordOverlay.computePlacements(slots, "a", candidates, 10);

        Assert.assertEquals(PixelBoardKeyWordOverlay.MAX_WORDS, placed.size());
        // Center candidate ("aw", index 1) is placed first
        Assert.assertEquals("aw", placed.get(0).word);

        for (int i = 0; i < placed.size(); i++) {
            for (int j = i + 1; j < placed.size(); j++) {
                PixelBoardKeyWordOverlay.KeySlot a = placed.get(i).keySlot;
                PixelBoardKeyWordOverlay.KeySlot b = placed.get(j).keySlot;
                Assert.assertNotEquals(a.foldedLabel, b.foldedLabel);
                Assert.assertFalse(a.row == b.row && Math.abs(a.col - b.col) <= 1);
            }
        }
    }

    @Test
    public void emojiSuggesterCoversEnglishHinglishHindiAndFold() {
        Assert.assertEquals("☕", PixelBoardEmojiSuggester.suggestForDraft("let's grab coffee!", "en"));
        Assert.assertEquals("🙏", PixelBoardEmojiSuggester.suggestForDraft("thank you", "en"));
        Assert.assertEquals("🍛", PixelBoardEmojiSuggester.suggestForDraft("chicken biryani", "en_in"));
        Assert.assertEquals("😊", PixelBoardEmojiSuggester.suggestForDraft("kemon acho bhalo", "en_in"));
        Assert.assertEquals("☕", PixelBoardEmojiSuggester.suggestForDraft("एक कप चाय", "hi"));
        Assert.assertEquals("☕", PixelBoardEmojiSuggester.suggestFor("café", "es"));
    }

    @Test
    public void commitsStyledUnicodeFontsSafelyAndHandlesLiveInputConnectionGestures() {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences prefs = GboardPatchesSettings.preferences(context);
        prefs.edit().clear().commit();
        PixelBoardGesturesRuntime.invalidateCache();
        PixelBoardUnicodeFonts.invalidateCache();

        try {
            PixelBoardUnicodeFonts.writeStyle(prefs, PixelBoardUnicodeFonts.STYLE_BOLD);
            TestEditableInputConnection ic = new TestEditableInputConnection(context);
            EditorInfo normalEditor = new EditorInfo();
            normalEditor.inputType = InputType.TYPE_CLASS_TEXT;
            PixelBoardGesturesRuntime.bindInputConnectionForTest(ic, normalEditor);

            // Commit text applies Bold Unicode style in normal fields
            Assert.assertTrue(PixelBoardGesturesRuntime.commitTextWithStylishFont(ic, "hello world", 1));
            String expectedBold = PixelBoardUnicodeFonts.transform("hello world", PixelBoardUnicodeFonts.STYLE_BOLD);
            Assert.assertEquals(expectedBold, ic.getEditable().toString());

            // Swipe Delete Word deletes entire Bold Unicode word (UTF-16 surrogate pairs) cleanly
            Assert.assertTrue(PixelBoardGesturesRuntime.performDeleteWord(ic));
            String expectedAfterDelete = PixelBoardUnicodeFonts.transform("hello ", PixelBoardUnicodeFonts.STYLE_BOLD);
            Assert.assertEquals(expectedAfterDelete, ic.getEditable().toString());

            // Password field bypasses Stylish Unicode Font transformation
            EditorInfo passwordEditor = new EditorInfo();
            passwordEditor.inputType = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD;
            PixelBoardGesturesRuntime.bindInputConnectionForTest(ic, passwordEditor);
            Assert.assertTrue(PixelBoardGesturesRuntime.commitTextWithStylishFont(ic, "Pass99", 1));
            Assert.assertTrue(ic.getEditable().toString().endsWith("Pass99"));

            // Move cursor backward & forward across surrogate pairs without splitting UTF-16 pairs
            int beforeMoveEnd = Selection.getSelectionEnd(ic.getEditable());
            Assert.assertTrue(PixelBoardGesturesRuntime.moveCursorBySteps(ic, -3));
            Assert.assertEquals(beforeMoveEnd - 3, Selection.getSelectionEnd(ic.getEditable()));
            Assert.assertTrue(PixelBoardGesturesRuntime.moveCursorBySteps(ic, 2));
            Assert.assertEquals(beforeMoveEnd - 1, Selection.getSelectionEnd(ic.getEditable()));

            // Select All selects the entire editable buffer
            Assert.assertTrue(PixelBoardGesturesRuntime.performSelectAll(ic));
            Assert.assertEquals(0, Selection.getSelectionStart(ic.getEditable()));
            Assert.assertEquals(ic.getEditable().length(), Selection.getSelectionEnd(ic.getEditable()));

            // Swipe-Up Accept inserts candidate suggestion or contextual emoji cleanly
            PixelBoardUnicodeFonts.resetToNormal(prefs);
            PixelBoardGesturesRuntime.bindInputConnectionForTest(ic, normalEditor);
            ic.getEditable().clear();
            ic.commitText("hel", 1);
            PixelBoardGesturesRuntime.updateLatestCandidates(Arrays.asList("hel", "hello", "help"));
            Assert.assertTrue(PixelBoardGesturesRuntime.performAcceptSuggestion(ic, 1));
            Assert.assertEquals("hello ", ic.getEditable().toString());

            ic.getEditable().clear();
            ic.commitText("coffee", 1);
            PixelBoardGesturesRuntime.updateLatestCandidates(Collections.<String>emptyList());
            Assert.assertTrue(PixelBoardGesturesRuntime.performAcceptSuggestion(ic, 2));
            Assert.assertTrue(ic.getEditable().toString().contains("☕"));
        } finally {
            PixelBoardGesturesRuntime.onFinishInput();
            PixelBoardUnicodeFonts.invalidateCache();
            PixelBoardGesturesRuntime.invalidateCache();
        }
    }

    @Test
    public void syncsGestureTogglesIntoGboardPreferences() {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences prefs = GboardPatchesSettings.preferences(context);
        prefs.edit().clear().commit();
        PixelBoardGesturesRuntime.invalidateCache();

        PixelBoardGesturesRuntime.writeSpacebarCursor(prefs, false);
        PixelBoardGesturesRuntime.writeSwipeDeleteWord(prefs, true);
        PixelBoardGesturesRuntime.writeAutoEmojiSuggest(prefs, false);
        PixelBoardGesturesRuntime.syncToGboardPreferences(context, prefs);

        SharedPreferences gboardPrefs = context.getSharedPreferences(
                context.getPackageName() + "_preferences", Context.MODE_PRIVATE);
        Assert.assertFalse(gboardPrefs.getBoolean(PixelBoardGesturesRuntime.GBOARD_PREF_CURSOR_CONTROL, true));
        Assert.assertTrue(gboardPrefs.getBoolean(PixelBoardGesturesRuntime.GBOARD_PREF_GESTURE_DELETE, false));
        Assert.assertFalse(gboardPrefs.getBoolean(PixelBoardGesturesRuntime.GBOARD_PREF_EMOJI_SUGGESTION, true));
    }

    @Test
    public void tracksComposingTextAndProvidesOfflineCandidatesAndQwertyFallback() {
        Context context = RuntimeEnvironment.getApplication();
        TestEditableInputConnection ic = new TestEditableInputConnection(context);
        try {
            PixelBoardGesturesRuntime.updateLatestCandidates(Collections.<String>emptyList());
            Assert.assertTrue(PixelBoardGesturesRuntime.setComposingTextWithLiveTracking(ic, "hel", 1));
            Assert.assertEquals("hel", PixelBoardGesturesRuntime.getLatestComposingWord());
            Assert.assertEquals("hel", PixelBoardGesturesRuntime.extractCurrentTypedPrefix(ic));

            List<String> englishMatches = PixelBoardGesturesRuntime.resolveCandidatesForPrefix("hel");
            Assert.assertTrue(englishMatches.contains("hello"));
            Assert.assertTrue(englishMatches.contains("help"));

            List<String> hinglishMatches = PixelBoardGesturesRuntime.resolveCandidatesForPrefix("bha");
            Assert.assertTrue(hinglishMatches.contains("bhai"));

            List<PixelBoardKeyWordOverlay.KeySlot> fallbackSlots =
                    GboardNeoRgbRuntime.buildFallbackQwertySlots(1080, 720);
            Assert.assertEquals(26, fallbackSlots.size());
        } finally {
            PixelBoardGesturesRuntime.onFinishInput();
        }
    }

    @Test
    public void multiTouchPointerDownCancelsSwipeGestures() {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences prefs = GboardPatchesSettings.preferences(context);
        prefs.edit().clear().commit();
        PixelBoardGesturesRuntime.invalidateCache();
        PixelBoardGesturesRuntime.ensureDefaults(prefs);

        TestEditableInputConnection ic = new TestEditableInputConnection(context);
        EditorInfo normalEditor = new EditorInfo();
        normalEditor.inputType = InputType.TYPE_CLASS_TEXT;
        PixelBoardGesturesRuntime.bindInputConnectionForTest(ic, normalEditor);

        try {
            ic.getEditable().append("hello");
            Selection.setSelection(ic.getEditable(), ic.getEditable().length());
            NeoRgbOverlayView overlay = new NeoRgbOverlayView(context);
            overlay.layout(0, 0, 1080, 720);

            long t0 = SystemClock.uptimeMillis();
            MotionEvent down = MotionEvent.obtain(t0, t0, MotionEvent.ACTION_DOWN, 720f, 380f, 0);
            overlay.onSwipeTouchEvent(down, 0f, 0f);
            down.recycle();

            MotionEvent move1 = MotionEvent.obtain(t0, t0 + 16, MotionEvent.ACTION_MOVE, 660f, 380f, 0);
            overlay.onSwipeTouchEvent(move1, 0f, 0f);
            move1.recycle();

            MotionEvent.PointerProperties p0 = new MotionEvent.PointerProperties();
            p0.id = 0;
            p0.toolType = MotionEvent.TOOL_TYPE_FINGER;
            MotionEvent.PointerProperties p1 = new MotionEvent.PointerProperties();
            p1.id = 1;
            p1.toolType = MotionEvent.TOOL_TYPE_FINGER;
            MotionEvent.PointerCoords c0 = new MotionEvent.PointerCoords();
            c0.x = 640f;
            c0.y = 380f;
            MotionEvent.PointerCoords c1 = new MotionEvent.PointerCoords();
            c1.x = 220f;
            c1.y = 400f;
            MotionEvent pointerDown = MotionEvent.obtain(
                    t0,
                    t0 + 24,
                    MotionEvent.ACTION_POINTER_DOWN | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT),
                    2,
                    new MotionEvent.PointerProperties[]{p0, p1},
                    new MotionEvent.PointerCoords[]{c0, c1},
                    0, 0, 1f, 1f, 0, 0, 0, 0);
            overlay.onSwipeTouchEvent(pointerDown, 0f, 0f);
            pointerDown.recycle();

            MotionEvent moveLeft = MotionEvent.obtain(t0, t0 + 40, MotionEvent.ACTION_MOVE, 520f, 380f, 0);
            overlay.onSwipeTouchEvent(moveLeft, 0f, 0f);
            moveLeft.recycle();

            MotionEvent upLeft = MotionEvent.obtain(t0, t0 + 52, MotionEvent.ACTION_UP, 520f, 380f, 0);
            overlay.onSwipeTouchEvent(upLeft, 0f, 0f);
            upLeft.recycle();

            // Multi-touch must NOT trigger swipe-delete-word.
            Assert.assertEquals("hello", ic.getEditable().toString());

            // Multi-touch rightward swipe must NOT trigger select-all.
            ic.resetCounters();
            MotionEvent down2 = MotionEvent.obtain(t0 + 100, t0 + 100, MotionEvent.ACTION_DOWN, 200f, 380f, 0);
            overlay.onSwipeTouchEvent(down2, 0f, 0f);
            down2.recycle();
            MotionEvent pointerDown2 = MotionEvent.obtain(
                    t0 + 100,
                    t0 + 112,
                    MotionEvent.ACTION_POINTER_DOWN | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT),
                    2,
                    new MotionEvent.PointerProperties[]{p0, p1},
                    new MotionEvent.PointerCoords[]{c0, c1},
                    0, 0, 1f, 1f, 0, 0, 0, 0);
            overlay.onSwipeTouchEvent(pointerDown2, 0f, 0f);
            pointerDown2.recycle();
            MotionEvent upRight = MotionEvent.obtain(t0 + 100, t0 + 130, MotionEvent.ACTION_UP, 450f, 380f, 0);
            overlay.onSwipeTouchEvent(upRight, 0f, 0f);
            upRight.recycle();
            Assert.assertEquals(0, ic.selectAllCalls);

            // A fresh single-finger leftward flick after multi-touch works normally again.
            MotionEvent down3 = MotionEvent.obtain(t0 + 200, t0 + 200, MotionEvent.ACTION_DOWN, 720f, 380f, 0);
            overlay.onSwipeTouchEvent(down3, 0f, 0f);
            down3.recycle();
            MotionEvent move3 = MotionEvent.obtain(t0 + 200, t0 + 220, MotionEvent.ACTION_MOVE, 600f, 380f, 0);
            overlay.onSwipeTouchEvent(move3, 0f, 0f);
            move3.recycle();
            MotionEvent up3 = MotionEvent.obtain(t0 + 200, t0 + 240, MotionEvent.ACTION_UP, 580f, 380f, 0);
            overlay.onSwipeTouchEvent(up3, 0f, 0f);
            up3.recycle();
            Assert.assertEquals("", ic.getEditable().toString());
        } finally {
            PixelBoardGesturesRuntime.onFinishInput();
            PixelBoardGesturesRuntime.invalidateCache();
        }
    }

    @Test
    public void refreshWordOverlayDoesNotInvokeBlockingInputConnectionIpc() {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences prefs = GboardPatchesSettings.preferences(context);
        prefs.edit().clear().commit();
        PixelBoardGesturesRuntime.invalidateCache();
        PixelBoardGesturesRuntime.writeWordsAboveLetters(prefs, true);
        PixelBoardGesturesRuntime.writeAutoEmojiSuggest(prefs, true);

        TestEditableInputConnection ic = new TestEditableInputConnection(context);
        EditorInfo normalEditor = new EditorInfo();
        normalEditor.inputType = InputType.TYPE_CLASS_TEXT;
        PixelBoardGesturesRuntime.bindInputConnectionForTest(ic, normalEditor);

        try {
            Assert.assertTrue(PixelBoardGesturesRuntime.setComposingTextWithLiveTracking(ic, "happy", 1));
            ic.resetCounters();

            NeoRgbOverlayView overlay = new NeoRgbOverlayView(context);
            overlay.layout(0, 0, 1080, 720);
            overlay.refreshWordOverlay();
            overlay.refreshWordOverlay();

            Assert.assertEquals(0, ic.getTextBeforeCursorCalls);
            Assert.assertEquals(0, ic.getExtractedTextCalls);
        } finally {
            PixelBoardGesturesRuntime.onFinishInput();
            PixelBoardGesturesRuntime.invalidateCache();
        }
    }

    @Test
    public void slotTwoSwipeUpPrioritizesContextualAutoEmojiOverTextCandidates() {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences prefs = GboardPatchesSettings.preferences(context);
        prefs.edit().clear().commit();
        PixelBoardGesturesRuntime.invalidateCache();
        PixelBoardGesturesRuntime.writeAutoEmojiSuggest(prefs, true);

        TestEditableInputConnection ic = new TestEditableInputConnection(context);
        EditorInfo normalEditor = new EditorInfo();
        normalEditor.inputType = InputType.TYPE_CLASS_TEXT;
        PixelBoardGesturesRuntime.bindInputConnectionForTest(ic, normalEditor);

        try {
            ic.commitText("happy", 1);
            PixelBoardGesturesRuntime.updateLatestCandidates(
                    Arrays.asList("happy", "happily", "happiness"));

            Assert.assertTrue(PixelBoardGesturesRuntime.performAcceptSuggestion(ic, 2));
            String result = ic.getEditable().toString();
            Assert.assertTrue("Expected contextual emoji for happy, got: " + result,
                    result.contains("😊"));
            Assert.assertFalse("Expected slot 2 to prioritize emoji over text candidate, got: " + result,
                    result.contains("happiness"));
        } finally {
            PixelBoardGesturesRuntime.onFinishInput();
            PixelBoardGesturesRuntime.invalidateCache();
        }
    }

    @Test
    public void fastTouchOriginZeroIpcCursorStepAndSortedOfflineLookupWork() {
        Assert.assertEquals(
                PixelBoardGesturesRuntime.GestureOrigin.SPACE,
                NeoRgbOverlayView.classifyTouchOriginFast(540f, 620f, 1080, 720));
        Assert.assertEquals(
                PixelBoardGesturesRuntime.GestureOrigin.BACKSPACE,
                NeoRgbOverlayView.classifyTouchOriginFast(980f, 450f, 1080, 720));
        Assert.assertEquals(
                PixelBoardGesturesRuntime.GestureOrigin.KEY,
                NeoRgbOverlayView.classifyTouchOriginFast(300f, 300f, 1080, 720));
        Assert.assertEquals(
                PixelBoardGesturesRuntime.GestureOrigin.KEY,
                NeoRgbOverlayView.classifyTouchOriginFast(540f, 620f, 0, 0));

        Context context = RuntimeEnvironment.getApplication();
        TestEditableInputConnection ic = new TestEditableInputConnection(context);
        try {
            ic.resetCounters();
            Assert.assertTrue(PixelBoardGesturesRuntime.dispatchCursorStepKeyEvent(ic, -3));
            Assert.assertEquals(0, ic.getExtractedTextCalls);
            Assert.assertEquals(6, ic.sentKeyEvents.size());
            Assert.assertEquals(KeyEvent.KEYCODE_DPAD_LEFT, ic.sentKeyEvents.get(0).getKeyCode());

            ic.resetCounters();
            Assert.assertTrue(PixelBoardGesturesRuntime.dispatchCursorStepKeyEvent(ic, 2));
            Assert.assertEquals(0, ic.getExtractedTextCalls);
            Assert.assertEquals(4, ic.sentKeyEvents.size());
            Assert.assertEquals(KeyEvent.KEYCODE_DPAD_RIGHT, ic.sentKeyEvents.get(0).getKeyCode());

            // Verify binary-search lookup across previously unsorted boundaries.
            PixelBoardGesturesRuntime.updateLatestCandidates(Collections.<String>emptyList());
            Assert.assertTrue(PixelBoardGesturesRuntime.resolveCandidatesForPrefix("biriy").contains("biriyani"));
            Assert.assertTrue(PixelBoardGesturesRuntime.resolveCandidatesForPrefix("chah").contains("chahiye"));
            Assert.assertTrue(PixelBoardGesturesRuntime.resolveCandidatesForPrefix("insh").contains("inshallah"));
            Assert.assertTrue(PixelBoardGesturesRuntime.resolveCandidatesForPrefix("puj").contains("puja"));
            Assert.assertTrue(PixelBoardGesturesRuntime.resolveCandidatesForPrefix("puj").contains("pujo"));
        } finally {
            PixelBoardGesturesRuntime.onFinishInput();
        }
    }

    private static final class TestEditableInputConnection extends BaseInputConnection {
        private final Editable editable;
        int getTextBeforeCursorCalls;
        int getExtractedTextCalls;
        int selectAllCalls;
        final List<KeyEvent> sentKeyEvents = new ArrayList<KeyEvent>();

        TestEditableInputConnection(Context context) {
            super(new View(context), true);
            this.editable = Editable.Factory.getInstance().newEditable("");
            Selection.setSelection(this.editable, 0);
        }

        void resetCounters() {
            getTextBeforeCursorCalls = 0;
            getExtractedTextCalls = 0;
            selectAllCalls = 0;
            sentKeyEvents.clear();
        }

        @Override
        public Editable getEditable() {
            return editable;
        }

        @Override
        public CharSequence getTextBeforeCursor(int n, int flags) {
            getTextBeforeCursorCalls++;
            return super.getTextBeforeCursor(n, flags);
        }

        @Override
        public boolean performContextMenuAction(int id) {
            if (id == android.R.id.selectAll) {
                selectAllCalls++;
                Selection.setSelection(editable, 0, editable.length());
                return true;
            }
            return super.performContextMenuAction(id);
        }

        @Override
        public ExtractedText getExtractedText(ExtractedTextRequest request, int flags) {
            getExtractedTextCalls++;
            ExtractedText out = new ExtractedText();
            out.text = editable.toString();
            out.selectionStart = Selection.getSelectionStart(editable);
            out.selectionEnd = Selection.getSelectionEnd(editable);
            return out;
        }

        @Override
        public boolean sendKeyEvent(KeyEvent event) {
            sentKeyEvents.add(event);
            return true;
        }
    }
}
