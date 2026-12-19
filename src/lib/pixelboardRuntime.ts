import {
  DEFAULT_NEO_RGB_CONFIG,
  type NeoRgbConfig,
  formatSpeedMultiplier,
} from "./neoRgbEngine";

export type ClipboardDurationToken = "1" | "24" | "168" | "720" | "876000";

export type UnicodeFontStyleId =
  | "normal"
  | "bold"
  | "italic"
  | "bold_italic"
  | "script"
  | "fraktur"
  | "monospace"
  | "double_struck"
  | "sans_bold"
  | "small_caps"
  | "circled"
  | "squared"
  | "bubble";

export interface PixelBoardSettingsState {
  uiLanguage: string;
  aiWritingToolsEnabled: boolean;
  aiWritingToolsAllKeyboards: boolean;
  advancedVoiceEnabled: boolean;
  ramblerEnabled: boolean;
  ramblerVerbatimMode: boolean;
  expressiveLookEnabled: boolean;
  expressiveKeyBounceEnabled: boolean;
  googleSansEnabled: boolean;
  undoButtonEnabled: boolean;
  frequentEmojisEnabled: boolean;
  languageCycleSkipDuplicates: boolean;
  clipboardDuration: ClipboardDurationToken;
  autoCheckUpdates: boolean;
  swipeUpAccept: boolean;
  wordsAboveLetters: boolean;
  swipeDeleteWord: boolean;
  swipeSelectAll: boolean;
  spacebarCursor: boolean;
  autoEmojiSuggest: boolean;
  unicodeFontStyle: UnicodeFontStyleId;
  neoRgb: NeoRgbConfig;
}

export const DEFAULT_PIXELBOARD_SETTINGS: PixelBoardSettingsState = {
  uiLanguage: "en",
  aiWritingToolsEnabled: true,
  aiWritingToolsAllKeyboards: true,
  advancedVoiceEnabled: true,
  ramblerEnabled: true,
  ramblerVerbatimMode: false,
  expressiveLookEnabled: true,
  expressiveKeyBounceEnabled: true,
  googleSansEnabled: true,
  undoButtonEnabled: true,
  frequentEmojisEnabled: false,
  languageCycleSkipDuplicates: false,
  clipboardDuration: "24",
  autoCheckUpdates: true,
  swipeUpAccept: true,
  wordsAboveLetters: false,
  swipeDeleteWord: true,
  swipeSelectAll: true,
  spacebarCursor: true,
  autoEmojiSuggest: true,
  unicodeFontStyle: "normal",
  neoRgb: { ...DEFAULT_NEO_RGB_CONFIG },
};

const SMALL_CAPS_LOWER = [
  "\u1D00", "\u0299", "\u1D04", "\u1D05", "\u1D07", "\uA730", "\u0262", "\u029C", "\u026A",
  "\u1D0A", "\u1D0B", "\u029F", "\u1D0D", "\u0274", "\u1D0F", "\u1D18", "\u01EB", "\u0280",
  "\uA731", "\u1D1B", "\u1D1C", "\u1D20", "\u1D21", "x", "\u028F", "\u1D22",
];

const FRAKTUR_UPPER_EXCEPTIONS: Record<number, number> = {
  67: 0x212d, // C
  72: 0x210c, // H
  73: 0x2111, // I
  82: 0x211c, // R
  90: 0x2128, // Z
};

const DOUBLE_STRUCK_UPPER_EXCEPTIONS: Record<number, number> = {
  67: 0x2102, // C
  72: 0x210d, // H
  78: 0x2115, // N
  80: 0x2119, // P
  81: 0x211a, // Q
  82: 0x211d, // R
  90: 0x2124, // Z
};

export function applyUnicodeFont(
  input: string,
  style: UnicodeFontStyleId
): string {
  if (!input || style === "normal") return input;
  let out = "";
  for (const ch of input) {
    const cp = ch.codePointAt(0);
    if (cp === undefined) continue;
    if (cp >= 65 && cp <= 90) {
      const idx = cp - 65;
      switch (style) {
        case "bold":
          out += String.fromCodePoint(0x1d400 + idx);
          break;
        case "italic":
          out += String.fromCodePoint(0x1d434 + idx);
          break;
        case "bold_italic":
          out += String.fromCodePoint(0x1d468 + idx);
          break;
        case "script":
          out += String.fromCodePoint(0x1d4d0 + idx);
          break;
        case "fraktur":
          out += String.fromCodePoint(
            FRAKTUR_UPPER_EXCEPTIONS[cp] ?? 0x1d504 + idx
          );
          break;
        case "monospace":
          out += String.fromCodePoint(0x1d670 + idx);
          break;
        case "double_struck":
          out += String.fromCodePoint(
            DOUBLE_STRUCK_UPPER_EXCEPTIONS[cp] ?? 0x1d538 + idx
          );
          break;
        case "sans_bold":
          out += String.fromCodePoint(0x1d5d4 + idx);
          break;
        case "small_caps":
          out += ch;
          break;
        case "circled":
          out += String.fromCodePoint(0x24b6 + idx);
          break;
        case "squared":
          out += String.fromCodePoint(0x1f130 + idx);
          break;
        case "bubble":
          out += String.fromCodePoint(0x1f150 + idx);
          break;
        default:
          out += ch;
      }
    } else if (cp >= 97 && cp <= 122) {
      const idx = cp - 97;
      switch (style) {
        case "bold":
          out += String.fromCodePoint(0x1d41a + idx);
          break;
        case "italic":
          out += String.fromCodePoint(cp === 104 ? 0x210e : 0x1d44e + idx);
          break;
        case "bold_italic":
          out += String.fromCodePoint(0x1d482 + idx);
          break;
        case "script":
          out += String.fromCodePoint(0x1d4ea + idx);
          break;
        case "fraktur":
          out += String.fromCodePoint(0x1d51e + idx);
          break;
        case "monospace":
          out += String.fromCodePoint(0x1d68a + idx);
          break;
        case "double_struck":
          out += String.fromCodePoint(0x1d552 + idx);
          break;
        case "sans_bold":
          out += String.fromCodePoint(0x1d5ee + idx);
          break;
        case "small_caps":
          out += SMALL_CAPS_LOWER[idx] ?? ch;
          break;
        case "circled":
          out += String.fromCodePoint(0x24d0 + idx);
          break;
        case "squared":
          out += String.fromCodePoint(0x1f130 + idx);
          break;
        case "bubble":
          out += String.fromCodePoint(0x1f150 + idx);
          break;
        default:
          out += ch;
      }
    } else {
      out += ch;
    }
  }
  return out;
}

export const UNICODE_FONT_OPTIONS: Array<{
  id: UnicodeFontStyleId;
  label: string;
  preview: string;
}> = (
  [
    ["normal", "Normal (Default)"],
    ["bold", "Bold Serif"],
    ["italic", "Italic Serif"],
    ["bold_italic", "Bold Italic"],
    ["script", "Cursive Script"],
    ["fraktur", "Fraktur Gothic"],
    ["monospace", "Monospace"],
    ["double_struck", "Double-Struck"],
    ["sans_bold", "Sans Bold"],
    ["small_caps", "Small Caps"],
    ["circled", "Circled"],
    ["squared", "Squared"],
    ["bubble", "Bubble Filled"],
  ] as Array<[UnicodeFontStyleId, string]>
).map(([id, label]) => ({
  id,
  label,
  preview: applyUnicodeFont("PixelBoard", id),
}));

export interface PhenotypeOverrideEntry {
  flag: string;
  value: string;
  source: string;
}

export function computeActivePhenotypeOverrides(
  s: PixelBoardSettingsState
): PhenotypeOverrideEntry[] {
  return [
    {
      flag: "top_rounded_keyboard",
      value: String(s.expressiveLookEnabled),
      source: "GboardExpressiveLookSettings",
    },
    {
      flag: "top_rounded_keyboard_radius",
      value: s.expressiveLookEnabled ? "28.0dp" : "20.0dp",
      source: "GboardExpressiveLookSettings",
    },
    {
      flag: "belka_rounded_keyboard",
      value: String(s.expressiveLookEnabled),
      source: "GboardRoundedKeysSettings",
    },
    {
      flag: "google_sans_flex",
      value: String(s.googleSansEnabled),
      source: "GboardGoogleSansSettings",
    },
    {
      flag: "gm3_expressive",
      value: String(s.googleSansEnabled),
      source: "GboardGoogleSansSettings",
    },
    {
      flag: "undo_proactive_post_correction",
      value: String(s.undoButtonEnabled),
      source: "GboardUndoSettings",
    },
    {
      flag: "undo_max_chunk",
      value: s.undoButtonEnabled ? "1000000" : "default",
      source: "GboardUndoSettings",
    },
    {
      flag: "enable_frequent_emoji_recent_Tab",
      value: String(s.frequentEmojisEnabled),
      source: "GboardEmojiSettings",
    },
    {
      flag: "clipboard_history_retention",
      value: `${s.clipboardDuration}h`,
      source: "GboardClipboardHistorySettings",
    },
    {
      flag: "writing_tools_all_keyboards",
      value: String(s.aiWritingToolsEnabled && s.aiWritingToolsAllKeyboards),
      source: "GboardAiWritingToolsSettings",
    },
    {
      flag: "rambler_dictation_enabled",
      value: String(s.advancedVoiceEnabled && s.ramblerEnabled),
      source: "GboardRamblerSettings",
    },
    {
      flag: "neo_rgb_enabled",
      value: String(s.neoRgb.enabled),
      source: "GboardNeoRgbSettings",
    },
    {
      flag: "neo_rgb_mode",
      value: `${s.neoRgb.mode} (${s.neoRgb.tapEffect}, ${formatSpeedMultiplier(s.neoRgb.speedPercent)})`,
      source: "GboardNeoRgbRuntime",
    },
    {
      flag: "neo_rgb_swipe_trail",
      value: String(s.neoRgb.swipeTrailEnabled),
      source: "GboardNeoRgbSettings",
    },
    {
      flag: "neo_rgb_long_press_full_rgb",
      value: String(s.neoRgb.longPressFullRgb),
      source: "GboardNeoRgbSettings",
    },
    {
      flag: "pb_gestures_and_smart_typing",
      value: `swipeUp=${s.swipeUpAccept}, wordsAbove=${s.wordsAboveLetters}, delWord=${s.swipeDeleteWord}, selectAll=${s.swipeSelectAll}, cursor=${s.spacebarCursor}, autoEmoji=${s.autoEmojiSuggest}`,
      source: "PixelBoardGesturesRuntime",
    },
    {
      flag: "pb_unicode_font_style",
      value: s.unicodeFontStyle,
      source: "PixelBoardUnicodeFonts",
    },
  ];
}

const WORD_TO_EMOJI: Record<string, string> = {
  coffee: "☕",
  meeting: "📅",
  pixel: "📱",
  keyboard: "⌨️",
  pixelboard: "⌨️",
  voice: "🎙️",
  happy: "😊",
  smile: "😊",
  love: "❤️",
  heart: "❤️",
  fire: "🔥",
  lit: "🔥",
  fast: "⚡",
  check: "✅",
  idea: "💡",
  home: "🏠",
  party: "🎉",
  celebrate: "🥳",
  birthday: "🎂",
  music: "🎵",
  thanks: "🙏",
  "thank you": "🙏",
  sorry: "🙏",
  congrats: "🎉",
  good: "👍",
  great: "👍",
  hello: "👋",
  bye: "👋",
  pizza: "🍕",
  chai: "☕",
  // Hinglish / Benglish (en_in)
  namaste: "🙏",
  namaskar: "🙏",
  nomoshkar: "🙏",
  shukriya: "🙏",
  dhanyavaad: "🙏",
  dhonnobad: "🙏",
  biryani: "🍛",
  samosa: "🥟",
  mithai: "🍬",
  mishti: "🍬",
  diwali: "🪔",
  holi: "🎨",
  eid: "🌙",
  bhalo: "😊",
  valo: "😊",
  khush: "😊",
  pyaar: "❤️",
  pyar: "❤️",
  bhalobashi: "❤️",
  dil: "❤️",
  bhai: "🤝",
  yaar: "🤝",
  bondhu: "🤝",
  dost: "🤝",
  mast: "🔥",
  darun: "🔥",
  fatafati: "🔥",
  cricket: "🏏",
  india: "🇮🇳",
  bharat: "🇮🇳",
  khana: "🍽️",
  paani: "💧",
  // Hindi Devanagari
  नमस्ते: "🙏",
  चाय: "☕",
  प्यार: "❤️",
  खुश: "😊",
  धन्यवाद: "🙏",
  दिवाली: "🪔",
  बधाई: "🎉",
  मस्त: "🔥",
  क्रिकेट: "🏏",
};

const WORD_COMPLETIONS: Record<string, string> = {
  hel: "hello",
  pix: "PixelBoard",
  ram: "Rambler",
  key: "keyboard",
  mee: "meeting",
  wri: "writing",
  tha: "thanks",
  tom: "tomorrow",
  pro: "professional",
  qui: "quickly",
  bir: "biryani",
  nam: "namaste",
};

export interface SuggestionSlots {
  slot0Verbatim: string;
  slot1Completion: string;
  slot2Emoji: string;
}

function foldEmojiToken(token: string): string {
  return token
    .trim()
    .replace(/[.,!?:;'"()[\]{}]+$/g, "")
    .normalize("NFKD")
    .replace(/[\u0300-\u036f]/g, "")
    .toLowerCase();
}

/**
 * Replicates GboardCandidateEmojiRuntime + PixelBoardEmojiSuggester slot assignment:
 * Slot 0 (left): verbatim input
 * Slot 1 (center): primary word auto-completion
 * Slot 2 (right): contextual emoji prediction (respects autoEmojiSuggest toggle)
 */
export function computeSuggestionSlots(
  draftText: string,
  frequentEmojisEnabled: boolean,
  autoEmojiSuggest = true
): SuggestionSlots {
  const tokens = draftText.trim().split(/\s+/).filter(Boolean);
  const lastRaw = tokens[tokens.length - 1] ?? "";
  const lastLower = lastRaw.toLowerCase().replace(/[^a-z]/g, "");

  let completion = "the";
  if (lastLower.length > 0) {
    const matchedKey = Object.keys(WORD_COMPLETIONS).find((prefix) =>
      lastLower.startsWith(prefix)
    );
    if (matchedKey) {
      completion = WORD_COMPLETIONS[matchedKey];
    } else if (lastLower.length >= 2) {
      completion = `${lastLower}s`;
    }
  }

  let emoji = "";
  if (autoEmojiSuggest) {
    emoji = frequentEmojisEnabled ? "✨" : "😊";
    if (tokens.length >= 2) {
      const twoWord = `${foldEmojiToken(tokens[tokens.length - 2])} ${foldEmojiToken(lastRaw)}`;
      if (WORD_TO_EMOJI[twoWord]) {
        emoji = WORD_TO_EMOJI[twoWord];
        return {
          slot0Verbatim: lastRaw || "PixelBoard",
          slot1Completion: completion,
          slot2Emoji: emoji,
        };
      }
    }
    for (const token of [...tokens].reverse()) {
      const clean = foldEmojiToken(token);
      if (WORD_TO_EMOJI[clean]) {
        emoji = WORD_TO_EMOJI[clean];
        break;
      }
    }
  }

  return {
    slot0Verbatim: lastRaw || "PixelBoard",
    slot1Completion: completion,
    slot2Emoji: emoji,
  };
}

export const WORDS_ABOVE_MAX = 5;

const QWERTY_COORDS: Record<string, { row: number; col: number }> = (() => {
  const map: Record<string, { row: number; col: number }> = {};
  const rows = [
    ["q", "w", "e", "r", "t", "y", "u", "i", "o", "p"],
    ["a", "s", "d", "f", "g", "h", "j", "k", "l"],
    ["z", "x", "c", "v", "b", "n", "m"],
  ];
  rows.forEach((rowKeys, row) => {
    rowKeys.forEach((k, col) => {
      map[k] = { row, col };
    });
  });
  return map;
})();

export interface WordsAboveKeyPlacement {
  word: string;
  typedPrefix: string;
  completionTail: string;
  letter: string;
  row: number;
  col: number;
  candidateIndex: number;
}

export function computeWordsAboveLettersPlacements(
  typedPrefix: string,
  candidates: string[],
  maxWords = WORDS_ABOVE_MAX
): WordsAboveKeyPlacement[] {
  if (!candidates || candidates.length === 0) return [];
  const limit = Math.max(1, Math.min(WORDS_ABOVE_MAX, maxWords));
  const prefix = typedPrefix ?? "";
  const foldedPrefix = prefix.trim().toLowerCase();

  const order: number[] = [];
  if (candidates.length >= 2) order.push(1);
  for (let i = 0; i < candidates.length; i++) {
    if (!(candidates.length >= 2 && i === 1)) order.push(i);
  }

  const placed: WordsAboveKeyPlacement[] = [];
  const usedWords = new Set<string>();
  const usedSlots: Array<{ letter: string; row: number; col: number }> = [];

  for (const idx of order) {
    if (placed.length >= limit) break;
    const word = candidates[idx];
    if (!word || word.includes(" ")) continue;
    const foldedWord = word.trim().toLowerCase();
    if (usedWords.has(foldedWord) || word.length <= prefix.length) continue;
    if (!word.slice(0, prefix.length).toLowerCase().startsWith(foldedPrefix)) {
      continue;
    }
    const nextLetter = word.charAt(prefix.length).toLowerCase();
    const coord = QWERTY_COORDS[nextLetter];
    if (!coord) continue;
    const clashes = usedSlots.some(
      (s) =>
        s.letter === nextLetter ||
        (s.row === coord.row && Math.abs(s.col - coord.col) <= 1)
    );
    if (clashes) continue;

    usedWords.add(foldedWord);
    usedSlots.push({ letter: nextLetter, row: coord.row, col: coord.col });
    placed.push({
      word,
      typedPrefix: word.slice(0, prefix.length),
      completionTail: word.slice(prefix.length),
      letter: nextLetter,
      row: coord.row,
      col: coord.col,
      candidateIndex: idx,
    });
  }
  return placed;
}

export type WebSwipeGestureAction =
  | "none"
  | "swipe_up_accept_left"
  | "swipe_up_accept_center"
  | "swipe_up_accept_right"
  | "swipe_delete_word"
  | "swipe_select_all"
  | "spacebar_cursor"
  | "glide";

export interface ClassifyWebSwipeParams {
  originKey: "SPACE" | "BACKSPACE" | "OTHER";
  startX: number;
  startY: number;
  endX: number;
  endY: number;
  surfaceWidth: number;
  distinctKeys?: number;
  hasHorizontalReversal?: boolean;
  swipeUpAccept: boolean;
  swipeDeleteWord: boolean;
  swipeSelectAll: boolean;
  spacebarCursor: boolean;
}

export function classifyWebSwipeGesture(
  p: ClassifyWebSwipeParams
): WebSwipeGestureAction {
  const dx = p.endX - p.startX;
  const dy = p.endY - p.startY;
  const absDx = Math.abs(dx);
  const absDy = Math.abs(dy);
  const distinctKeys = p.distinctKeys ?? 1;
  const reversal = Boolean(p.hasHorizontalReversal);

  if (p.originKey === "SPACE" && p.spacebarCursor && absDx >= 27) {
    return "spacebar_cursor";
  }

  if (
    p.swipeUpAccept &&
    dy <= -32 &&
    absDy > absDx * 1.05 &&
    !reversal &&
    distinctKeys <= 2
  ) {
    const frac =
      p.surfaceWidth > 0
        ? Math.max(0, Math.min(1, p.startX / p.surfaceWidth))
        : 0.5;
    if (frac < 0.33) return "swipe_up_accept_left";
    if (frac < 0.67) return "swipe_up_accept_center";
    return "swipe_up_accept_right";
  }

  const inBand = absDy <= 40 && absDx > absDy * 1.5;
  if (inBand && !reversal && distinctKeys <= 2) {
    if (p.swipeDeleteWord && dx <= -65) {
      return "swipe_delete_word";
    }
    if (p.swipeSelectAll && p.originKey !== "SPACE" && dx >= 75) {
      return "swipe_select_all";
    }
  }

  if (distinctKeys >= 2 || reversal || absDx > 36) {
    return "glide";
  }
  return "none";
}

/**
 * Simulates Rambler natural voice dictation cleanup vs Verbatim Dictation mode.
 */
export function processRamblerDictation(
  spokenRaw: string,
  verbatimMode: boolean
): string {
  const trimmed = spokenRaw.trim();
  if (!trimmed) return "";
  if (verbatimMode) {
    return trimmed;
  }

  let cleaned = trimmed
    // Handle self-corrections like "at two actually three" or "tuesday no wednesday"
    .replace(/\b(\w+)\s+(?:actually|i mean|sorry|no)\s+(\w+)\b/gi, "$2")
    // Strip filler words
    .replace(/\b(?:um+|uh+|ah+|er+|erm+)\b,?\s*/gi, "")
    .replace(/\s{2,}/g, " ")
    .trim();

  if (cleaned.length > 0) {
    cleaned = cleaned.charAt(0).toUpperCase() + cleaned.slice(1);
    if (!/[.!?]$/.test(cleaned)) {
      cleaned += ".";
    }
  }
  return cleaned;
}

export type WritingToolTone =
  | "proofread"
  | "professional"
  | "casual"
  | "concise"
  | "emotive";

export function applyWritingTool(text: string, tone: WritingToolTone): string {
  const base = text.trim();
  if (!base) return "";

  const proofread = (input: string) => {
    let out = input
      .replace(/\bteh\b/gi, "the")
      .replace(/\brecieve\b/gi, "receive")
      .replace(/\bseperate\b/gi, "separate")
      .replace(/\bi\b/g, "I")
      .replace(/\s+([,.!?])/g, "$1")
      .replace(/\s{2,}/g, " ")
      .trim();
    if (out.length > 0) {
      out = out.charAt(0).toUpperCase() + out.slice(1);
      if (!/[.!?]$/.test(out)) out += ".";
    }
    return out;
  };

  const fixed = proofread(base);
  switch (tone) {
    case "proofread":
      return fixed;
    case "professional":
      return `Please note: ${fixed.charAt(0).toLowerCase() + fixed.slice(1)} Best regards.`;
    case "casual":
      return `Hey! ${fixed.replace(/\.$/, "")} :)`;
    case "concise": {
      const words = fixed.split(/\s+/);
      if (words.length <= 7) return fixed;
      return words.slice(0, 7).join(" ").replace(/[,.!?]*$/, "") + ".";
    }
    case "emotive":
      return `${fixed.replace(/\.$/, "")}! ✨`;
  }
}

export const RAW_LANGUAGE_CYCLE_LIST = [
  "English (US)",
  "English + German",
  "German + English",
  "Hindi (Transliteration)",
  "Japanese (12-Key)",
];

export function effectiveLanguageCycleList(skipDuplicates: boolean): string[] {
  if (!skipDuplicates) return RAW_LANGUAGE_CYCLE_LIST;
  const seenPairs = new Set<string>();
  return RAW_LANGUAGE_CYCLE_LIST.filter((entry) => {
    if (!entry.includes("+")) return true;
    const normalized = entry
      .split("+")
      .map((part) => part.trim().toLowerCase())
      .sort()
      .join("+");
    if (seenPairs.has(normalized)) return false;
    seenPairs.add(normalized);
    return true;
  });
}

export interface ClipboardItem {
  id: string;
  text: string;
  pinned: boolean;
  isScreenshotChip?: boolean;
  createdAtLabel: string;
}

export const INITIAL_CLIPBOARD_ITEMS: ClipboardItem[] = [
  {
    id: "clip-1",
    text: "Screenshot_20261216_PixelBoard.png (Extracted OCR)",
    pinned: false,
    isScreenshotChip: true,
    createdAtLabel: "Just now",
  },
  {
    id: "clip-2",
    text: "com.akshaykadam.pixelboard",
    pinned: true,
    createdAtLabel: "Pinned",
  },
  {
    id: "clip-3",
    text: "https://raw.githubusercontent.com/Akshayykadam/PixelBoard/main/patches-bundle.json",
    pinned: false,
    createdAtLabel: "14m ago",
  },
];
