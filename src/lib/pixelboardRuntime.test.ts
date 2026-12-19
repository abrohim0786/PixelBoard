import test from "node:test";
import assert from "node:assert/strict";
import {
  DEFAULT_PIXELBOARD_SETTINGS,
  UNICODE_FONT_OPTIONS,
  WORDS_ABOVE_MAX,
  applyUnicodeFont,
  classifyWebSwipeGesture,
  computeSuggestionSlots,
  computeWordsAboveLettersPlacements,
} from "./pixelboardRuntime";

test("applyUnicodeFont supports all 13 distinct styles and preserves digits, emojis, and non-Latin scripts", () => {
  assert.equal(UNICODE_FONT_OPTIONS.length, 13);
  const rendered = new Set(UNICODE_FONT_OPTIONS.map((opt) => opt.preview));
  assert.equal(rendered.size, 13);

  const mixed = "Abc 123! 😊 नमस्ते";
  assert.equal(applyUnicodeFont(mixed, "normal"), mixed);
  const bold = applyUnicodeFont(mixed, "bold");
  assert.ok(bold.endsWith(" 123! 😊 नमस्ते"));
  assert.notEqual(bold, mixed);

  // Italic 'h' -> U+210E (Planck constant)
  assert.equal(applyUnicodeFont("hi", "italic").codePointAt(0), 0x210e);

  // Fraktur BMP exceptions C, H, I, R, Z
  const frak = [...applyUnicodeFont("CHIRZ", "fraktur")].map((c) => c.codePointAt(0));
  assert.deepEqual(frak, [0x212d, 0x210c, 0x2111, 0x211c, 0x2128]);

  // Double-struck BMP exceptions C, H, N, P, Q, R, Z
  const ds = [...applyUnicodeFont("CHNPQRZ", "double_struck")].map((c) => c.codePointAt(0));
  assert.deepEqual(ds, [0x2102, 0x210d, 0x2115, 0x2119, 0x211a, 0x211d, 0x2124]);
});

test("computeSuggestionSlots covers English, Hinglish/Benglish, Hindi, and autoEmojiSuggest toggle", () => {
  assert.equal(DEFAULT_PIXELBOARD_SETTINGS.autoEmojiSuggest, true);
  assert.equal(computeSuggestionSlots("grab coffee!", false, true).slot2Emoji, "☕");
  assert.equal(computeSuggestionSlots("thank you", false, true).slot2Emoji, "🙏");
  assert.equal(computeSuggestionSlots("eating biryani", false, true).slot2Emoji, "🍛");
  assert.equal(computeSuggestionSlots("bhalo acho", false, true).slot2Emoji, "😊");
  assert.equal(computeSuggestionSlots("गरम चाय", false, true).slot2Emoji, "☕");
  assert.equal(computeSuggestionSlots("grab coffee", false, false).slot2Emoji, "");
});

test("computeWordsAboveLettersPlacements caps at 5, prioritizes center candidate, and avoids adjacent keys", () => {
  const placed = computeWordsAboveLettersPlacements(
    "a",
    ["aq", "aw", "ae", "ar", "at", "ay", "au", "ai", "ao", "ap"],
    10
  );
  assert.equal(placed.length, WORDS_ABOVE_MAX);
  assert.equal(placed[0].word, "aw");

  for (let i = 0; i < placed.length; i++) {
    for (let j = i + 1; j < placed.length; j++) {
      const a = placed[i];
      const b = placed[j];
      assert.notEqual(a.letter, b.letter);
      assert.equal(a.row === b.row && Math.abs(a.col - b.col) <= 1, false);
    }
  }
});

test("classifyWebSwipeGesture separates all 6 gestures from Glide typing cleanly", () => {
  const base = {
    surfaceWidth: 900,
    swipeUpAccept: true,
    swipeDeleteWord: true,
    swipeSelectAll: true,
    spacebarCursor: true,
  };

  assert.equal(
    classifyWebSwipeGesture({
      ...base,
      originKey: "SPACE",
      startX: 400,
      startY: 220,
      endX: 445,
      endY: 222,
    }),
    "spacebar_cursor"
  );

  assert.equal(
    classifyWebSwipeGesture({
      ...base,
      originKey: "OTHER",
      startX: 120,
      startY: 200,
      endX: 125,
      endY: 140,
    }),
    "swipe_up_accept_left"
  );

  assert.equal(
    classifyWebSwipeGesture({
      ...base,
      originKey: "OTHER",
      startX: 450,
      startY: 200,
      endX: 455,
      endY: 140,
    }),
    "swipe_up_accept_center"
  );

  assert.equal(
    classifyWebSwipeGesture({
      ...base,
      originKey: "OTHER",
      startX: 780,
      startY: 200,
      endX: 785,
      endY: 140,
    }),
    "swipe_up_accept_right"
  );

  assert.equal(
    classifyWebSwipeGesture({
      ...base,
      originKey: "BACKSPACE",
      startX: 800,
      startY: 180,
      endX: 710,
      endY: 185,
    }),
    "swipe_delete_word"
  );

  assert.equal(
    classifyWebSwipeGesture({
      ...base,
      originKey: "OTHER",
      startX: 150,
      startY: 180,
      endX: 250,
      endY: 186,
    }),
    "swipe_select_all"
  );

  // Multi-key glide drag must return glide rather than delete or select-all
  assert.equal(
    classifyWebSwipeGesture({
      ...base,
      originKey: "OTHER",
      startX: 150,
      startY: 180,
      endX: 420,
      endY: 182,
      distinctKeys: 4,
    }),
    "glide"
  );
});
