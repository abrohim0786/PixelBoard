package com.akshaykadam.pixelboard.extension.keyboard;

import android.content.Context;
import android.content.SharedPreferences;

import com.akshaykadam.pixelboard.extension.emoji.PixelBoardEmojiSuggester;
import com.akshaykadam.pixelboard.extension.settings.GboardPatchesSettings;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.util.ArrayList;
import java.util.Arrays;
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

        Assert.assertEquals(
                PixelBoardGesturesRuntime.GestureAction.SPACEBAR_CURSOR,
                PixelBoardGesturesRuntime.classifySwipeGesture(
                        PixelBoardGesturesRuntime.GestureOrigin.SPACE,
                        500f, 800f, 540f, 802f, 1080, 1f, 1, false, cfg));

        Assert.assertEquals(
                PixelBoardGesturesRuntime.GestureAction.SWIPE_UP_ACCEPT_LEFT,
                PixelBoardGesturesRuntime.classifySwipeGesture(
                        PixelBoardGesturesRuntime.GestureOrigin.KEY,
                        150f, 600f, 155f, 540f, 1080, 1f, 1, false, cfg));

        Assert.assertEquals(
                PixelBoardGesturesRuntime.GestureAction.SWIPE_UP_ACCEPT_CENTER,
                PixelBoardGesturesRuntime.classifySwipeGesture(
                        PixelBoardGesturesRuntime.GestureOrigin.KEY,
                        540f, 600f, 545f, 540f, 1080, 1f, 1, false, cfg));

        Assert.assertEquals(
                PixelBoardGesturesRuntime.GestureAction.SWIPE_UP_ACCEPT_RIGHT,
                PixelBoardGesturesRuntime.classifySwipeGesture(
                        PixelBoardGesturesRuntime.GestureOrigin.KEY,
                        920f, 600f, 922f, 540f, 1080, 1f, 1, false, cfg));

        Assert.assertEquals(
                PixelBoardGesturesRuntime.GestureAction.SWIPE_DELETE_WORD,
                PixelBoardGesturesRuntime.classifySwipeGesture(
                        PixelBoardGesturesRuntime.GestureOrigin.BACKSPACE,
                        960f, 620f, 880f, 625f, 1080, 1f, 1, false, cfg));

        Assert.assertEquals(
                PixelBoardGesturesRuntime.GestureAction.SWIPE_SELECT_ALL,
                PixelBoardGesturesRuntime.classifySwipeGesture(
                        PixelBoardGesturesRuntime.GestureOrigin.KEY,
                        140f, 560f, 240f, 565f, 1080, 1f, 1, false, cfg));

        // Multi-key / curved glide stays GLIDE_TYPING (no accidental delete or select-all)
        Assert.assertEquals(
                PixelBoardGesturesRuntime.GestureAction.GLIDE_TYPING,
                PixelBoardGesturesRuntime.classifySwipeGesture(
                        PixelBoardGesturesRuntime.GestureOrigin.KEY,
                        140f, 560f, 340f, 562f, 1080, 1f, 4, false, cfg));
        Assert.assertEquals(
                PixelBoardGesturesRuntime.GestureAction.GLIDE_TYPING,
                PixelBoardGesturesRuntime.classifySwipeGesture(
                        PixelBoardGesturesRuntime.GestureOrigin.KEY,
                        500f, 560f, 410f, 562f, 1080, 1f, 1, true, cfg));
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
}
