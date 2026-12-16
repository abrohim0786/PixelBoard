import React, { useCallback, useEffect, useMemo, useRef, useState } from "react";
import {
  Clipboard,
  Delete,
  Globe,
  Mic,
  Minimize2,
  Pin,
  PinOff,
  RotateCcw,
  Sparkles,
  Trash2,
  Undo2,
  Wand2,
  X,
} from "lucide-react";
import {
  KEYBOARD_THEME_PRESETS,
  type KeyboardThemePreset,
  contrastRatio,
  deriveMenuCardColor,
  deriveSurfaceColor,
  ensureContrastingIcon,
  isDarkColor,
} from "../lib/keyboardThemeColors";
import {
  type ClipboardItem,
  INITIAL_CLIPBOARD_ITEMS,
  type PixelBoardSettingsState,
  type WritingToolTone,
  applyWritingTool,
  computeSuggestionSlots,
  effectiveLanguageCycleList,
  processRamblerDictation,
} from "../lib/pixelboardRuntime";
import {
  NEO_RGB_MODE_OPTIONS,
  TapWaveRingBuffer,
  computeSpeedMultiplier,
  drawNeoRgbFrame,
  formatSpeedMultiplier,
  shouldPauseLoop,
} from "../lib/neoRgbEngine";

interface KeyboardPreviewProps {
  settings: PixelBoardSettingsState;
  pulseKey: number;
}

const KEY_ROWS = [
  ["q", "w", "e", "r", "t", "y", "u", "i", "o", "p"],
  ["a", "s", "d", "f", "g", "h", "j", "k", "l"],
  ["SHIFT", "z", "x", "c", "v", "b", "n", "m", "BACKSPACE"],
];

const RAMBLER_SAMPLES = [
  "um let's meet at two actually three pm for coffee",
  "uh i will recieve teh seperate report on tuesday no wednesday",
  "ah hey can you send the PixelBoard APK link thanks",
];

export const KeyboardPreview: React.FC<KeyboardPreviewProps> = ({
  settings,
  pulseKey,
}) => {
  const [theme, setTheme] = useState<KeyboardThemePreset>(
    KEYBOARD_THEME_PRESETS[0]
  );
  const [customBg, setCustomBg] = useState(theme.keyboardBg);
  const [customAccent, setCustomAccent] = useState(theme.accent);
  const [text, setText] = useState("Hey, let's check PixelBoard coffee ");
  const [undoStack, setUndoStack] = useState<string[]>([
    "Hey, let's check ",
  ]);
  const [shifted, setShifted] = useState(false);
  const [activeTool, setActiveTool] = useState<
    "none" | "writing" | "voice" | "clipboard"
  >("none");
  const [voiceMinimized, setVoiceMinimized] = useState(false);
  const [voiceInput, setVoiceInput] = useState(RAMBLER_SAMPLES[0]);
  const [clipboardItems, setClipboardItems] = useState<ClipboardItem[]>(
    INITIAL_CLIPBOARD_ITEMS
  );
  const [langIndex, setLangIndex] = useState(0);
  const [lastTappedKey, setLastTappedKey] = useState<string | null>(null);

  const keyboardSurfaceRef = useRef<HTMLDivElement | null>(null);
  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const tapBufferRef = useRef(new TapWaveRingBuffer());
  const phaseRef = useRef(0);
  const lastFrameMsRef = useRef(0);
  const rafIdRef = useRef<number | null>(null);
  const neoConfigRef = useRef(settings.neoRgb);
  const expressiveLookRef = useRef(settings.expressiveLookEnabled);
  neoConfigRef.current = settings.neoRgb;
  expressiveLookRef.current = settings.expressiveLookEnabled;

  const neoActive = settings.neoRgb.enabled;
  const neoOledActive = neoActive && settings.neoRgb.oledBacking;

  const activeKeyboardBg = neoOledActive
    ? "#090C12"
    : customBg || theme.keyboardBg;
  const activeAccent = customAccent || theme.accent;
  const darkKeyboard = neoOledActive ? true : isDarkColor(activeKeyboardBg);

  const derivedSurface = useMemo(
    () =>
      neoOledActive
        ? "#182030"
        : deriveSurfaceColor(activeKeyboardBg, activeAccent, 0.14),
    [activeKeyboardBg, activeAccent, neoOledActive]
  );
  const derivedMenuCard = useMemo(
    () =>
      neoOledActive
        ? "#121824"
        : deriveMenuCardColor(activeKeyboardBg, activeAccent),
    [activeKeyboardBg, activeAccent, neoOledActive]
  );
  const keyFillColor = useMemo(() => {
    if (neoOledActive) {
      return "#141A26";
    }
    if (customBg.toLowerCase() === theme.keyboardBg.toLowerCase()) {
      return theme.keyFill;
    }
    return deriveSurfaceColor(
      activeKeyboardBg,
      "#FFFFFF",
      darkKeyboard ? 0.12 : 0.72
    );
  }, [activeKeyboardBg, customBg, darkKeyboard, neoOledActive, theme]);

  const keyInk = useMemo(
    () =>
      ensureContrastingIcon(
        keyFillColor,
        darkKeyboard ? "#F3F5F8" : "#1F1F1F"
      ),
    [keyFillColor, darkKeyboard]
  );
  const toolbarInk = useMemo(
    () => ensureContrastingIcon(derivedSurface, activeAccent),
    [derivedSurface, activeAccent]
  );
  const contrastScore = useMemo(
    () => contrastRatio(keyFillColor, keyInk).toFixed(2),
    [keyFillColor, keyInk]
  );

  const renderCanvasOnce = useCallback((nowMs: number) => {
    const canvas = canvasRef.current;
    const container = keyboardSurfaceRef.current;
    if (!canvas || !container) return;
    const w = container.clientWidth;
    const h = container.clientHeight;
    if (w <= 0 || h <= 0) return;

    const dpr = Math.min(window.devicePixelRatio || 1, 2);
    const targetW = Math.round(w * dpr);
    const targetH = Math.round(h * dpr);
    if (canvas.width !== targetW || canvas.height !== targetH) {
      canvas.width = targetW;
      canvas.height = targetH;
    }

    const ctx = canvas.getContext("2d");
    if (!ctx) return;
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    ctx.clearRect(0, 0, w, h);

    const cfg = neoConfigRef.current;
    if (!cfg.enabled) return;

    drawNeoRgbFrame(
      ctx,
      w,
      h,
      phaseRef.current,
      nowMs,
      expressiveLookRef.current ? 28 : 8,
      cfg,
      tapBufferRef.current
    );
  }, []);

  const scheduleAnimation = useCallback(() => {
    if (rafIdRef.current !== null) return;
    lastFrameMsRef.current = performance.now();

    const step = (nowMs: number) => {
      rafIdRef.current = null;
      const cfg = neoConfigRef.current;
      if (!cfg.enabled) {
        renderCanvasOnce(nowMs);
        return;
      }

      const dtMs = Math.min(50, Math.max(0, nowMs - lastFrameMsRef.current));
      lastFrameMsRef.current = nowMs;

      const paused = shouldPauseLoop(cfg);
      if (!paused) {
        const mult = computeSpeedMultiplier(cfg.speedPercent);
        phaseRef.current = (phaseRef.current + (dtMs / 1000) * 0.24 * mult) % 1;
      }

      renderCanvasOnce(nowMs);

      const batteryFrozen = cfg.batterySaverPause && cfg.simulateBatterySaver;
      const hasActiveTaps =
        !batteryFrozen &&
        cfg.tapEffect !== "off" &&
        tapBufferRef.current.countActive(nowMs, cfg.speedPercent) > 0;

      if (!paused || hasActiveTaps) {
        rafIdRef.current = requestAnimationFrame(step);
      }
    };

    rafIdRef.current = requestAnimationFrame(step);
  }, [renderCanvasOnce]);

  useEffect(() => {
    const now = performance.now();
    if (!settings.neoRgb.enabled) {
      tapBufferRef.current.clear();
      if (rafIdRef.current !== null) {
        cancelAnimationFrame(rafIdRef.current);
        rafIdRef.current = null;
      }
      renderCanvasOnce(now);
      return;
    }

    renderCanvasOnce(now);
    const batteryFrozen =
      settings.neoRgb.batterySaverPause && settings.neoRgb.simulateBatterySaver;
    const hasActiveTaps =
      !batteryFrozen &&
      settings.neoRgb.tapEffect !== "off" &&
      tapBufferRef.current.countActive(now, settings.neoRgb.speedPercent) > 0;

    if (!shouldPauseLoop(settings.neoRgb) || hasActiveTaps) {
      scheduleAnimation();
    }

    return () => {
      if (rafIdRef.current !== null) {
        cancelAnimationFrame(rafIdRef.current);
        rafIdRef.current = null;
      }
    };
  }, [
    settings.neoRgb,
    settings.expressiveLookEnabled,
    renderCanvasOnce,
    scheduleAnimation,
  ]);

  const emitTapWave = (el: HTMLElement | null) => {
    const cfg = settings.neoRgb;
    if (!cfg.enabled || cfg.tapEffect === "off") return;
    if (cfg.batterySaverPause && cfg.simulateBatterySaver) return;
    const container = keyboardSurfaceRef.current;
    if (!container || !el) return;

    const cRect = container.getBoundingClientRect();
    const kRect = el.getBoundingClientRect();
    const cx = kRect.left - cRect.left + kRect.width / 2;
    const cy = kRect.top - cRect.top + kRect.height / 2;
    tapBufferRef.current.push(cx, cy, kRect.width, kRect.height, performance.now());
    scheduleAnimation();
  };

  const languages = useMemo(
    () => effectiveLanguageCycleList(settings.languageCycleSkipDuplicates),
    [settings.languageCycleSkipDuplicates]
  );
  const activeLanguage = languages[langIndex % languages.length] ?? "English (US)";

  const slots = useMemo(
    () => computeSuggestionSlots(text, settings.frequentEmojisEnabled),
    [text, settings.frequentEmojisEnabled]
  );

  const commitTextChange = (nextText: string) => {
    if (nextText !== text) {
      setUndoStack((prev) => [...prev.slice(-19), text]);
      setText(nextText);
    }
  };

  const handleUndo = () => {
    if (undoStack.length === 0) return;
    const previous = undoStack[undoStack.length - 1];
    setUndoStack((prev) => prev.slice(0, -1));
    setText(previous);
  };

  const tapKey = (key: string, el?: HTMLElement | null) => {
    emitTapWave(el ?? null);
    setLastTappedKey(key);
    setTimeout(() => setLastTappedKey(null), 140);

    if (key === "SHIFT") {
      setShifted((s) => !s);
      return;
    }
    if (key === "BACKSPACE") {
      if (text.length > 0) {
        commitTextChange(text.slice(0, -1));
      }
      return;
    }
    if (key === "SPACE") {
      commitTextChange(text + " ");
      return;
    }
    if (key === "ENTER") {
      commitTextChange(text + "\n");
      return;
    }
    const ch = shifted ? key.toUpperCase() : key;
    commitTextChange(text + ch);
    if (shifted) setShifted(false);
  };

  const applySuggestion = (replacement: string, isEmoji = false) => {
    if (isEmoji) {
      commitTextChange(text.trimEnd() + " " + replacement + " ");
      return;
    }
    const parts = text.split(/(\s+)/);
    if (parts.length > 0) {
      parts[parts.length - 1] = replacement;
      commitTextChange(parts.join("") + " ");
    } else {
      commitTextChange(replacement + " ");
    }
  };

  const insertDictation = () => {
    if (!settings.advancedVoiceEnabled) return;
    const output = settings.ramblerEnabled
      ? processRamblerDictation(voiceInput, settings.ramblerVerbatimMode)
      : voiceInput;
    const spacer = text.length > 0 && !/\s$/.test(text) ? " " : "";
    commitTextChange(text + spacer + output);
  };

  const runWritingTone = (tone: WritingToolTone) => {
    if (!settings.aiWritingToolsEnabled) return;
    const next = applyWritingTool(text, tone);
    if (next) commitTextChange(next);
  };

  const clearUnpinnedClips = () => {
    setClipboardItems((prev) => prev.filter((item) => item.pinned));
  };

  const clearAllClips = () => {
    setClipboardItems([]);
  };

  const togglePin = (id: string) => {
    setClipboardItems((prev) =>
      prev.map((item) =>
        item.id === id ? { ...item, pinned: !item.pinned } : item
      )
    );
  };

  const durationBadge =
    settings.clipboardDuration === "876000"
      ? "Never"
      : `${settings.clipboardDuration}h`;

  return (
    <div
      key={pulseKey}
      className="flex flex-col gap-4 rounded-2xl border border-[#0F172A]/10 bg-white p-4 shadow-sm dark:border-white/10 dark:bg-[#161B22]"
    >
      {/* Theme Palette Controls (KeyboardThemeColors port) */}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <div className="flex flex-wrap items-center gap-2">
            <h2 className="text-sm font-semibold text-[#101828] dark:text-[#F3F5F8]">
              Interactive PixelBoard Preview
            </h2>
            {neoActive && (
              <span className="rounded-md bg-[#0B1726] px-2 py-0.5 font-mono text-[11px] font-semibold text-[#00E5FF] dark:bg-[#00E5FF]/15">
                Neo RGB ·{" "}
                {NEO_RGB_MODE_OPTIONS.find((m) => m.id === settings.neoRgb.mode)
                  ?.label ?? settings.neoRgb.mode}{" "}
                · {formatSpeedMultiplier(settings.neoRgb.speedPercent)}
              </span>
            )}
          </div>
          <p className="text-xs text-[#5F6B7A] dark:text-[#AAB3C0]">
            Derived surface {derivedSurface} · Key contrast {contrastScore}:1
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          {KEYBOARD_THEME_PRESETS.map((preset) => {
            const active =
              theme.id === preset.id &&
              customBg.toLowerCase() === preset.keyboardBg.toLowerCase();
            return (
              <button
                key={preset.id}
                type="button"
                onClick={() => {
                  setTheme(preset);
                  setCustomBg(preset.keyboardBg);
                  setCustomAccent(preset.accent);
                }}
                className={`flex items-center gap-1.5 rounded-lg border px-2.5 py-1 text-xs font-medium transition ${
                  active
                    ? "border-[#1A73E8] bg-[#E8F0FE] text-[#1A73E8] dark:border-[#8AB4F8] dark:bg-[#172554] dark:text-[#8AB4F8]"
                    : "border-[#0F172A]/10 text-[#5F6B7A] hover:bg-[#F5F7FB] dark:border-white/10 dark:text-[#AAB3C0] dark:hover:bg-[#121821]"
                }`}
              >
                <span
                  className="inline-block h-3 w-3 rounded-full border border-black/15"
                  style={{ backgroundColor: preset.keyboardBg }}
                />
                <span>{preset.name}</span>
              </button>
            );
          })}
          <label className="flex items-center gap-1 rounded-lg border border-[#0F172A]/10 px-2 py-1 text-xs dark:border-white/10">
            <span className="text-[#5F6B7A] dark:text-[#AAB3C0]">BG</span>
            <input
              type="color"
              aria-label="Keyboard background color"
              value={customBg}
              onChange={(e) => setCustomBg(e.target.value)}
              className="h-4 w-5 cursor-pointer bg-transparent p-0"
            />
          </label>
          <label className="flex items-center gap-1 rounded-lg border border-[#0F172A]/10 px-2 py-1 text-xs dark:border-white/10">
            <span className="text-[#5F6B7A] dark:text-[#AAB3C0]">Accent</span>
            <input
              type="color"
              aria-label="Keyboard accent color"
              value={customAccent}
              onChange={(e) => setCustomAccent(e.target.value)}
              className="h-4 w-5 cursor-pointer bg-transparent p-0"
            />
          </label>
        </div>
      </div>

      {/* Live Compose Field */}
      <div className="rounded-xl border border-[#0F172A]/10 bg-[#F5F7FB] p-3 dark:border-white/10 dark:bg-[#0F1217]">
        <div className="mb-1.5 flex items-center justify-between text-[11px] font-medium text-[#5F6B7A] dark:text-[#AAB3C0]">
          <span>Keyboard Test Field · Active layout: {activeLanguage}</span>
          <button
            type="button"
            onClick={() => commitTextChange("")}
            className="inline-flex items-center gap-1 hover:text-[#1A73E8] dark:hover:text-[#8AB4F8]"
          >
            <RotateCcw className="h-3 w-3" />
            Clear
          </button>
        </div>
        <textarea
          rows={3}
          value={text}
          onChange={(e) => commitTextChange(e.target.value)}
          placeholder="Tap keys below, test Rambler dictation, or rewrite with AI Writing Tools..."
          className="w-full resize-none bg-transparent text-sm text-[#101828] focus:outline-none dark:text-[#F3F5F8]"
          style={{
            fontFamily: settings.googleSansEnabled
              ? "'Plus Jakarta Sans', 'Google Sans', ui-sans-serif, system-ui, sans-serif"
              : "ui-monospace, SFMono-Regular, Menlo, monospace",
          }}
        />
      </div>

      {/* PixelBoard Keyboard Surface */}
      <div
        ref={keyboardSurfaceRef}
        className="relative overflow-hidden border border-black/10 p-3 transition-all duration-200 dark:border-white/10"
        style={{
          backgroundColor: activeKeyboardBg,
          borderTopLeftRadius: settings.expressiveLookEnabled ? "28px" : "8px",
          borderTopRightRadius: settings.expressiveLookEnabled ? "28px" : "8px",
          borderBottomLeftRadius: "16px",
          borderBottomRightRadius: "16px",
          fontFamily: settings.googleSansEnabled
            ? "'Google Sans', ui-sans-serif, system-ui, sans-serif"
            : "ui-sans-serif, system-ui, sans-serif",
        }}
      >
        <canvas
          ref={canvasRef}
          data-testid="neo-rgb-canvas"
          data-neo-rgb={settings.neoRgb.enabled ? "on" : "off"}
          data-neo-rgb-mode={settings.neoRgb.mode}
          data-neo-rgb-speed={settings.neoRgb.speedPercent}
          className="pointer-events-none absolute inset-0 z-20 h-full w-full"
        />
        {/* Expressive Sunburst Toolbar + 3-Slot Suggestion Strip */}
        <div className="mb-2.5 flex items-center gap-2">
          <div className="flex items-center gap-1.5">
            <button
              type="button"
              disabled={!settings.aiWritingToolsEnabled}
              onClick={() =>
                setActiveTool((t) => (t === "writing" ? "none" : "writing"))
              }
              title="AI Writing Tools"
              className={`flex h-9 w-9 items-center justify-center transition ${
                settings.expressiveLookEnabled ? "rounded-full" : "rounded-lg"
              } ${!settings.aiWritingToolsEnabled ? "opacity-35" : "hover:scale-105"}`}
              style={{
                backgroundColor:
                  activeTool === "writing" ? activeAccent : derivedSurface,
                color:
                  activeTool === "writing"
                    ? ensureContrastingIcon(activeAccent, "#FFFFFF")
                    : toolbarInk,
              }}
            >
              <Wand2 className="h-4 w-4" />
            </button>

            <button
              type="button"
              onClick={() =>
                setActiveTool((t) => (t === "clipboard" ? "none" : "clipboard"))
              }
              title="Clipboard History"
              className={`flex h-9 w-9 items-center justify-center transition ${
                settings.expressiveLookEnabled ? "rounded-full" : "rounded-lg"
              } hover:scale-105`}
              style={{
                backgroundColor:
                  activeTool === "clipboard" ? activeAccent : derivedSurface,
                color:
                  activeTool === "clipboard"
                    ? ensureContrastingIcon(activeAccent, "#FFFFFF")
                    : toolbarInk,
              }}
            >
              <Clipboard className="h-4 w-4" />
            </button>

            <button
              type="button"
              disabled={!settings.advancedVoiceEnabled}
              onClick={() => {
                setVoiceMinimized(false);
                setActiveTool((t) => (t === "voice" ? "none" : "voice"));
              }}
              title="Rambler Voice Typing"
              className={`flex h-9 w-9 items-center justify-center transition ${
                settings.expressiveLookEnabled ? "rounded-full" : "rounded-lg"
              } ${!settings.advancedVoiceEnabled ? "opacity-35" : "hover:scale-105"}`}
              style={{
                backgroundColor:
                  activeTool === "voice" ? activeAccent : derivedSurface,
                color:
                  activeTool === "voice"
                    ? ensureContrastingIcon(activeAccent, "#FFFFFF")
                    : toolbarInk,
              }}
            >
              <Mic className="h-4 w-4" />
            </button>
          </div>

          {/* 3-Slot Candidate Strip (GboardCandidateEmojiRuntime) */}
          <div
            className="grid flex-1 grid-cols-3 divide-x divide-black/10 overflow-hidden rounded-xl text-xs font-medium dark:divide-white/10"
            style={{ backgroundColor: derivedSurface, color: keyInk }}
          >
            <button
              type="button"
              onClick={() => applySuggestion(slots.slot0Verbatim)}
              className="truncate px-2 py-2 text-center hover:opacity-80"
              title="Slot 0: Verbatim"
            >
              {slots.slot0Verbatim}
            </button>
            <button
              type="button"
              onClick={() => applySuggestion(slots.slot1Completion)}
              className="truncate px-2 py-2 text-center font-semibold hover:opacity-80"
              title="Slot 1: Primary Word Completion"
            >
              {slots.slot1Completion}
            </button>
            <button
              type="button"
              onClick={() => applySuggestion(slots.slot2Emoji, true)}
              className="truncate px-2 py-2 text-center text-sm hover:opacity-80"
              title="Slot 2: Contextual Emoji"
            >
              {slots.slot2Emoji}
            </button>
          </div>

          {settings.undoButtonEnabled && (
            <button
              type="button"
              disabled={undoStack.length === 0}
              onClick={handleUndo}
              title="Proactive 1-tap Undo"
              className={`flex h-9 items-center gap-1 px-2.5 text-xs font-medium transition ${
                settings.expressiveLookEnabled ? "rounded-full" : "rounded-lg"
              } ${undoStack.length === 0 ? "opacity-35" : "hover:scale-105"}`}
              style={{ backgroundColor: derivedSurface, color: toolbarInk }}
            >
              <Undo2 className="h-3.5 w-3.5" />
              <span className="hidden sm:inline">Undo</span>
            </button>
          )}
        </div>

        {/* Active Drawer: AI Writing Tools */}
        {activeTool === "writing" && settings.aiWritingToolsEnabled && (
          <div
            className="mb-3 rounded-2xl p-3 text-xs shadow-sm"
            style={{ backgroundColor: derivedMenuCard, color: keyInk }}
          >
            <div className="mb-2 flex items-center justify-between">
              <div className="flex items-center gap-1.5 font-semibold">
                <Sparkles className="h-3.5 w-3.5" style={{ color: activeAccent }} />
                <span>AI Writing Tools</span>
                <span className="opacity-65">
                  ({settings.aiWritingToolsAllKeyboards ? "All keyboards" : "English only"})
                </span>
              </div>
              <button
                type="button"
                onClick={() => setActiveTool("none")}
                className="opacity-70 hover:opacity-100"
              >
                <X className="h-4 w-4" />
              </button>
            </div>
            <div className="flex flex-wrap gap-1.5">
              {(
                [
                  ["proofread", "Proofread"],
                  ["professional", "Professional"],
                  ["casual", "Casual"],
                  ["concise", "Concise"],
                  ["emotive", "Emotive"],
                ] as Array<[WritingToolTone, string]>
              ).map(([tone, label]) => (
                <button
                  key={tone}
                  type="button"
                  onClick={() => runWritingTone(tone)}
                  className="rounded-lg px-2.5 py-1.5 font-medium transition hover:opacity-85"
                  style={{
                    backgroundColor: derivedSurface,
                    color: toolbarInk,
                  }}
                >
                  {label}
                </button>
              ))}
            </div>
          </div>
        )}

        {/* Active Drawer: Rambler Voice Toolbar */}
        {activeTool === "voice" && settings.advancedVoiceEnabled && (
          <div
            className="mb-3 rounded-2xl p-3 text-xs shadow-sm"
            style={{ backgroundColor: derivedMenuCard, color: keyInk }}
          >
            <div className="flex items-center justify-between gap-2">
              <div className="flex items-center gap-2 font-semibold">
                <Mic className="h-3.5 w-3.5" style={{ color: activeAccent }} />
                <span>
                  {settings.ramblerEnabled
                    ? settings.ramblerVerbatimMode
                      ? "Rambler (Verbatim Mode)"
                      : "Rambler Natural Voice Typing"
                    : "Standard Voice Typing"}
                </span>
              </div>
              <div className="flex items-center gap-1">
                <button
                  type="button"
                  onClick={() => setVoiceMinimized((m) => !m)}
                  title="Minimize voice toolbar"
                  className="rounded-md p-1 opacity-75 hover:opacity-100"
                >
                  <Minimize2 className="h-3.5 w-3.5" />
                </button>
                <button
                  type="button"
                  onClick={() => setActiveTool("none")}
                  className="rounded-md p-1 opacity-75 hover:opacity-100"
                >
                  <X className="h-3.5 w-3.5" />
                </button>
              </div>
            </div>

            {!voiceMinimized && (
              <div className="mt-2 space-y-2">
                <div className="flex flex-wrap gap-1.5">
                  {RAMBLER_SAMPLES.map((sample, idx) => (
                    <button
                      key={idx}
                      type="button"
                      onClick={() => setVoiceInput(sample)}
                      className="rounded-md px-2 py-1 text-[11px] opacity-85 hover:opacity-100"
                      style={{ backgroundColor: derivedSurface }}
                    >
                      Sample {idx + 1}
                    </button>
                  ))}
                </div>
                <div className="flex gap-2">
                  <input
                    type="text"
                    value={voiceInput}
                    onChange={(e) => setVoiceInput(e.target.value)}
                    className="flex-1 rounded-lg border border-black/10 bg-black/5 px-2.5 py-1.5 text-xs focus:outline-none dark:border-white/10 dark:bg-white/5"
                  />
                  <button
                    type="button"
                    onClick={insertDictation}
                    className="rounded-lg px-3 py-1.5 font-semibold"
                    style={{
                      backgroundColor: activeAccent,
                      color: ensureContrastingIcon(activeAccent, "#FFFFFF"),
                    }}
                  >
                    Speak
                  </button>
                </div>
                <div className="opacity-75">
                  Preview:{" "}
                  <span className="font-medium">
                    {settings.ramblerEnabled
                      ? processRamblerDictation(
                          voiceInput,
                          settings.ramblerVerbatimMode
                        )
                      : voiceInput}
                  </span>
                </div>
              </div>
            )}
          </div>
        )}

        {/* Active Drawer: Clipboard History (100-item cap + retention) */}
        {activeTool === "clipboard" && (
          <div
            className="mb-3 rounded-2xl p-3 text-xs shadow-sm"
            style={{ backgroundColor: derivedMenuCard, color: keyInk }}
          >
            <div className="mb-2 flex flex-wrap items-center justify-between gap-2">
              <div className="font-semibold">
                Clipboard ({clipboardItems.length}/100 · Retention: {durationBadge})
              </div>
              <div className="flex items-center gap-1.5">
                <button
                  type="button"
                  onClick={clearUnpinnedClips}
                  className="rounded-md px-2 py-1 hover:opacity-80"
                  style={{ backgroundColor: derivedSurface }}
                >
                  Clear unpinned
                </button>
                <button
                  type="button"
                  onClick={clearAllClips}
                  className="inline-flex items-center gap-1 rounded-md px-2 py-1 text-red-500 hover:opacity-80"
                  style={{ backgroundColor: derivedSurface }}
                >
                  <Trash2 className="h-3 w-3" />
                  Clear all
                </button>
                <button
                  type="button"
                  onClick={() => setActiveTool("none")}
                  className="p-1 opacity-75 hover:opacity-100"
                >
                  <X className="h-3.5 w-3.5" />
                </button>
              </div>
            </div>
            {clipboardItems.length === 0 ? (
              <div className="py-2 text-center opacity-70">
                Clipboard history cleared
              </div>
            ) : (
              <div className="grid grid-cols-1 gap-1.5 sm:grid-cols-2">
                {clipboardItems.map((item) => (
                  <div
                    key={item.id}
                    className="flex items-center justify-between gap-2 rounded-xl px-2.5 py-2"
                    style={{ backgroundColor: derivedSurface }}
                  >
                    <button
                      type="button"
                      onClick={() => commitTextChange(text + item.text + " ")}
                      className="min-w-0 flex-1 text-start"
                    >
                      <div className="truncate font-medium">{item.text}</div>
                      <div className="text-[10px] opacity-65">
                        {item.isScreenshotChip ? "Floating Screenshot Chip · " : ""}
                        {item.createdAtLabel}
                      </div>
                    </button>
                    <button
                      type="button"
                      onClick={() => togglePin(item.id)}
                      className="shrink-0 opacity-75 hover:opacity-100"
                      title={item.pinned ? "Unpin" : "Pin"}
                    >
                      {item.pinned ? (
                        <Pin className="h-3.5 w-3.5" style={{ color: activeAccent }} />
                      ) : (
                        <PinOff className="h-3.5 w-3.5" />
                      )}
                    </button>
                  </div>
                ))}
              </div>
            )}
          </div>
        )}

        {/* QWERTY Key Rows */}
        <div className="space-y-1.5 select-none">
          {KEY_ROWS.map((row, rowIdx) => (
            <div
              key={rowIdx}
              className={`flex justify-center gap-1.5 ${
                rowIdx === 1 ? "px-4" : ""
              }`}
            >
              {row.map((key) => {
                const isSpecial = key === "SHIFT" || key === "BACKSPACE";
                const isPressed = lastTappedKey === key;
                const keyRadius = settings.expressiveLookEnabled
                  ? "9999px"
                  : "8px";
                return (
                  <button
                    key={key}
                    type="button"
                    onClick={(e) => tapKey(key, e.currentTarget)}
                    style={{
                      backgroundColor: isSpecial
                        ? derivedSurface
                        : keyFillColor,
                      color: keyInk,
                      borderRadius: keyRadius,
                      transform:
                        isPressed &&
                        settings.expressiveLookEnabled &&
                        settings.expressiveKeyBounceEnabled
                          ? "scale(0.91)"
                          : "scale(1)",
                    }}
                    className={`flex h-10 items-center justify-center text-sm font-medium shadow-xs transition-transform duration-100 ${
                      isSpecial ? "px-3 text-xs" : "flex-1"
                    }`}
                  >
                    {key === "SHIFT" ? (
                      shifted ? (
                        "CAPS"
                      ) : (
                        "⇧"
                      )
                    ) : key === "BACKSPACE" ? (
                      <Delete className="h-4 w-4" />
                    ) : shifted ? (
                      key.toUpperCase()
                    ) : (
                      key
                    )}
                  </button>
                );
              })}
            </div>
          ))}

          {/* Bottom Row: Symbols, Globe Language Cycle, Spacebar, Enter */}
          <div className="flex items-center gap-1.5 pt-0.5">
            <button
              type="button"
              onClick={(e) => tapKey(",", e.currentTarget)}
              style={{
                backgroundColor: derivedSurface,
                color: keyInk,
                borderRadius: settings.expressiveLookEnabled
                  ? "9999px"
                  : "8px",
              }}
              className="flex h-10 w-12 items-center justify-center text-xs font-medium shadow-xs"
            >
              ?123
            </button>
            <button
              type="button"
              onClick={(e) => {
                emitTapWave(e.currentTarget);
                setLangIndex((i) => i + 1);
              }}
              title="Cycle language (tests Language Cycle Dedupe)"
              style={{
                backgroundColor: derivedSurface,
                color: keyInk,
                borderRadius: settings.expressiveLookEnabled
                  ? "9999px"
                  : "8px",
              }}
              className="flex h-10 w-10 items-center justify-center shadow-xs"
            >
              <Globe className="h-4 w-4" />
            </button>
            <button
              type="button"
              onClick={(e) => tapKey("SPACE", e.currentTarget)}
              style={{
                backgroundColor: keyFillColor,
                color: keyInk,
                borderRadius: settings.expressiveLookEnabled
                  ? "9999px"
                  : "8px",
              }}
              className="flex h-10 flex-1 items-center justify-center truncate px-3 text-xs font-medium shadow-xs"
            >
              {activeLanguage}
            </button>
            <button
              type="button"
              onClick={(e) => tapKey(".", e.currentTarget)}
              style={{
                backgroundColor: derivedSurface,
                color: keyInk,
                borderRadius: settings.expressiveLookEnabled
                  ? "9999px"
                  : "8px",
              }}
              className="flex h-10 w-10 items-center justify-center text-sm font-medium shadow-xs"
            >
              .
            </button>
            <button
              type="button"
              onClick={(e) => tapKey("ENTER", e.currentTarget)}
              style={{
                backgroundColor: activeAccent,
                color: ensureContrastingIcon(activeAccent, "#FFFFFF"),
                borderRadius: settings.expressiveLookEnabled
                  ? "9999px"
                  : "8px",
              }}
              className="flex h-10 w-14 items-center justify-center text-xs font-semibold shadow-xs"
            >
              ↵
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};
