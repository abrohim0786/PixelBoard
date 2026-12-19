package com.akshaykadam.pixelboard.extension.keyboard;

import android.content.Context;
import android.content.SharedPreferences;

import com.akshaykadam.pixelboard.extension.settings.GboardPatchesSettings;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@RunWith(RobolectricTestRunner.class)
public final class PixelBoardUnicodeFontsTest {
    @Test
    public void exposesAll13DistinctStyles() {
        List<String> styles = PixelBoardUnicodeFonts.allStyleIds();
        Assert.assertEquals(13, styles.size());
        Set<String> outputs = new HashSet<String>();
        for (int i = 0; i < styles.size(); i++) {
            String style = styles.get(i);
            String rendered = PixelBoardUnicodeFonts.samplePreview(style);
            Assert.assertFalse(rendered.isEmpty());
            outputs.add(rendered);
        }
        Assert.assertEquals(13, outputs.size());
    }

    @Test
    public void preservesDigitsPunctuationWhitespaceEmojisAndNonLatinScripts() {
        String sample = "Abc 123! 😊 नमस्ते चाय";
        String bold = PixelBoardUnicodeFonts.transform(sample, PixelBoardUnicodeFonts.STYLE_BOLD);
        Assert.assertTrue(bold.endsWith(" 123! 😊 नमस्ते चाय"));
        Assert.assertNotEquals(sample, bold);

        String normal = PixelBoardUnicodeFonts.transform(sample, PixelBoardUnicodeFonts.STYLE_NORMAL);
        Assert.assertEquals(sample, normal);
    }

    @Test
    public void mapsBmpUnicodeExceptionsCleanly() {
        String italic = PixelBoardUnicodeFonts.transform("hi", PixelBoardUnicodeFonts.STYLE_ITALIC);
        Assert.assertEquals(0x210E, italic.codePointAt(0));

        String fraktur = PixelBoardUnicodeFonts.transform("CHIRZ", PixelBoardUnicodeFonts.STYLE_FRAKTUR);
        Assert.assertEquals(0x212D, fraktur.codePointAt(0));
        Assert.assertEquals(0x210C, fraktur.codePointAt(1));
        Assert.assertEquals(0x2111, fraktur.codePointAt(2));
        Assert.assertEquals(0x211C, fraktur.codePointAt(3));
        Assert.assertEquals(0x2128, fraktur.codePointAt(4));

        String ds = PixelBoardUnicodeFonts.transform("CHNPQRZ", PixelBoardUnicodeFonts.STYLE_DOUBLE_STRUCK);
        Assert.assertEquals(0x2102, ds.codePointAt(0));
        Assert.assertEquals(0x210D, ds.codePointAt(1));
        Assert.assertEquals(0x2115, ds.codePointAt(2));
        Assert.assertEquals(0x2119, ds.codePointAt(3));
        Assert.assertEquals(0x211A, ds.codePointAt(4));
        Assert.assertEquals(0x211D, ds.codePointAt(5));
        Assert.assertEquals(0x2124, ds.codePointAt(6));
    }

    @Test
    public void preferencesPersistAndResetToNormal() {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences prefs = GboardPatchesSettings.preferences(context);
        prefs.edit().clear().commit();
        PixelBoardUnicodeFonts.invalidateCache();

        PixelBoardUnicodeFonts.ensureDefaults(prefs);
        Assert.assertEquals(PixelBoardUnicodeFonts.STYLE_NORMAL, PixelBoardUnicodeFonts.readStyle(prefs));
        Assert.assertFalse(PixelBoardUnicodeFonts.isStyledActive(context));

        Assert.assertTrue(PixelBoardUnicodeFonts.writeStyle(prefs, PixelBoardUnicodeFonts.STYLE_CIRCLED));
        Assert.assertEquals(PixelBoardUnicodeFonts.STYLE_CIRCLED, PixelBoardUnicodeFonts.getStyle(context));
        Assert.assertTrue(PixelBoardUnicodeFonts.isStyledActive(context));

        Assert.assertTrue(PixelBoardUnicodeFonts.resetToNormal(prefs));
        Assert.assertEquals(PixelBoardUnicodeFonts.STYLE_NORMAL, PixelBoardUnicodeFonts.getStyle(context));
        Assert.assertFalse(PixelBoardUnicodeFonts.isStyledActive(context));
    }

    @Test
    public void bypassesSensitiveAndStructuredEditorInfoFieldsCleanly() {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences prefs = GboardPatchesSettings.preferences(context);
        prefs.edit().clear().commit();
        PixelBoardUnicodeFonts.invalidateCache();
        PixelBoardUnicodeFonts.writeStyle(prefs, PixelBoardUnicodeFonts.STYLE_BOLD);

        int[] bypassInputTypes = new int[]{
                android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD,
                android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
                android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
                android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
                android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
                android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI,
                android.text.InputType.TYPE_CLASS_NUMBER,
                android.text.InputType.TYPE_CLASS_PHONE,
                android.text.InputType.TYPE_CLASS_DATETIME
        };

        for (int type : bypassInputTypes) {
            android.view.inputmethod.EditorInfo info = new android.view.inputmethod.EditorInfo();
            info.inputType = type;
            Assert.assertTrue(PixelBoardUnicodeFonts.shouldBypassForEditorInfo(info));
            Assert.assertEquals("Secret123",
                    PixelBoardUnicodeFonts.transformForEditor("Secret123", context, info).toString());
        }

        android.view.inputmethod.EditorInfo normalInfo = new android.view.inputmethod.EditorInfo();
        normalInfo.inputType = android.text.InputType.TYPE_CLASS_TEXT;
        Assert.assertFalse(PixelBoardUnicodeFonts.shouldBypassForEditorInfo(normalInfo));
        Assert.assertEquals(
                PixelBoardUnicodeFonts.transform("Hello", PixelBoardUnicodeFonts.STYLE_BOLD),
                PixelBoardUnicodeFonts.transformForEditor("Hello", context, normalInfo).toString());
    }
}
