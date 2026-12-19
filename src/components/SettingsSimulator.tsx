import React, { useCallback, useEffect, useRef, useState } from "react";
import {
  ArrowLeft,
  ChevronRight,
  Globe,
  RotateCw,
  ShieldCheck,
  Sparkles,
  Mic,
  ClipboardList,
  Info,
  ExternalLink,
  Zap,
  RotateCcw,
  Hand,
  Type,
} from "lucide-react";
import type { SettingsTextResponse } from "../types/pixelboard";
import {
  type ClipboardDurationToken,
  type PixelBoardSettingsState,
  type UnicodeFontStyleId,
  UNICODE_FONT_OPTIONS,
  applyUnicodeFont,
  computeActivePhenotypeOverrides,
} from "../lib/pixelboardRuntime";
import {
  DEFAULT_NEO_RGB_CONFIG,
  LONG_PRESS_DELAY_MS,
  NEO_RGB_MODE_OPTIONS,
  NEO_RGB_PALETTE_OPTIONS,
  NEO_RGB_SINGLE_COLOR_PRESETS,
  NEO_RGB_TAP_EFFECT_OPTIONS,
  type NeoRgbConfig,
  type NeoRgbLongPressState,
  SwipeTrailRingBuffer,
  TapWaveRingBuffer,
  computeLongPressIntensity,
  computeSpeedMultiplier,
  drawNeoRgbFrame,
  formatSpeedMultiplier,
  shouldPauseLoop,
} from "../lib/neoRgbEngine";

type SettingsRoute =
  | "root"
  | "ai_voice"
  | "ai_writing_tools"
  | "advanced_voice"
  | "rambler_voice"
  | "clipboard_history"
  | "neo_rgb"
  | "gestures_fonts"
  | "phenotype";

interface SettingsSimulatorProps {
  settings: PixelBoardSettingsState;
  onUpdate: (patch: Partial<PixelBoardSettingsState>) => void;
  settingsText: SettingsTextResponse | null;
  projectVersion: string;
  onRestartPulse: () => void;
}

const LOCALE_LABELS: Record<string, string> = {
  en: "English",
  es: "Español",
  fr: "Français",
  de: "Deutsch",
  it: "Italiano",
  pt: "Português",
  ru: "Русский",
  hi: "हिन्दी",
  ja: "日本語",
  ko: "한국어",
  zh: "中文",
  ar: "العربية (RTL)",
  in: "Indonesia",
  tr: "Türkçe",
  vi: "Tiếng Việt",
  pl: "Polski",
  nl: "Nederlands",
  th: "ไทย",
  uk: "Українська",
};

function ToggleSwitch({
  checked,
  disabled,
  onChange,
  label,
}: {
  checked: boolean;
  disabled?: boolean;
  onChange: (next: boolean) => void;
  label: string;
}) {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={checked}
      aria-label={label}
      disabled={disabled}
      onClick={(e) => {
        e.stopPropagation();
        if (!disabled) onChange(!checked);
      }}
      className={`relative inline-flex h-7 w-12 shrink-0 items-center rounded-full border transition-colors ${
        disabled ? "cursor-not-allowed opacity-45" : "cursor-pointer"
      } ${
        checked
          ? "border-[#1A73E8] bg-[#1A73E8] dark:border-[#8AB4F8] dark:bg-[#8AB4F8]"
          : "border-[#5F6B7A]/40 bg-[#EEF3FB] dark:border-[#AAB3C0]/30 dark:bg-[#121821]"
      }`}
    >
      <span
        className={`inline-block h-5 w-5 transform rounded-full transition-transform ${
          checked
            ? "translate-x-6 bg-white dark:bg-[#0F1217]"
            : "translate-x-1 bg-[#5F6B7A] dark:bg-[#AAB3C0]"
        }`}
      />
    </button>
  );
}

const MINI_KEY_ROWS = [
  ["Q", "W", "E", "R", "T", "Y"],
  ["A", "S", "D", "F", "G", "H"],
];

function NeoRgbMiniPreview({
  config,
  expressiveLook,
  title,
  hint,
  statusActiveLabel,
  statusPreviewLabel,
}: {
  config: NeoRgbConfig;
  expressiveLook: boolean;
  title: string;
  hint: string;
  statusActiveLabel: string;
  statusPreviewLabel: string;
}) {
  const stageRef = useRef<HTMLDivElement | null>(null);
  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const tapBufferRef = useRef(new TapWaveRingBuffer());
  const swipeBufferRef = useRef(new SwipeTrailRingBuffer());
  const swipeTrackRef = useRef({
    active: false,
    pointerId: -1,
    startX: 0,
    startY: 0,
    lastX: 0,
    lastY: 0,
    engaged: false,
    strokeId: 0,
  });
  const phaseRef = useRef(0);
  const lastFrameMsRef = useRef(0);
  const rafRef = useRef<number | null>(null);
  const longPressTimerRef = useRef<number | null>(null);
  const longPressStateRef = useRef<NeoRgbLongPressState>({
    active: false,
    anchorX: 0,
    anchorY: 0,
    startedAtMs: 0,
    releasedAtMs: 0,
  });
  const previewCfgRef = useRef<NeoRgbConfig>({ ...config, enabled: true });
  const expressiveRef = useRef(expressiveLook);
  previewCfgRef.current = { ...config, enabled: true };
  expressiveRef.current = expressiveLook;

  const renderFrame = useCallback((nowMs: number) => {
    const canvas = canvasRef.current;
    const stage = stageRef.current;
    if (!canvas || !stage) return;
    const w = stage.clientWidth;
    const h = stage.clientHeight;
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

    drawNeoRgbFrame(
      ctx,
      w,
      h,
      phaseRef.current,
      nowMs,
      expressiveRef.current ? 22 : 8,
      previewCfgRef.current,
      tapBufferRef.current,
      swipeBufferRef.current,
      "#00E5FF",
      longPressStateRef.current
    );
  }, []);

  const ensureLoop = useCallback(() => {
    if (rafRef.current !== null) return;
    lastFrameMsRef.current = performance.now();

    const tick = (nowMs: number) => {
      rafRef.current = null;
      const cfg = previewCfgRef.current;
      const dtMs = Math.min(50, Math.max(0, nowMs - lastFrameMsRef.current));
      lastFrameMsRef.current = nowMs;

      const paused = shouldPauseLoop(cfg);
      if (!paused) {
        const mult = computeSpeedMultiplier(cfg.speedPercent);
        phaseRef.current = (phaseRef.current + (dtMs / 1000) * 0.24 * mult) % 1;
      }

      renderFrame(nowMs);

      const batteryFrozen = cfg.batterySaverPause && cfg.simulateBatterySaver;
      const hasTaps =
        !batteryFrozen &&
        cfg.tapEffect !== "off" &&
        tapBufferRef.current.countActive(nowMs, cfg.speedPercent) > 0;
      const hasSwipe =
        !batteryFrozen &&
        cfg.swipeTrailEnabled &&
        swipeBufferRef.current.countActive(nowMs, cfg.speedPercent) > 0;
      const hasLongPress =
        !batteryFrozen &&
        (longPressStateRef.current.active ||
          computeLongPressIntensity(
            cfg.longPressFullRgb,
            longPressStateRef.current,
            nowMs
          ) > 0.005);

      if (!paused || hasTaps || hasSwipe || hasLongPress) {
        rafRef.current = requestAnimationFrame(tick);
      }
    };

    rafRef.current = requestAnimationFrame(tick);
  }, [renderFrame]);

  useEffect(() => {
    const now = performance.now();
    renderFrame(now);
    const cfg = previewCfgRef.current;
    const batteryFrozen = cfg.batterySaverPause && cfg.simulateBatterySaver;
    const hasTaps =
      !batteryFrozen &&
      cfg.tapEffect !== "off" &&
      tapBufferRef.current.countActive(now, cfg.speedPercent) > 0;
    const hasSwipe =
      !batteryFrozen &&
      cfg.swipeTrailEnabled &&
      swipeBufferRef.current.countActive(now, cfg.speedPercent) > 0;
    const hasLongPress =
      !batteryFrozen &&
      (longPressStateRef.current.active ||
        computeLongPressIntensity(
          cfg.longPressFullRgb,
          longPressStateRef.current,
          now
        ) > 0.005);

    if (!shouldPauseLoop(cfg) || hasTaps || hasSwipe || hasLongPress) {
      ensureLoop();
    }

    return () => {
      if (rafRef.current !== null) {
        cancelAnimationFrame(rafRef.current);
        rafRef.current = null;
      }
      if (longPressTimerRef.current !== null) {
        window.clearTimeout(longPressTimerRef.current);
        longPressTimerRef.current = null;
      }
    };
  }, [config, expressiveLook, renderFrame, ensureLoop]);

  const emitMiniTap = (el: HTMLElement | null) => {
    const stage = stageRef.current;
    if (!stage || !el) return;
    if (config.batterySaverPause && config.simulateBatterySaver) return;
    const sRect = stage.getBoundingClientRect();
    const kRect = el.getBoundingClientRect();
    tapBufferRef.current.push(
      kRect.left - sRect.left + kRect.width / 2,
      kRect.top - sRect.top + kRect.height / 2,
      kRect.width,
      kRect.height,
      performance.now()
    );
    ensureLoop();
  };

  const handleMiniPointerDown = (e: React.PointerEvent<HTMLDivElement>) => {
    const stage = stageRef.current;
    if (!stage) return;
    const rect = stage.getBoundingClientRect();
    const x = e.clientX - rect.left;
    const y = e.clientY - rect.top;
    swipeTrackRef.current = {
      active: true,
      pointerId: e.pointerId,
      startX: x,
      startY: y,
      lastX: x,
      lastY: y,
      engaged: false,
      strokeId: swipeTrackRef.current.strokeId + 1,
    };
    if (longPressTimerRef.current !== null) {
      window.clearTimeout(longPressTimerRef.current);
    }
    const now = performance.now();
    longPressStateRef.current = {
      active: true,
      anchorX: x,
      anchorY: y,
      startedAtMs: now,
      releasedAtMs: 0,
    };
    if (config.longPressFullRgb) {
      longPressTimerRef.current = window.setTimeout(() => {
        longPressTimerRef.current = null;
        ensureLoop();
      }, LONG_PRESS_DELAY_MS + 5);
    }
  };

  const handleMiniPointerMove = (e: React.PointerEvent<HTMLDivElement>) => {
    const track = swipeTrackRef.current;
    if (!track.active || track.pointerId !== e.pointerId) return;
    const stage = stageRef.current;
    if (!stage) return;
    const rect = stage.getBoundingClientRect();
    const x = e.clientX - rect.left;
    const y = e.clientY - rect.top;
    const dx = x - track.startX;
    const dy = y - track.startY;
    if (dx * dx + dy * dy > 64) {
      if (longPressTimerRef.current !== null) {
        window.clearTimeout(longPressTimerRef.current);
        longPressTimerRef.current = null;
      }
      if (longPressStateRef.current.active) {
        longPressStateRef.current = {
          ...longPressStateRef.current,
          active: false,
          releasedAtMs: performance.now(),
        };
      }
    }
    if (!config.swipeTrailEnabled) return;
    if (config.batterySaverPause && config.simulateBatterySaver) return;
    if (!track.engaged && dx * dx + dy * dy >= 64) {
      track.engaged = true;
      const now = performance.now();
      swipeBufferRef.current.push(track.startX, track.startY, now, track.strokeId);
      swipeBufferRef.current.push(x, y, now, track.strokeId);
      track.lastX = x;
      track.lastY = y;
      ensureLoop();
    } else if (track.engaged) {
      const sdx = x - track.lastX;
      const sdy = y - track.lastY;
      if (sdx * sdx + sdy * sdy >= 9) {
        swipeBufferRef.current.push(x, y, performance.now(), track.strokeId);
        track.lastX = x;
        track.lastY = y;
        ensureLoop();
      }
    }
  };

  const handleMiniPointerEnd = (e: React.PointerEvent<HTMLDivElement>) => {
    const track = swipeTrackRef.current;
    if (!track.active || track.pointerId !== e.pointerId) return;
    if (longPressTimerRef.current !== null) {
      window.clearTimeout(longPressTimerRef.current);
      longPressTimerRef.current = null;
    }
    if (longPressStateRef.current.active) {
      longPressStateRef.current = {
        ...longPressStateRef.current,
        active: false,
        releasedAtMs: performance.now(),
      };
      ensureLoop();
    }
    if (track.engaged && config.swipeTrailEnabled && stageRef.current) {
      const rect = stageRef.current.getBoundingClientRect();
      swipeBufferRef.current.push(
        e.clientX - rect.left,
        e.clientY - rect.top,
        performance.now(),
        track.strokeId
      );
      ensureLoop();
    }
    track.active = false;
    track.engaged = false;
  };

  return (
    <div
      data-testid="neo-rgb-mini-preview"
      className="rounded-2xl border border-[#0F172A]/10 bg-[#0D111A] p-3 text-[#F3F5F8] dark:border-white/15"
    >
      <div className="mb-2 flex items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <span className="text-xs font-semibold text-[#F3F5F8]">{title}</span>
          <span
            className={`rounded-md px-2 py-0.5 text-[10px] font-semibold ${
              config.enabled
                ? "bg-[#00E5FF]/20 text-[#00E5FF]"
                : "bg-white/10 text-[#AAB3C0]"
            }`}
          >
            {config.enabled ? statusActiveLabel : statusPreviewLabel}
          </span>
        </div>
        <span className="rounded-md bg-white/10 px-2 py-0.5 font-mono text-[11px] font-semibold text-[#00E5FF]">
          {formatSpeedMultiplier(config.speedPercent)}
        </span>
      </div>

      <div
        ref={stageRef}
        onPointerDown={handleMiniPointerDown}
        onPointerMove={handleMiniPointerMove}
        onPointerUp={handleMiniPointerEnd}
        onPointerCancel={handleMiniPointerEnd}
        className="relative overflow-hidden border border-white/10 bg-[#090C12] p-2.5"
        style={{
          borderTopLeftRadius: expressiveLook ? "20px" : "8px",
          borderTopRightRadius: expressiveLook ? "20px" : "8px",
          borderBottomLeftRadius: "12px",
          borderBottomRightRadius: "12px",
        }}
      >
        <canvas
          ref={canvasRef}
          data-testid="neo-rgb-mini-canvas"
          className="pointer-events-none absolute inset-0 z-20 h-full w-full"
        />
        <div className="space-y-1.5 select-none">
          {MINI_KEY_ROWS.map((row, idx) => (
            <div
              key={idx}
              className={`flex gap-1.5 ${idx === 1 ? "px-2" : ""}`}
            >
              {row.map((key) => (
                <button
                  key={key}
                  type="button"
                  onClick={(e) => emitMiniTap(e.currentTarget)}
                  className={`flex h-8 flex-1 items-center justify-center bg-[#151C29] text-xs font-semibold text-[#F3F5F8] transition-transform active:scale-95 ${
                    expressiveLook ? "rounded-full" : "rounded-md"
                  }`}
                >
                  {key}
                </button>
              ))}
            </div>
          ))}
          <div className="flex gap-1.5">
            <button
              type="button"
              onClick={(e) => emitMiniTap(e.currentTarget)}
              className={`flex h-8 flex-1 items-center justify-center bg-[#182132] text-[11px] font-semibold tracking-wide text-[#F3F5F8] transition-transform active:scale-95 ${
                expressiveLook ? "rounded-full" : "rounded-md"
              }`}
            >
              NEO RGB · SPACE
            </button>
          </div>
        </div>
      </div>

      <p className="mt-2 text-[11px] text-[#AAB3C0]">{hint}</p>
    </div>
  );
}

export const SettingsSimulator: React.FC<SettingsSimulatorProps> = ({
  settings,
  onUpdate,
  settingsText,
  projectVersion,
  onRestartPulse,
}) => {
  const [routeStack, setRouteStack] = useState<SettingsRoute[]>(["root"]);
  const [restarting, setRestarting] = useState(false);

  const currentRoute = routeStack[routeStack.length - 1];
  const locale = settings.uiLanguage;
  const isRtl = locale === "ar";

  const t = (key: string, fallback: string): string => {
    const entry = settingsText?.strings?.[key];
    if (!entry) return fallback;
    return entry[locale] || entry.en || fallback;
  };

  const pushRoute = (route: SettingsRoute) => {
    setRouteStack((prev) => [...prev, route]);
  };

  const popRoute = () => {
    setRouteStack((prev) => (prev.length > 1 ? prev.slice(0, -1) : prev));
  };

  const triggerRestart = () => {
    setRestarting(true);
    onRestartPulse();
    setTimeout(() => setRestarting(false), 700);
  };

  const durationLabelMap: Record<ClipboardDurationToken, string> = {
    "1": t("gboard_patches_clipboard_history_duration_1h", "1 hour"),
    "24": t("gboard_patches_clipboard_history_duration_24h", "24 hours"),
    "168": t("gboard_patches_clipboard_history_duration_7d", "7 days"),
    "720": t("gboard_patches_clipboard_history_duration_30d", "30 days"),
    "876000": t("gboard_patches_clipboard_history_duration_never", "Never"),
  };

  const activeFlags = computeActivePhenotypeOverrides(settings);

  const updateNeoRgb = (patch: Partial<NeoRgbConfig>) => {
    onUpdate({
      neoRgb: {
        ...settings.neoRgb,
        ...patch,
      },
    });
  };

  const pageTitle = (() => {
    switch (currentRoute) {
      case "ai_voice":
        return t("gboard_patches_group_ai_voice_title", "AI & Voice");
      case "ai_writing_tools":
        return t("gboard_patches_ai_writing_tools_title", "AI Writing Tools");
      case "advanced_voice":
        return t(
          "gboard_patches_advanced_voice_title",
          "Advanced Voice Typing"
        );
      case "rambler_voice":
        return t("gboard_patches_rambler_voice_title", "Rambler Voice Typing");
      case "clipboard_history":
        return t(
          "gboard_patches_clipboard_history_title",
          "Clipboard history"
        );
      case "neo_rgb":
        return t("gboard_patches_neo_rgb_title", "Neo RGB LED Theme");
      case "gestures_fonts":
        return t(
          "gboard_patches_gestures_title",
          "Gestures & Stylish Fonts"
        );
      case "phenotype":
        return "Phenotype Flag Overrides";
      default:
        return t("gboard_patches_activity_title", "Advanced settings");
    }
  })();

  return (
    <div
      dir={isRtl ? "rtl" : "ltr"}
      className="flex flex-col overflow-hidden rounded-2xl border border-[#0F172A]/10 bg-[#F5F7FB] text-[#101828] shadow-sm dark:border-white/10 dark:bg-[#0F1217] dark:text-[#F3F5F8]"
    >
      {/* Top Toolbar matching GboardPatchesSettingsActivity */}
      <div className="flex h-14 items-center justify-between gap-2 border-b border-[#0F172A]/10 bg-white px-4 dark:border-white/10 dark:bg-[#161B22]">
        <div className="flex min-w-0 flex-1 items-center gap-2.5">
          {routeStack.length > 1 ? (
            <button
              type="button"
              onClick={popRoute}
              className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full text-[#101828] hover:bg-[#1A73E8]/10 dark:text-[#F3F5F8] dark:hover:bg-[#8AB4F8]/15"
              title="Back"
            >
              <ArrowLeft className={`h-5 w-5 ${isRtl ? "rotate-180" : ""}`} />
            </button>
          ) : (
            <img
              src="/docs/images/icon.png"
              alt="PixelBoard"
              className="h-7 w-7 shrink-0 rounded-lg object-cover"
            />
          )}
          <div className="min-w-0 flex-1">
            <div className="truncate text-base font-semibold">{pageTitle}</div>
          </div>
        </div>

        <div className="flex shrink-0 items-center gap-1.5">
          <div className="flex items-center gap-1.5 rounded-lg border border-[#0F172A]/10 bg-[#EEF3FB] px-2 py-1 text-xs dark:border-white/10 dark:bg-[#121821]">
            <Globe className="h-3.5 w-3.5 text-[#1A73E8] dark:text-[#8AB4F8]" />
            <select
              aria-label="Settings UI Language"
              value={settings.uiLanguage}
              onChange={(e) => onUpdate({ uiLanguage: e.target.value })}
              className="bg-transparent text-xs font-medium text-[#101828] focus:outline-none dark:text-[#F3F5F8]"
            >
              {(settingsText?.locales ?? ["en"]).map((loc) => (
                <option
                  key={loc}
                  value={loc}
                  className="bg-white text-[#101828] dark:bg-[#161B22] dark:text-[#F3F5F8]"
                >
                  {LOCALE_LABELS[loc] ?? loc}
                </option>
              ))}
            </select>
          </div>
          <button
            type="button"
            onClick={triggerRestart}
            title="Reload runtime preview"
            className="flex h-9 w-9 items-center justify-center rounded-full text-[#5F6B7A] hover:bg-[#1A73E8]/10 hover:text-[#1A73E8] dark:text-[#AAB3C0] dark:hover:bg-[#8AB4F8]/15 dark:hover:text-[#8AB4F8]"
          >
            <RotateCw
              className={`h-4 w-4 transition-transform duration-700 ${
                restarting ? "rotate-[360deg]" : ""
              }`}
            />
          </button>
        </div>
      </div>

      {/* Settings Content */}
      <div className="max-h-[680px] space-y-4 overflow-y-auto p-4">
        {currentRoute === "root" && (
          <>
            {/* Header Card */}
            <div className="rounded-2xl border border-[#0F172A]/10 bg-white p-4 dark:border-white/10 dark:bg-[#161B22]">
              <div className="text-xs font-semibold tracking-wide text-[#1A73E8] uppercase dark:text-[#8AB4F8]">
                {t("gboard_patches_header_badge", "Gboard")} · v{projectVersion}
              </div>
              <div className="mt-1 text-lg font-semibold">
                {t("gboard_patches_header_title", "Advanced settings")}
              </div>
              <p className="mt-1 text-xs text-[#5F6B7A] dark:text-[#AAB3C0]">
                {t(
                  "gboard_patches_group_keyboard_header_summary",
                  "Configure AI writing tools, voice typing, Material 3 Expressive look, and clipboard behavior."
                )}
              </p>
            </div>

            {/* Section: Features (AI & Voice + Clipboard + Phenotype) */}
            <div className="space-y-1.5">
              <div className="px-1 text-xs font-semibold tracking-wider text-[#1A73E8] uppercase dark:text-[#8AB4F8]">
                {t("gboard_patches_section_features", "Features")}
              </div>
              <div className="divide-y divide-[#0F172A]/10 overflow-hidden rounded-2xl border border-[#0F172A]/10 bg-white dark:divide-white/10 dark:border-white/10 dark:bg-[#161B22]">
                <button
                  type="button"
                  onClick={() => pushRoute("ai_voice")}
                  className="flex w-full items-center justify-between gap-3 px-4 py-3.5 text-start hover:bg-[#1A73E8]/5 dark:hover:bg-[#8AB4F8]/10"
                >
                  <div className="flex items-start gap-3">
                    <Sparkles className="mt-0.5 h-5 w-5 shrink-0 text-[#1A73E8] dark:text-[#8AB4F8]" />
                    <div>
                      <div className="text-sm font-medium">
                        {t("gboard_patches_group_ai_voice_title", "AI & Voice")}
                      </div>
                      <div className="text-xs text-[#5F6B7A] dark:text-[#AAB3C0]">
                        {t(
                          "gboard_patches_group_ai_voice_summary",
                          "AI Writing Tools, Advanced Voice Typing, and Rambler mode"
                        )}
                      </div>
                    </div>
                  </div>
                  <ChevronRight
                    className={`h-4 w-4 shrink-0 text-[#5F6B7A] ${
                      isRtl ? "rotate-180" : ""
                    }`}
                  />
                </button>

                <button
                  type="button"
                  onClick={() => pushRoute("neo_rgb")}
                  data-testid="nav-neo-rgb"
                  className="flex w-full items-center justify-between gap-3 px-4 py-3.5 text-start hover:bg-[#1A73E8]/5 dark:hover:bg-[#8AB4F8]/10"
                >
                  <div className="flex items-start gap-3">
                    <Zap className="mt-0.5 h-5 w-5 shrink-0 text-[#00B8D4] dark:text-[#00E5FF]" />
                    <div>
                      <div className="flex items-center gap-2 text-sm font-medium">
                        <span>
                          {t(
                            "gboard_patches_neo_rgb_title",
                            "Neo RGB LED Theme"
                          )}
                        </span>
                        <span className="rounded-md bg-[#E8F0FE] px-1.5 py-0.5 font-mono text-[10px] font-semibold text-[#1A73E8] dark:bg-[#172554] dark:text-[#00E5FF]">
                          {settings.neoRgb.enabled
                            ? formatSpeedMultiplier(settings.neoRgb.speedPercent)
                            : "Off"}
                        </span>
                      </div>
                      <div className="text-xs text-[#5F6B7A] dark:text-[#AAB3C0]">
                        {t(
                          "gboard_patches_neo_rgb_summary",
                          "Reactive tap waves, neon spectrum modes, and custom speed"
                        )}
                      </div>
                    </div>
                  </div>
                  <ChevronRight
                    className={`h-4 w-4 shrink-0 text-[#5F6B7A] ${
                      isRtl ? "rotate-180" : ""
                    }`}
                  />
                </button>

                <button
                  type="button"
                  onClick={() => pushRoute("gestures_fonts")}
                  data-testid="nav-gestures-fonts"
                  className="flex w-full items-center justify-between gap-3 px-4 py-3.5 text-start hover:bg-[#1A73E8]/5 dark:hover:bg-[#8AB4F8]/10"
                >
                  <div className="flex items-start gap-3">
                    <Hand className="mt-0.5 h-5 w-5 shrink-0 text-[#1A73E8] dark:text-[#8AB4F8]" />
                    <div>
                      <div className="flex flex-wrap items-center gap-2 text-sm font-medium">
                        <span>
                          {t(
                            "gboard_patches_gestures_title",
                            "Gestures & Stylish Fonts"
                          )}
                        </span>
                        <span className="shrink-0 whitespace-nowrap rounded-md bg-[#E8F0FE] px-1.5 py-0.5 font-mono text-[10px] font-semibold text-[#1A73E8] dark:bg-[#172554] dark:text-[#8AB4F8]">
                          {UNICODE_FONT_OPTIONS.find(
                            (f) => f.id === settings.unicodeFontStyle
                          )?.label ?? "Normal"}
                        </span>
                      </div>
                      <div className="text-xs text-[#5F6B7A] dark:text-[#AAB3C0]">
                        {t(
                          "gboard_patches_gestures_summary",
                          "Swipe up accept, words above keys, delete/select swipes, emoji & 13 Unicode fonts"
                        )}
                      </div>
                    </div>
                  </div>
                  <ChevronRight
                    className={`h-4 w-4 shrink-0 text-[#5F6B7A] ${
                      isRtl ? "rotate-180" : ""
                    }`}
                  />
                </button>

                <button
                  type="button"
                  onClick={() => pushRoute("clipboard_history")}
                  className="flex w-full items-center justify-between gap-3 px-4 py-3.5 text-start hover:bg-[#1A73E8]/5 dark:hover:bg-[#8AB4F8]/10"
                >
                  <div className="flex items-start gap-3">
                    <ClipboardList className="mt-0.5 h-5 w-5 shrink-0 text-[#1A73E8] dark:text-[#8AB4F8]" />
                    <div>
                      <div className="text-sm font-medium">
                        {t(
                          "gboard_patches_clipboard_history_title",
                          "Clipboard history"
                        )}
                      </div>
                      <div className="text-xs text-[#5F6B7A] dark:text-[#AAB3C0]">
                        {t("gboard_patches_current_value_label", "Current")}:{" "}
                        {durationLabelMap[settings.clipboardDuration]} · 100
                        items
                      </div>
                    </div>
                  </div>
                  <ChevronRight
                    className={`h-4 w-4 shrink-0 text-[#5F6B7A] ${
                      isRtl ? "rotate-180" : ""
                    }`}
                  />
                </button>

                <button
                  type="button"
                  onClick={() => pushRoute("phenotype")}
                  className="flex w-full items-center justify-between gap-3 px-4 py-3.5 text-start hover:bg-[#1A73E8]/5 dark:hover:bg-[#8AB4F8]/10"
                >
                  <div className="flex items-start gap-3">
                    <ShieldCheck className="mt-0.5 h-5 w-5 shrink-0 text-[#1A73E8] dark:text-[#8AB4F8]" />
                    <div>
                      <div className="text-sm font-medium">
                        Phenotype Flag Baseline
                      </div>
                      <div className="text-xs text-[#5F6B7A] dark:text-[#AAB3C0]">
                        Inspect {activeFlags.length} active runtime overrides
                      </div>
                    </div>
                  </div>
                  <ChevronRight
                    className={`h-4 w-4 shrink-0 text-[#5F6B7A] ${
                      isRtl ? "rotate-180" : ""
                    }`}
                  />
                </button>
              </div>
            </div>

            {/* Section: UI & Keyboard Behavior */}
            <div className="space-y-1.5">
              <div className="px-1 text-xs font-semibold tracking-wider text-[#1A73E8] uppercase dark:text-[#8AB4F8]">
                {t("gboard_patches_section_ui_keyboard", "Look & keyboard")}
              </div>
              <div className="divide-y divide-[#0F172A]/10 overflow-hidden rounded-2xl border border-[#0F172A]/10 bg-white dark:divide-white/10 dark:border-white/10 dark:bg-[#161B22]">
                <div className="flex items-center justify-between gap-3 px-4 py-3">
                  <div>
                    <div className="text-sm font-medium">
                      {t(
                        "gboard_patches_expressive_look_title",
                        "Expressive look"
                      )}
                    </div>
                    <div className="text-xs text-[#5F6B7A] dark:text-[#AAB3C0]">
                      {t(
                        "gboard_patches_expressive_look_summary",
                        "Pill-shaped rounded keycaps, 28dp top corners, and sunburst toolbar"
                      )}
                    </div>
                  </div>
                  <ToggleSwitch
                    label="Expressive look"
                    checked={settings.expressiveLookEnabled}
                    onChange={(v) => onUpdate({ expressiveLookEnabled: v })}
                  />
                </div>

                <div className="flex items-center justify-between gap-3 px-4 py-3">
                  <div>
                    <div className="text-sm font-medium">
                      {t("gboard_patches_key_bounce_title", "Key press bounce")}
                    </div>
                    <div className="text-xs text-[#5F6B7A] dark:text-[#AAB3C0]">
                      {t(
                        "gboard_patches_key_bounce_summary",
                        "Material 3 Expressive spring scale feedback on key tap"
                      )}
                    </div>
                  </div>
                  <ToggleSwitch
                    label="Key press bounce"
                    checked={settings.expressiveKeyBounceEnabled}
                    disabled={!settings.expressiveLookEnabled}
                    onChange={(v) =>
                      onUpdate({ expressiveKeyBounceEnabled: v })
                    }
                  />
                </div>

                <div className="flex items-center justify-between gap-3 px-4 py-3">
                  <div>
                    <div className="text-sm font-medium">
                      {t(
                        "gboard_patches_google_sans_title",
                        "Google Sans Flex"
                      )}
                    </div>
                    <div className="text-xs text-[#5F6B7A] dark:text-[#AAB3C0]">
                      {t(
                        "gboard_patches_google_sans_summary",
                        "Use rounded geometric typography on keycaps and suggestion strip"
                      )}
                    </div>
                  </div>
                  <ToggleSwitch
                    label="Google Sans Flex"
                    checked={settings.googleSansEnabled}
                    onChange={(v) => onUpdate({ googleSansEnabled: v })}
                  />
                </div>

                <div className="flex items-center justify-between gap-3 px-4 py-3">
                  <div>
                    <div className="text-sm font-medium">
                      {t(
                        "gboard_patches_undo_button_title",
                        "Proactive Undo button"
                      )}
                    </div>
                    <div className="text-xs text-[#5F6B7A] dark:text-[#AAB3C0]">
                      {t(
                        "gboard_patches_undo_button_summary",
                        "Show 1-tap Undo in the suggestion strip with unlimited history"
                      )}
                    </div>
                  </div>
                  <ToggleSwitch
                    label="Proactive Undo button"
                    checked={settings.undoButtonEnabled}
                    onChange={(v) => onUpdate({ undoButtonEnabled: v })}
                  />
                </div>

                <div className="flex items-center justify-between gap-3 px-4 py-3">
                  <div>
                    <div className="text-sm font-medium">
                      {t(
                        "gboard_patches_frequently_used_emojis_title",
                        "Frequently used emojis"
                      )}
                    </div>
                    <div className="text-xs text-[#5F6B7A] dark:text-[#AAB3C0]">
                      {t(
                        "gboard_patches_frequently_used_emojis_summary",
                        "Sort emoji recents tab by frequency instead of chronological recency"
                      )}
                    </div>
                  </div>
                  <ToggleSwitch
                    label="Frequently used emojis"
                    checked={settings.frequentEmojisEnabled}
                    onChange={(v) => onUpdate({ frequentEmojisEnabled: v })}
                  />
                </div>

                <div className="flex items-center justify-between gap-3 px-4 py-3">
                  <div>
                    <div className="text-sm font-medium">
                      {t(
                        "gboard_patches_language_cycle_skip_duplicates_title",
                        "Deduplicate multilingual globe cycle"
                      )}
                    </div>
                    <div className="text-xs text-[#5F6B7A] dark:text-[#AAB3C0]">
                      {t(
                        "gboard_patches_language_cycle_skip_duplicates_summary",
                        "Skip duplicate paired layouts when tapping the globe key"
                      )}
                    </div>
                  </div>
                  <ToggleSwitch
                    label="Deduplicate multilingual globe cycle"
                    checked={settings.languageCycleSkipDuplicates}
                    onChange={(v) =>
                      onUpdate({ languageCycleSkipDuplicates: v })
                    }
                  />
                </div>
              </div>
            </div>

            {/* Section: About */}
            <div className="space-y-1.5">
              <div className="px-1 text-xs font-semibold tracking-wider text-[#1A73E8] uppercase dark:text-[#8AB4F8]">
                {t("gboard_patches_section_about", "About")}
              </div>
              <div className="divide-y divide-[#0F172A]/10 overflow-hidden rounded-2xl border border-[#0F172A]/10 bg-white dark:divide-white/10 dark:border-white/10 dark:bg-[#161B22]">
                <div className="flex items-center justify-between px-4 py-3 text-sm">
                  <span className="text-[#5F6B7A] dark:text-[#AAB3C0]">
                    {t(
                      "gboard_patches_update_info_package_name",
                      "Package name"
                    )}
                  </span>
                  <span className="font-mono text-xs font-medium">
                    com.akshaykadam.pixelboard
                  </span>
                </div>
                <div className="flex items-center justify-between px-4 py-3 text-sm">
                  <span className="text-[#5F6B7A] dark:text-[#AAB3C0]">
                    {t("gboard_patches_update_info_author", "Author")}
                  </span>
                  <a
                    href="https://github.com/Akshayykadam/PixelBoard"
                    target="_blank"
                    rel="noreferrer"
                    className="inline-flex items-center gap-1 font-medium text-[#1A73E8] hover:underline dark:text-[#8AB4F8]"
                  >
                    Akshay Kadam
                    <ExternalLink className="h-3.5 w-3.5" />
                  </a>
                </div>
              </div>
            </div>
          </>
        )}

        {currentRoute === "ai_voice" && (
          <div className="space-y-3">
            <div className="rounded-2xl bg-[#E8F0FE] p-4 text-xs text-[#101828] dark:bg-[#172554] dark:text-[#F3F5F8]">
              {t(
                "gboard_patches_group_keyboard_header_summary",
                "Manage AI Writing Tools, Advanced Voice Typing, and Gemini Rambler dictation settings."
              )}
            </div>
            <div className="divide-y divide-[#0F172A]/10 overflow-hidden rounded-2xl border border-[#0F172A]/10 bg-white dark:divide-white/10 dark:border-white/10 dark:bg-[#161B22]">
              <button
                type="button"
                onClick={() => pushRoute("ai_writing_tools")}
                className="flex w-full items-center justify-between px-4 py-3.5 text-start hover:bg-[#1A73E8]/5 dark:hover:bg-[#8AB4F8]/10"
              >
                <div>
                  <div className="text-sm font-medium">
                    {t(
                      "gboard_patches_ai_writing_tools_title",
                      "AI Writing Tools"
                    )}
                  </div>
                  <div className="text-xs text-[#5F6B7A] dark:text-[#AAB3C0]">
                    {t(
                      "gboard_patches_ai_writing_tools_summary",
                      "Proofread, rephrase, and rewrite tone"
                    )}
                  </div>
                </div>
                <ChevronRight
                  className={`h-4 w-4 text-[#5F6B7A] ${
                    isRtl ? "rotate-180" : ""
                  }`}
                />
              </button>

              <button
                type="button"
                onClick={() => pushRoute("advanced_voice")}
                className="flex w-full items-center justify-between px-4 py-3.5 text-start hover:bg-[#1A73E8]/5 dark:hover:bg-[#8AB4F8]/10"
              >
                <div>
                  <div className="text-sm font-medium">
                    {t(
                      "gboard_patches_advanced_voice_title",
                      "Advanced Voice Typing"
                    )}
                  </div>
                  <div className="text-xs text-[#5F6B7A] dark:text-[#AAB3C0]">
                    {t(
                      "gboard_patches_advanced_voice_summary",
                      "Auto-punctuation and Rambler engine unlock"
                    )}
                  </div>
                </div>
                <ChevronRight
                  className={`h-4 w-4 text-[#5F6B7A] ${
                    isRtl ? "rotate-180" : ""
                  }`}
                />
              </button>

              <button
                type="button"
                onClick={() => pushRoute("rambler_voice")}
                className="flex w-full items-center justify-between px-4 py-3.5 text-start hover:bg-[#1A73E8]/5 dark:hover:bg-[#8AB4F8]/10"
              >
                <div>
                  <div className="text-sm font-medium">
                    {t(
                      "gboard_patches_rambler_voice_title",
                      "Rambler Voice Typing"
                    )}
                  </div>
                  <div className="text-xs text-[#5F6B7A] dark:text-[#AAB3C0]">
                    {t(
                      "gboard_patches_rambler_voice_summary",
                      "Natural dictation cleanup and Verbatim mode"
                    )}
                  </div>
                </div>
                <ChevronRight
                  className={`h-4 w-4 text-[#5F6B7A] ${
                    isRtl ? "rotate-180" : ""
                  }`}
                />
              </button>
            </div>
          </div>
        )}

        {currentRoute === "ai_writing_tools" && (
          <div className="space-y-3">
            <div className="rounded-2xl bg-[#E8F0FE] p-4 text-xs text-[#101828] dark:bg-[#172554] dark:text-[#F3F5F8]">
              {t(
                "gboard_patches_ai_writing_tools_header_summary",
                "Proofreading and tone adjustments across supported input fields."
              )}
            </div>
            <div className="divide-y divide-[#0F172A]/10 overflow-hidden rounded-2xl border border-[#0F172A]/10 bg-white dark:divide-white/10 dark:border-white/10 dark:bg-[#161B22]">
              <div className="flex items-center justify-between gap-3 px-4 py-3.5">
                <div>
                  <div className="text-sm font-medium">
                    {t(
                      "gboard_patches_ai_writing_tools_enabled_title",
                      "Enable AI Writing Tools"
                    )}
                  </div>
                  <div className="text-xs text-[#5F6B7A] dark:text-[#AAB3C0]">
                    {t(
                      "gboard_patches_ai_writing_tools_enabled_summary",
                      "Show Proofread and Rewrite in suggestion strip and tools menu"
                    )}
                  </div>
                </div>
                <ToggleSwitch
                  label="Enable AI Writing Tools"
                  checked={settings.aiWritingToolsEnabled}
                  onChange={(v) => onUpdate({ aiWritingToolsEnabled: v })}
                />
              </div>
              <div className="flex items-center justify-between gap-3 px-4 py-3.5">
                <div>
                  <div className="text-sm font-medium">
                    {t(
                      "gboard_patches_ai_writing_tools_all_keyboards_title",
                      "Support All Keyboards"
                    )}
                  </div>
                  <div className="text-xs text-[#5F6B7A] dark:text-[#AAB3C0]">
                    {t(
                      "gboard_patches_ai_writing_tools_all_keyboards_summary",
                      "Extend AI writing assistance beyond English layouts"
                    )}
                  </div>
                </div>
                <ToggleSwitch
                  label="Support All Keyboards"
                  checked={settings.aiWritingToolsAllKeyboards}
                  disabled={!settings.aiWritingToolsEnabled}
                  onChange={(v) => onUpdate({ aiWritingToolsAllKeyboards: v })}
                />
              </div>
            </div>
          </div>
        )}

        {currentRoute === "advanced_voice" && (
          <div className="space-y-3">
            <div className="rounded-2xl bg-[#E8F0FE] p-4 text-xs text-[#101828] dark:bg-[#172554] dark:text-[#F3F5F8]">
              {t(
                "gboard_patches_advanced_voice_header_summary",
                "Enables Advanced Voice Typing and checks Speech Services / offline dictation payload readiness."
              )}
            </div>
            <div className="overflow-hidden rounded-2xl border border-[#0F172A]/10 bg-white dark:border-white/10 dark:bg-[#161B22]">
              <div className="flex items-center justify-between gap-3 px-4 py-3.5">
                <div>
                  <div className="text-sm font-medium">
                    {t(
                      "gboard_patches_advanced_voice_enabled_title",
                      "Enable Advanced Voice Typing"
                    )}
                  </div>
                  <div className="text-xs text-[#5F6B7A] dark:text-[#AAB3C0]">
                    {t(
                      "gboard_patches_advanced_voice_enabled_summary",
                      "Unlock Rambler natural dictation and auto-punctuation"
                    )}
                  </div>
                </div>
                <ToggleSwitch
                  label="Enable Advanced Voice Typing"
                  checked={settings.advancedVoiceEnabled}
                  onChange={(v) => onUpdate({ advancedVoiceEnabled: v })}
                />
              </div>
            </div>
            <div className="rounded-2xl border border-[#0F172A]/10 bg-white p-4 text-xs dark:border-white/10 dark:bg-[#161B22]">
              <div className="flex items-center gap-2 font-semibold">
                <Mic className="h-4 w-4 text-[#1A73E8] dark:text-[#8AB4F8]" />
                {t(
                  "gboard_patches_advanced_voice_section_offline_speech_model",
                  "Offline Speech Model Readiness"
                )}
              </div>
              <p className="mt-1.5 text-[#5F6B7A] dark:text-[#AAB3C0]">
                {t(
                  "gboard_patches_advanced_voice_payload_present_summary",
                  "On Android, GboardDictationPayloadDetector verifies libdictation_jni.so inside the APK and queries Google Speech Services (com.google.android.tts)."
                )}
              </p>
            </div>
          </div>
        )}

        {currentRoute === "rambler_voice" && (
          <div className="space-y-3">
            <div className="rounded-2xl bg-[#E8F0FE] p-4 text-xs text-[#101828] dark:bg-[#172554] dark:text-[#F3F5F8]">
              {t(
                "gboard_patches_rambler_header_summary",
                "Gemini Rambler cleans filler words and self-corrections in real time with a 1.5s display rotation grace period."
              )}
            </div>
            <div className="divide-y divide-[#0F172A]/10 overflow-hidden rounded-2xl border border-[#0F172A]/10 bg-white dark:divide-white/10 dark:border-white/10 dark:bg-[#161B22]">
              <div className="flex items-center justify-between gap-3 px-4 py-3.5">
                <div>
                  <div className="text-sm font-medium">
                    {t(
                      "gboard_patches_rambler_use_dictation_title",
                      "Use Rambler Dictation"
                    )}
                  </div>
                  <div className="text-xs text-[#5F6B7A] dark:text-[#AAB3C0]">
                    {t(
                      "gboard_patches_rambler_use_dictation_summary",
                      "Automatically remove um/uh stutters and apply self-corrections"
                    )}
                  </div>
                </div>
                <ToggleSwitch
                  label="Use Rambler Dictation"
                  checked={settings.ramblerEnabled}
                  disabled={!settings.advancedVoiceEnabled}
                  onChange={(v) => onUpdate({ ramblerEnabled: v })}
                />
              </div>

              <div className="flex items-center justify-between gap-3 px-4 py-3.5">
                <div>
                  <div className="text-sm font-medium">
                    {t(
                      "gboard_patches_rambler_verbatim_title",
                      "Verbatim Dictation"
                    )}
                  </div>
                  <div className="text-xs text-[#5F6B7A] dark:text-[#AAB3C0]">
                    {t(
                      "gboard_patches_rambler_verbatim_summary",
                      "Keep exact spoken words without Rambler cleanup"
                    )}
                  </div>
                </div>
                <ToggleSwitch
                  label="Verbatim Dictation"
                  checked={settings.ramblerVerbatimMode}
                  disabled={
                    !settings.advancedVoiceEnabled || !settings.ramblerEnabled
                  }
                  onChange={(v) => onUpdate({ ramblerVerbatimMode: v })}
                />
              </div>
            </div>
          </div>
        )}

        {currentRoute === "clipboard_history" && (
          <div className="space-y-3">
            <div className="rounded-2xl bg-[#E8F0FE] p-4 text-xs text-[#101828] dark:bg-[#172554] dark:text-[#F3F5F8]">
              {t(
                "gboard_patches_clipboard_history_header_summary",
                "Recent unpinned clipboard capacity expanded from 5 to 100 clips with configurable retention."
              )}
            </div>
            <div className="rounded-2xl border border-[#0F172A]/10 bg-white p-4 dark:border-white/10 dark:bg-[#161B22]">
              <div className="text-sm font-medium">
                {t(
                  "gboard_patches_clipboard_history_duration_title",
                  "Clipboard retention duration"
                )}
              </div>
              <p className="mt-1 text-xs text-[#5F6B7A] dark:text-[#AAB3C0]">
                {t(
                  "gboard_patches_clipboard_history_duration_summary",
                  "Choose how long unpinned clips remain in history."
                )}
              </p>
              <div className="mt-3 grid grid-cols-1 gap-2">
                {(["1", "24", "168", "720", "876000"] as ClipboardDurationToken[]).map(
                  (token) => {
                    const selected = settings.clipboardDuration === token;
                    return (
                      <button
                        key={token}
                        type="button"
                        onClick={() => onUpdate({ clipboardDuration: token })}
                        className={`flex items-center justify-between rounded-xl border px-3.5 py-2.5 text-sm transition ${
                          selected
                            ? "border-[#1A73E8] bg-[#E8F0FE] font-medium text-[#1A73E8] dark:border-[#8AB4F8] dark:bg-[#172554] dark:text-[#8AB4F8]"
                            : "border-[#0F172A]/10 hover:bg-[#F5F7FB] dark:border-white/10 dark:hover:bg-[#121821]"
                        }`}
                      >
                        <span>{durationLabelMap[token]}</span>
                        <span className="font-mono text-xs opacity-70">
                          {token}h
                        </span>
                      </button>
                    );
                  }
                )}
              </div>
            </div>
          </div>
        )}

        {currentRoute === "neo_rgb" && (
          <div className="space-y-3" data-testid="neo-rgb-settings-screen">
            <NeoRgbMiniPreview
              config={settings.neoRgb}
              expressiveLook={settings.expressiveLookEnabled}
              title={t("gboard_patches_neo_rgb_preview_title", "Live Preview")}
              hint={t(
                "gboard_patches_neo_rgb_preview_hint",
                "Tap any preview key to test reactive Neo waves and custom speed"
              )}
              statusActiveLabel={t(
                "gboard_patches_neo_rgb_status_active",
                "Active"
              )}
              statusPreviewLabel="Preview"
            />

            {/* Master Toggles */}
            <div className="divide-y divide-[#0F172A]/10 overflow-hidden rounded-2xl border border-[#0F172A]/10 bg-white dark:divide-white/10 dark:border-white/10 dark:bg-[#161B22]">
              <div className="flex items-center justify-between gap-3 px-4 py-3.5">
                <div>
                  <div className="text-sm font-medium">
                    {t(
                      "gboard_patches_neo_rgb_enabled_title",
                      "Enable Neo RGB LED Theme"
                    )}
                  </div>
                  <div className="text-xs text-[#5F6B7A] dark:text-[#AAB3C0]">
                    {t(
                      "gboard_patches_neo_rgb_enabled_summary",
                      "Apply 60 FPS neon lighting and reactive tap animations across the keyboard"
                    )}
                  </div>
                </div>
                <ToggleSwitch
                  label="Enable Neo RGB LED Theme"
                  checked={settings.neoRgb.enabled}
                  onChange={(v) => updateNeoRgb({ enabled: v })}
                />
              </div>

              <div className="flex items-center justify-between gap-3 px-4 py-3.5">
                <div>
                  <div className="text-sm font-medium">
                    {t(
                      "gboard_patches_neo_rgb_swipe_trail_title",
                      "Neo & Accent Swipe Trail"
                    )}
                  </div>
                  <div className="text-xs text-[#5F6B7A] dark:text-[#AAB3C0]">
                    {t(
                      "gboard_patches_neo_rgb_swipe_trail_summary",
                      "Render smooth neon glide trails under Neo RGB and a matching accent ribbon on standard themes"
                    )}
                  </div>
                </div>
                <ToggleSwitch
                  label="Neo & Accent Swipe Trail"
                  checked={settings.neoRgb.swipeTrailEnabled}
                  onChange={(v) => updateNeoRgb({ swipeTrailEnabled: v })}
                />
              </div>

              <div className="flex items-center justify-between gap-3 px-4 py-3.5">
                <div>
                  <div className="text-sm font-medium">
                    {t(
                      "gboard_patches_neo_rgb_long_press_title",
                      "Long-Press Full RGB LED"
                    )}
                  </div>
                  <div className="text-xs text-[#5F6B7A] dark:text-[#AAB3C0]">
                    {t(
                      "gboard_patches_neo_rgb_long_press_summary",
                      "Light up the full keyboard in reactive RGB spectrum when holding any key (≥280ms)"
                    )}
                  </div>
                </div>
                <ToggleSwitch
                  label="Long-Press Full RGB LED"
                  checked={settings.neoRgb.longPressFullRgb}
                  onChange={(v) => updateNeoRgb({ longPressFullRgb: v })}
                />
              </div>
            </div>

            {/* Ambient Animation Mode */}
            <div className="rounded-2xl border border-[#0F172A]/10 bg-white p-4 dark:border-white/10 dark:bg-[#161B22]">
              <div className="text-xs font-semibold tracking-wider text-[#1A73E8] uppercase dark:text-[#8AB4F8]">
                {t("gboard_patches_neo_rgb_mode_title", "Ambient Animation Mode")}
              </div>
              <div
                data-testid="neo-rgb-mode-group"
                className="mt-2.5 grid grid-cols-2 gap-2"
              >
                {NEO_RGB_MODE_OPTIONS.map((opt) => {
                  const selected = settings.neoRgb.mode === opt.id;
                  return (
                    <button
                      key={opt.id}
                      type="button"
                      data-testid={`neo-mode-${opt.id}`}
                      onClick={() => updateNeoRgb({ mode: opt.id })}
                      className={`rounded-xl border px-3 py-2 text-start transition ${
                        selected
                          ? "border-[#1A73E8] bg-[#E8F0FE] text-[#1A73E8] dark:border-[#00E5FF] dark:bg-[#0B2239] dark:text-[#00E5FF]"
                          : "border-[#0F172A]/10 hover:bg-[#F5F7FB] dark:border-white/10 dark:hover:bg-[#121821]"
                      }`}
                    >
                      <div className="text-xs font-semibold">{opt.label}</div>
                      <div className="mt-0.5 text-[10px] opacity-75">
                        {opt.description}
                      </div>
                    </button>
                  );
                })}
              </div>
            </div>

            {/* Tap Wave Animation */}
            <div className="rounded-2xl border border-[#0F172A]/10 bg-white p-4 dark:border-white/10 dark:bg-[#161B22]">
              <div className="text-xs font-semibold tracking-wider text-[#1A73E8] uppercase dark:text-[#8AB4F8]">
                {t(
                  "gboard_patches_neo_rgb_tap_effect_title",
                  "Tap Wave Animation"
                )}
              </div>
              <div
                data-testid="neo-rgb-tap-group"
                className="mt-2.5 flex flex-wrap gap-1.5"
              >
                {NEO_RGB_TAP_EFFECT_OPTIONS.map((opt) => {
                  const selected = settings.neoRgb.tapEffect === opt.id;
                  return (
                    <button
                      key={opt.id}
                      type="button"
                      data-testid={`neo-tap-${opt.id}`}
                      onClick={() => updateNeoRgb({ tapEffect: opt.id })}
                      className={`rounded-lg border px-2.5 py-1.5 text-xs font-medium transition ${
                        selected
                          ? "border-[#1A73E8] bg-[#E8F0FE] text-[#1A73E8] dark:border-[#00E5FF] dark:bg-[#0B2239] dark:text-[#00E5FF]"
                          : "border-[#0F172A]/10 text-[#5F6B7A] hover:bg-[#F5F7FB] dark:border-white/10 dark:text-[#AAB3C0] dark:hover:bg-[#121821]"
                      }`}
                    >
                      {opt.label}
                    </button>
                  );
                })}
              </div>
            </div>

            {/* Neo Color Palette */}
            <div className="rounded-2xl border border-[#0F172A]/10 bg-white p-4 dark:border-white/10 dark:bg-[#161B22]">
              <div className="text-xs font-semibold tracking-wider text-[#1A73E8] uppercase dark:text-[#8AB4F8]">
                {t(
                  "gboard_patches_neo_rgb_palette_title",
                  "Neo Color Palette"
                )}
              </div>
              <div
                data-testid="neo-rgb-palette-group"
                className="mt-2.5 grid grid-cols-2 gap-2"
              >
                {NEO_RGB_PALETTE_OPTIONS.map((pal) => {
                  const selected = settings.neoRgb.palette === pal.id;
                  return (
                    <button
                      key={pal.id}
                      type="button"
                      data-testid={`neo-palette-${pal.id}`}
                      onClick={() => updateNeoRgb({ palette: pal.id })}
                      className={`flex flex-col gap-1.5 rounded-xl border px-3 py-2 text-start transition ${
                        selected
                          ? "border-[#1A73E8] bg-[#E8F0FE] text-[#1A73E8] dark:border-[#00E5FF] dark:bg-[#0B2239] dark:text-[#00E5FF]"
                          : "border-[#0F172A]/10 hover:bg-[#F5F7FB] dark:border-white/10 dark:hover:bg-[#121821]"
                      }`}
                    >
                      <span className="text-xs font-semibold">{pal.label}</span>
                      <div className="flex gap-1">
                        {pal.stops.map((hex, i) => (
                          <span
                            key={i}
                            className="h-2.5 flex-1 rounded-sm"
                            style={{ backgroundColor: hex }}
                          />
                        ))}
                      </div>
                    </button>
                  );
                })}
              </div>

              {settings.neoRgb.palette === "single_neon" && (
                <div className="mt-3 border-t border-[#0F172A]/10 pt-3 dark:border-white/10">
                  <div className="mb-2 text-xs font-medium">
                    {t(
                      "gboard_patches_neo_rgb_single_color_title",
                      "Single Neon Color"
                    )}
                  </div>
                  <div className="flex flex-wrap items-center gap-2">
                    {NEO_RGB_SINGLE_COLOR_PRESETS.map((preset) => {
                      const active =
                        settings.neoRgb.singleColor.toUpperCase() ===
                        preset.hex.toUpperCase();
                      return (
                        <button
                          key={preset.hex}
                          type="button"
                          title={preset.label}
                          onClick={() =>
                            updateNeoRgb({ singleColor: preset.hex })
                          }
                          className={`flex items-center gap-1.5 rounded-lg border px-2 py-1 text-[11px] font-medium ${
                            active
                              ? "border-[#1A73E8] bg-[#E8F0FE] text-[#1A73E8] dark:border-[#00E5FF] dark:bg-[#0B2239] dark:text-[#00E5FF]"
                              : "border-[#0F172A]/10 dark:border-white/10"
                          }`}
                        >
                          <span
                            className="h-3 w-3 rounded-full"
                            style={{ backgroundColor: preset.hex }}
                          />
                          <span>{preset.label}</span>
                        </button>
                      );
                    })}
                    <input
                      type="color"
                      aria-label="Custom single neon color"
                      value={settings.neoRgb.singleColor}
                      onChange={(e) =>
                        updateNeoRgb({
                          singleColor: e.target.value.toUpperCase(),
                        })
                      }
                      className="h-7 w-9 cursor-pointer rounded border border-[#0F172A]/10 bg-transparent p-0.5 dark:border-white/10"
                    />
                  </div>
                </div>
              )}
            </div>

            {/* Speed & Glow Sliders */}
            <div className="space-y-3.5 rounded-2xl border border-[#0F172A]/10 bg-white p-4 dark:border-white/10 dark:bg-[#161B22]">
              <div className="text-xs font-semibold tracking-wider text-[#1A73E8] uppercase dark:text-[#8AB4F8]">
                {t(
                  "gboard_patches_neo_rgb_section_tuning",
                  "Speed & Glow Tuning"
                )}
              </div>

              <div>
                <div className="mb-1 flex items-center justify-between text-xs">
                  <label htmlFor="neo-speed-slider" className="font-medium">
                    {t(
                      "gboard_patches_neo_rgb_speed_title",
                      "Animation Speed"
                    )}
                  </label>
                  <span
                    data-testid="neo-speed-badge"
                    className="rounded-md bg-[#E8F0FE] px-2 py-0.5 font-mono text-[11px] font-semibold text-[#1A73E8] dark:bg-[#0B2239] dark:text-[#00E5FF]"
                  >
                    {formatSpeedMultiplier(settings.neoRgb.speedPercent)}
                  </span>
                </div>
                <input
                  id="neo-speed-slider"
                  data-testid="neo-speed-slider"
                  type="range"
                  min={25}
                  max={300}
                  step={5}
                  value={settings.neoRgb.speedPercent}
                  onChange={(e) =>
                    updateNeoRgb({ speedPercent: Number(e.target.value) })
                  }
                  className="h-2 w-full cursor-pointer accent-[#1A73E8] dark:accent-[#00E5FF]"
                />
                <div className="mt-1 flex justify-between text-[10px] text-[#5F6B7A] dark:text-[#AAB3C0]">
                  <span>0.25x Chill</span>
                  <span>1.00x Default</span>
                  <span>3.00x Hyper</span>
                </div>
              </div>

              <div>
                <div className="mb-1 flex items-center justify-between text-xs">
                  <label htmlFor="neo-brightness-slider" className="font-medium">
                    {t(
                      "gboard_patches_neo_rgb_brightness_title",
                      "LED Glow Brightness"
                    )}
                  </label>
                  <span
                    data-testid="neo-brightness-badge"
                    className="rounded-md bg-[#EEF3FB] px-2 py-0.5 font-mono text-[11px] font-semibold text-[#1A73E8] dark:bg-[#121821] dark:text-[#8AB4F8]"
                  >
                    {settings.neoRgb.brightnessPercent}%
                  </span>
                </div>
                <input
                  id="neo-brightness-slider"
                  data-testid="neo-brightness-slider"
                  type="range"
                  min={20}
                  max={100}
                  step={5}
                  value={settings.neoRgb.brightnessPercent}
                  onChange={(e) =>
                    updateNeoRgb({ brightnessPercent: Number(e.target.value) })
                  }
                  className="h-2 w-full cursor-pointer accent-[#1A73E8] dark:accent-[#00E5FF]"
                />
              </div>

              <div>
                <div className="mb-1 flex items-center justify-between text-xs">
                  <label htmlFor="neo-spread-slider" className="font-medium">
                    {t(
                      "gboard_patches_neo_rgb_wave_spread_title",
                      "Tap Wave Spread"
                    )}
                  </label>
                  <span
                    data-testid="neo-spread-badge"
                    className="rounded-md bg-[#EEF3FB] px-2 py-0.5 font-mono text-[11px] font-semibold text-[#1A73E8] dark:bg-[#121821] dark:text-[#8AB4F8]"
                  >
                    {settings.neoRgb.waveRadiusPercent}%
                  </span>
                </div>
                <input
                  id="neo-spread-slider"
                  data-testid="neo-spread-slider"
                  type="range"
                  min={30}
                  max={100}
                  step={5}
                  value={settings.neoRgb.waveRadiusPercent}
                  onChange={(e) =>
                    updateNeoRgb({ waveRadiusPercent: Number(e.target.value) })
                  }
                  className="h-2 w-full cursor-pointer accent-[#1A73E8] dark:accent-[#00E5FF]"
                />
              </div>
            </div>

            {/* Surface & Battery Controls */}
            <div className="divide-y divide-[#0F172A]/10 overflow-hidden rounded-2xl border border-[#0F172A]/10 bg-white dark:divide-white/10 dark:border-white/10 dark:bg-[#161B22]">
              <div className="flex items-center justify-between gap-3 px-4 py-3">
                <div>
                  <div className="text-sm font-medium">
                    {t(
                      "gboard_patches_neo_rgb_oled_backing_title",
                      "OLED Dark Backing"
                    )}
                  </div>
                  <div className="text-xs text-[#5F6B7A] dark:text-[#AAB3C0]">
                    {t(
                      "gboard_patches_neo_rgb_oled_backing_summary",
                      "Deepen the keyboard background for crisp high-contrast neon glow"
                    )}
                  </div>
                </div>
                <ToggleSwitch
                  label="OLED Dark Backing"
                  checked={settings.neoRgb.oledBacking}
                  onChange={(v) => updateNeoRgb({ oledBacking: v })}
                />
              </div>

              <div className="flex items-center justify-between gap-3 px-4 py-3">
                <div>
                  <div className="text-sm font-medium">
                    {t(
                      "gboard_patches_neo_rgb_battery_saver_title",
                      "Auto-pause on Battery Saver"
                    )}
                  </div>
                  <div className="text-xs text-[#5F6B7A] dark:text-[#AAB3C0]">
                    {t(
                      "gboard_patches_neo_rgb_battery_saver_summary",
                      "Freeze continuous animation to save power when Battery Saver is active"
                    )}
                  </div>
                </div>
                <ToggleSwitch
                  label="Auto-pause on Battery Saver"
                  checked={settings.neoRgb.batterySaverPause}
                  onChange={(v) => updateNeoRgb({ batterySaverPause: v })}
                />
              </div>

              <div className="flex items-center justify-between gap-3 px-4 py-3">
                <div>
                  <div className="text-sm font-medium">
                    Simulate Battery Saver
                  </div>
                  <div className="text-xs text-[#5F6B7A] dark:text-[#AAB3C0]">
                    Test static Neo frame freeze when Battery Saver is active
                  </div>
                </div>
                <ToggleSwitch
                  label="Simulate Battery Saver"
                  checked={settings.neoRgb.simulateBatterySaver}
                  disabled={!settings.neoRgb.batterySaverPause}
                  onChange={(v) => updateNeoRgb({ simulateBatterySaver: v })}
                />
              </div>
            </div>

            <button
              type="button"
              data-testid="neo-rgb-reset-btn"
              onClick={() =>
                updateNeoRgb({
                  ...DEFAULT_NEO_RGB_CONFIG,
                  enabled: settings.neoRgb.enabled,
                })
              }
              className="flex w-full items-center justify-center gap-2 rounded-2xl border border-[#0F172A]/10 bg-white px-4 py-3 text-xs font-semibold text-[#5F6B7A] transition hover:bg-[#F5F7FB] hover:text-[#101828] dark:border-white/10 dark:bg-[#161B22] dark:text-[#AAB3C0] dark:hover:bg-[#121821] dark:hover:text-[#F3F5F8]"
            >
              <RotateCcw className="h-3.5 w-3.5" />
              <span>
                {t(
                  "gboard_patches_neo_rgb_reset_title",
                  "Reset Neo RGB defaults"
                )}
              </span>
            </button>
          </div>
        )}

        {currentRoute === "gestures_fonts" && (
          <div className="space-y-3" data-testid="gestures-fonts-screen">
            <div className="rounded-2xl bg-[#E8F0FE] p-4 text-xs text-[#101828] dark:bg-[#172554] dark:text-[#F3F5F8]">
              Configure all 6 PixelBoard productivity gestures (with zero Glide
              Typing conflict), contextual Hinglish/English emoji suggestions,
              and 13 offline Stylish Unicode Fonts.
            </div>

            {/* 6 Core Gestures & Smart Suggestions */}
            <div className="divide-y divide-[#0F172A]/10 overflow-hidden rounded-2xl border border-[#0F172A]/10 bg-white dark:divide-white/10 dark:border-white/10 dark:bg-[#161B22]">
              <div className="flex items-center justify-between gap-3 px-4 py-3">
                <div>
                  <div className="text-sm font-medium">
                    {t(
                      "gboard_patches_gestures_swipe_up_title",
                      "Swipe up to accept suggestion"
                    )}
                  </div>
                  <div className="text-xs text-[#5F6B7A] dark:text-[#AAB3C0]">
                    {t(
                      "gboard_patches_gestures_swipe_up_summary",
                      "Flick up on left, center, or right zones to accept Slot 0, 1, or 2"
                    )}
                  </div>
                </div>
                <ToggleSwitch
                  label="Swipe up to accept suggestion"
                  checked={settings.swipeUpAccept}
                  onChange={(v) => onUpdate({ swipeUpAccept: v })}
                />
              </div>

              <div className="flex items-center justify-between gap-3 px-4 py-3">
                <div>
                  <div className="text-sm font-medium">
                    {t(
                      "gboard_patches_gestures_words_above_title",
                      "Words above the letters"
                    )}
                  </div>
                  <div className="text-xs text-[#5F6B7A] dark:text-[#AAB3C0]">
                    {t(
                      "gboard_patches_gestures_words_above_summary",
                      "Float up to 5 candidate completions above next-letter keys"
                    )}
                  </div>
                </div>
                <ToggleSwitch
                  label="Words above the letters"
                  checked={settings.wordsAboveLetters}
                  onChange={(v) => onUpdate({ wordsAboveLetters: v })}
                />
              </div>

              <div className="flex items-center justify-between gap-3 px-4 py-3">
                <div>
                  <div className="text-sm font-medium">
                    {t(
                      "gboard_patches_gestures_swipe_delete_title",
                      "Swipe left to delete word"
                    )}
                  </div>
                  <div className="text-xs text-[#5F6B7A] dark:text-[#AAB3C0]">
                    {t(
                      "gboard_patches_gestures_swipe_delete_summary",
                      "Straight horizontal leftward flick deletes the previous word without blocking Glide"
                    )}
                  </div>
                </div>
                <ToggleSwitch
                  label="Swipe left to delete word"
                  checked={settings.swipeDeleteWord}
                  onChange={(v) => onUpdate({ swipeDeleteWord: v })}
                />
              </div>

              <div className="flex items-center justify-between gap-3 px-4 py-3">
                <div>
                  <div className="text-sm font-medium">
                    {t(
                      "gboard_patches_gestures_swipe_select_all_title",
                      "Swipe right to select all"
                    )}
                  </div>
                  <div className="text-xs text-[#5F6B7A] dark:text-[#AAB3C0]">
                    {t(
                      "gboard_patches_gestures_swipe_select_all_summary",
                      "Straight rightward flick selects all text in the active input box"
                    )}
                  </div>
                </div>
                <ToggleSwitch
                  label="Swipe right to select all"
                  checked={settings.swipeSelectAll}
                  onChange={(v) => onUpdate({ swipeSelectAll: v })}
                />
              </div>

              <div className="flex items-center justify-between gap-3 px-4 py-3">
                <div>
                  <div className="text-sm font-medium">
                    {t(
                      "gboard_patches_gestures_spacebar_cursor_title",
                      "Spacebar cursor control"
                    )}
                  </div>
                  <div className="text-xs text-[#5F6B7A] dark:text-[#AAB3C0]">
                    {t(
                      "gboard_patches_gestures_spacebar_cursor_summary",
                      "Hold and drag along the spacebar to move the text cursor"
                    )}
                  </div>
                </div>
                <ToggleSwitch
                  label="Spacebar cursor control"
                  checked={settings.spacebarCursor}
                  onChange={(v) => onUpdate({ spacebarCursor: v })}
                />
              </div>

              <div className="flex items-center justify-between gap-3 px-4 py-3">
                <div>
                  <div className="text-sm font-medium">
                    {t(
                      "gboard_patches_gestures_auto_emoji_title",
                      "Automatic emoji suggestions"
                    )}
                  </div>
                  <div className="text-xs text-[#5F6B7A] dark:text-[#AAB3C0]">
                    {t(
                      "gboard_patches_gestures_auto_emoji_summary",
                      "Suggest contextual emojis for English, Hinglish/Benglish (en_in), and Hindi"
                    )}
                  </div>
                </div>
                <ToggleSwitch
                  label="Automatic emoji suggestions"
                  checked={settings.autoEmojiSuggest}
                  onChange={(v) => onUpdate({ autoEmojiSuggest: v })}
                />
              </div>
            </div>

            {/* 13 Stylish Unicode Fonts Switcher */}
            <div className="rounded-2xl border border-[#0F172A]/10 bg-white p-4 dark:border-white/10 dark:bg-[#161B22]">
              <div className="flex items-center justify-between gap-2">
                <div className="flex items-center gap-2 text-xs font-semibold tracking-wider text-[#1A73E8] uppercase dark:text-[#8AB4F8]">
                  <Type className="h-3.5 w-3.5" />
                  <span>
                    {t(
                      "gboard_patches_fonts_section_title",
                      "Stylish Unicode Fonts (13 Styles)"
                    )}
                  </span>
                </div>
                <button
                  type="button"
                  data-testid="unicode-font-reset-btn"
                  onClick={() => onUpdate({ unicodeFontStyle: "normal" })}
                  className="inline-flex items-center gap-1 rounded-lg border border-[#0F172A]/10 px-2 py-1 text-[11px] font-medium text-[#5F6B7A] hover:bg-[#F5F7FB] hover:text-[#101828] dark:border-white/10 dark:text-[#AAB3C0] dark:hover:bg-[#121821] dark:hover:text-[#F3F5F8]"
                >
                  <RotateCcw className="h-3 w-3" />
                  <span>
                    {t(
                      "gboard_patches_fonts_reset_title",
                      "Reset to Normal"
                    )}
                  </span>
                </button>
              </div>

              <div
                data-testid="unicode-font-live-preview"
                className="mt-2.5 rounded-xl border border-[#0F172A]/10 bg-[#F5F7FB] px-3 py-2 text-sm font-medium text-[#101828] dark:border-white/10 dark:bg-[#0F1217] dark:text-[#F3F5F8]"
              >
                {applyUnicodeFont(
                  "PixelBoard 123! 😊",
                  settings.unicodeFontStyle
                )}
              </div>

              <div className="mt-3 grid grid-cols-2 gap-2">
                {UNICODE_FONT_OPTIONS.map((opt) => {
                  const selected = settings.unicodeFontStyle === opt.id;
                  return (
                    <button
                      key={opt.id}
                      type="button"
                      data-testid={`unicode-font-${opt.id}`}
                      onClick={() =>
                        onUpdate({
                          unicodeFontStyle: opt.id as UnicodeFontStyleId,
                        })
                      }
                      className={`flex flex-col rounded-xl border px-3 py-2 text-start transition ${
                        selected
                          ? "border-[#1A73E8] bg-[#E8F0FE] text-[#1A73E8] dark:border-[#8AB4F8] dark:bg-[#172554] dark:text-[#8AB4F8]"
                          : "border-[#0F172A]/10 hover:bg-[#F5F7FB] dark:border-white/10 dark:hover:bg-[#121821]"
                      }`}
                    >
                      <span className="truncate text-sm font-semibold">
                        {opt.preview}
                      </span>
                      <span className="mt-0.5 text-[10px] opacity-75">
                        {opt.label}
                      </span>
                    </button>
                  );
                })}
              </div>
            </div>
          </div>
        )}

        {currentRoute === "phenotype" && (
          <div className="space-y-3">
            <div className="rounded-2xl bg-[#EEF3FB] p-3 text-xs text-[#5F6B7A] dark:bg-[#121821] dark:text-[#AAB3C0]">
              <Info className="mr-1.5 inline h-3.5 w-3.5 text-[#1A73E8] dark:text-[#8AB4F8]" />
              Live Phenotype flag values computed by PixelBoard&apos;s settings
              hooks (`GboardAiWritingToolsRuntime` &amp; `GboardPhenotypeRuntime`):
            </div>
            <div className="divide-y divide-[#0F172A]/10 overflow-hidden rounded-2xl border border-[#0F172A]/10 bg-white dark:divide-white/10 dark:border-white/10 dark:bg-[#161B22]">
              {activeFlags.map((item) => (
                <div
                  key={item.flag}
                  className="flex items-center justify-between gap-2 px-4 py-2.5 text-xs"
                >
                  <div className="min-w-0">
                    <div className="truncate font-mono font-semibold">
                      {item.flag}
                    </div>
                    <div className="text-[11px] text-[#5F6B7A] dark:text-[#AAB3C0]">
                      {item.source}
                    </div>
                  </div>
                  <span className="rounded-md bg-[#EEF3FB] px-2 py-0.5 font-mono font-medium text-[#1A73E8] dark:bg-[#121821] dark:text-[#8AB4F8]">
                    {item.value}
                  </span>
                </div>
              ))}
            </div>
          </div>
        )}
      </div>
    </div>
  );
};
