import {
  DEFAULT_NEO_RGB_CONFIG,
  type NeoRgbConfig,
  formatSpeedMultiplier,
} from "./neoRgbEngine";

export type ClipboardDurationToken = "1" | "24" | "168" | "720" | "876000";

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
  neoRgb: { ...DEFAULT_NEO_RGB_CONFIG },
};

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
      flag: "native_gestures_and_emoji_defaults",
      value: "glide=true, cursor=true, delete=true, emoji=true",
      source: "GboardAiWritingToolsRuntime",
    },
  ];
}

const WORD_TO_EMOJI: Record<string, string> = {
  coffee: "☕",
  meeting: "📅",
  pixel: "📱",
  keyboard: "⌨️",
  voice: "🎙️",
  happy: "😊",
  love: "❤️",
  fire: "🔥",
  fast: "⚡",
  check: "✅",
  idea: "💡",
  home: "🏠",
  party: "🎉",
  music: "🎵",
  thanks: "🙏",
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
};

export interface SuggestionSlots {
  slot0Verbatim: string;
  slot1Completion: string;
  slot2Emoji: string;
}

/**
 * Replicates GboardCandidateEmojiRuntime slot assignment (RELEASE_NOTES.md):
 * Slot 0 (left): verbatim input
 * Slot 1 (center): primary word auto-completion
 * Slot 2 (right): contextual emoji prediction
 */
export function computeSuggestionSlots(
  draftText: string,
  frequentEmojisEnabled: boolean
): SuggestionSlots {
  const tokens = draftText.trim().split(/\s+/);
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

  let emoji = frequentEmojisEnabled ? "✨" : "😊";
  for (const token of [...tokens].reverse()) {
    const clean = token.toLowerCase().replace(/[^a-z]/g, "");
    if (WORD_TO_EMOJI[clean]) {
      emoji = WORD_TO_EMOJI[clean];
      break;
    }
  }

  return {
    slot0Verbatim: lastRaw || "PixelBoard",
    slot1Completion: completion,
    slot2Emoji: emoji,
  };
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
