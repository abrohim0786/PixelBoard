package com.akshaykadam.pixelboard.extension.keyboard;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.Editable;
import android.text.InputType;
import android.text.Selection;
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

    private static final class TestEditableInputConnection extends BaseInputConnection {
        private final Editable editable;

        TestEditableInputConnection(Context context) {
            super(new View(context), true);
            this.editable = Editable.Factory.getInstance().newEditable("");
            Selection.setSelection(this.editable, 0);
        }

        @Override
        public Editable getEditable() {
            return editable;
        }

        @Override
        public boolean performContextMenuAction(int id) {
            if (id == android.R.id.selectAll) {
                Selection.setSelection(editable, 0, editable.length());
                return true;
            }
            return super.performContextMenuAction(id);
        }

        @Override
        public ExtractedText getExtractedText(ExtractedTextRequest request, int flags) {
            ExtractedText out = new ExtractedText();
            out.text = editable.toString();
            out.selectionStart = Selection.getSelectionStart(editable);
            out.selectionEnd = Selection.getSelectionEnd(editable);
            return out;
        }
    }
}
