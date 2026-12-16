export type NeoRgbAmbientMode =
  | "neo_wave"
  | "tap_wave"
  | "breathing"
  | "diagonal_spectrum"
  | "edge_neon_glow"
  | "static_neo";

export type NeoRgbTapEffect =
  | "radial_wave"
  | "neon_burst"
  | "row_col_cross"
  | "wave_and_burst"
  | "off";

export type NeoRgbPaletteId =
  | "neo_rainbow"
  | "cyber_neo"
  | "hyper_plasma"
  | "emerald_matrix"
  | "solar_flare"
  | "single_neon";

export interface NeoRgbConfig {
  enabled: boolean;
  mode: NeoRgbAmbientMode;
  tapEffect: NeoRgbTapEffect;
  palette: NeoRgbPaletteId;
  singleColor: string;
  speedPercent: number; // 25..300
  brightnessPercent: number; // 20..100
  waveRadiusPercent: number; // 30..100
  oledBacking: boolean;
  batterySaverPause: boolean;
  simulateBatterySaver: boolean;
  swipeTrailEnabled: boolean;
  longPressFullRgb: boolean;
}

export const DEFAULT_NEO_RGB_CONFIG: NeoRgbConfig = {
  enabled: false,
  mode: "neo_wave",
  tapEffect: "wave_and_burst",
  palette: "neo_rainbow",
  singleColor: "#00E5FF",
  speedPercent: 100,
  brightnessPercent: 80,
  waveRadiusPercent: 75,
  oledBacking: true,
  batterySaverPause: true,
  simulateBatterySaver: false,
  swipeTrailEnabled: true,
  longPressFullRgb: true,
};

export const NEO_RGB_MODE_OPTIONS: Array<{
  id: NeoRgbAmbientMode;
  label: string;
  description: string;
}> = [
  { id: "neo_wave", label: "Neo Wave", description: "Smooth flowing horizontal spectrum" },
  { id: "tap_wave", label: "Tap Wave Idle", description: "Dark idle frame + glowing tap waves" },
  { id: "breathing", label: "Breathing Pulse", description: "Rhythmic neon perimeter breathing" },
  { id: "diagonal_spectrum", label: "Diagonal Spectrum", description: "Sweeping 45-degree color bands" },
  { id: "edge_neon_glow", label: "Edge Neon Glow", description: "Concentrated neon contour lightbar" },
  { id: "static_neo", label: "Static Neo", description: "Zero-motion static neon gradient" },
];

export const NEO_RGB_TAP_EFFECT_OPTIONS: Array<{
  id: NeoRgbTapEffect;
  label: string;
}> = [
  { id: "wave_and_burst", label: "Wave + Burst" },
  { id: "radial_wave", label: "Radial Ripple Wave" },
  { id: "neon_burst", label: "Neon Keycap Burst" },
  { id: "row_col_cross", label: "Row & Column Cross Beam" },
  { id: "off", label: "Off" },
];

export const NEO_RGB_PALETTE_OPTIONS: Array<{
  id: NeoRgbPaletteId;
  label: string;
  stops: string[];
}> = [
  {
    id: "neo_rainbow",
    label: "Neo Rainbow",
    stops: ["#FF1744", "#FFEA00", "#00E676", "#00E5FF", "#D500F9"],
  },
  {
    id: "cyber_neo",
    label: "Cyber Neo",
    stops: ["#00F5FF", "#7B2FF7", "#FF00CC", "#00C2FF", "#9D4EDD"],
  },
  {
    id: "hyper_plasma",
    label: "Hyper Plasma",
    stops: ["#FF2A85", "#FF7A00", "#FFD600", "#00E5FF", "#651FFF"],
  },
  {
    id: "emerald_matrix",
    label: "Emerald Matrix",
    stops: ["#00FF66", "#00E5A3", "#00B8D4", "#64FFDA", "#1DE9B6"],
  },
  {
    id: "solar_flare",
    label: "Solar Flare",
    stops: ["#FF1744", "#FF6D00", "#FFD600", "#FF9100", "#FF3D00"],
  },
  {
    id: "single_neon",
    label: "Single Neon",
    stops: ["#00E5FF", "#80F2FF", "#00E5FF", "#0A3A54", "#80F2FF"],
  },
];

export const NEO_RGB_SINGLE_COLOR_PRESETS: Array<{
  hex: string;
  label: string;
}> = [
  { hex: "#00E5FF", label: "Electric Cyan" },
  { hex: "#FF00CC", label: "Hyper Magenta" },
  { hex: "#00FF66", label: "Matrix Lime" },
  { hex: "#2979FF", label: "Volt Blue" },
  { hex: "#FF1744", label: "Crimson Pulse" },
  { hex: "#FFD600", label: "Solar Gold" },
];

export function clampAndSnap(
  value: number,
  min: number,
  max: number,
  step: number
): number {
  const clamped = Math.max(min, Math.min(max, value));
  if (step <= 1) return Math.round(clamped);
  const snapped = min + Math.round((clamped - min) / step) * step;
  return Math.max(min, Math.min(max, snapped));
}

export function clampSpeedPercent(value: number): number {
  return clampAndSnap(value, 25, 300, 5);
}

export function clampBrightnessPercent(value: number): number {
  return clampAndSnap(value, 20, 100, 5);
}

export function clampWaveRadiusPercent(value: number): number {
  return clampAndSnap(value, 30, 100, 5);
}

export function computeSpeedMultiplier(speedPercent: number): number {
  return clampSpeedPercent(speedPercent) / 100;
}

export function formatSpeedMultiplier(speedPercent: number): string {
  return `${computeSpeedMultiplier(speedPercent).toFixed(2)}x`;
}

export function computeTapDurationMs(speedPercent: number): number {
  const mult = computeSpeedMultiplier(speedPercent);
  return Math.max(200, Math.min(1800, Math.round(640 / Math.max(0.25, mult))));
}

export function computeSwipeTrailDurationMs(speedPercent: number): number {
  const mult = computeSpeedMultiplier(speedPercent);
  return Math.max(180, Math.min(1300, Math.round(480 / Math.max(0.25, mult))));
}

function parseHexRgb(hex: string): [number, number, number] {
  const clean = hex.replace("#", "").trim();
  if (clean.length !== 6) return [0, 229, 255];
  const r = parseInt(clean.slice(0, 2), 16);
  const g = parseInt(clean.slice(2, 4), 16);
  const b = parseInt(clean.slice(4, 6), 16);
  if ([r, g, b].some((v) => Number.isNaN(v))) return [0, 229, 255];
  return [r, g, b];
}

function rgbToHex(r: number, g: number, b: number): string {
  const toHex = (n: number) =>
    Math.max(0, Math.min(255, Math.round(n)))
      .toString(16)
      .padStart(2, "0")
      .toUpperCase();
  return `#${toHex(r)}${toHex(g)}${toHex(b)}`;
}

export function blendHexColors(fromHex: string, toHex: string, ratio: number): string {
  const t = Math.max(0, Math.min(1, ratio));
  const [r1, g1, b1] = parseHexRgb(fromHex);
  const [r2, g2, b2] = parseHexRgb(toHex);
  return rgbToHex(
    r1 + (r2 - r1) * t,
    g1 + (g2 - g1) * t,
    b1 + (b2 - b1) * t
  );
}

export function getPaletteStops(
  paletteId: NeoRgbPaletteId,
  singleColor: string
): string[] {
  if (paletteId === "single_neon") {
    const safeSingle = /^#[0-9A-Fa-f]{6}$/.test(singleColor)
      ? singleColor.toUpperCase()
      : "#00E5FF";
    const bright = blendHexColors(safeSingle, "#FFFFFF", 0.25);
    const deep = blendHexColors(safeSingle, "#050A18", 0.30);
    return [safeSingle, bright, safeSingle, deep, bright];
  }
  const preset = NEO_RGB_PALETTE_OPTIONS.find((item) => item.id === paletteId);
  return preset ? [...preset.stops] : [...NEO_RGB_PALETTE_OPTIONS[0].stops];
}

export function interpolatePaletteColor(stops: string[], t: number): string {
  if (stops.length === 0) return "#00E5FF";
  if (stops.length === 1) return stops[0];
  let wrapped = t % 1;
  if (wrapped < 0) wrapped += 1;
  const scaled = wrapped * stops.length;
  const idx0 = Math.floor(scaled) % stops.length;
  const idx1 = (idx0 + 1) % stops.length;
  const frac = scaled - Math.floor(scaled);
  return blendHexColors(stops[idx0], stops[idx1], frac);
}

export function hexWithAlpha(hex: string, alpha: number): string {
  const [r, g, b] = parseHexRgb(hex);
  const a = Math.max(0, Math.min(1, alpha)).toFixed(3);
  return `rgba(${r}, ${g}, ${b}, ${a})`;
}

export interface NeoTapEvent {
  active: boolean;
  cx: number;
  cy: number;
  width: number;
  height: number;
  startMs: number;
}

export const MAX_NEO_TAP_EVENTS = 16;

export class TapWaveRingBuffer {
  readonly events: NeoTapEvent[] = Array.from(
    { length: MAX_NEO_TAP_EVENTS },
    () => ({
      active: false,
      cx: 0,
      cy: 0,
      width: 0,
      height: 0,
      startMs: 0,
    })
  );

  private cursor = 0;

  push(cx: number, cy: number, width: number, height: number, startMs: number): void {
    const slot = this.events[this.cursor];
    slot.active = true;
    slot.cx = cx;
    slot.cy = cy;
    slot.width = width;
    slot.height = height;
    slot.startMs = startMs;
    this.cursor = (this.cursor + 1) % MAX_NEO_TAP_EVENTS;
  }

  clear(): void {
    for (const ev of this.events) {
      ev.active = false;
    }
    this.cursor = 0;
  }

  countActive(nowMs: number, speedPercent: number): number {
    const duration = computeTapDurationMs(speedPercent);
    let count = 0;
    for (const ev of this.events) {
      if (!ev.active) continue;
      const elapsed = Math.max(0, nowMs - ev.startMs);
      if (elapsed < duration) {
        count++;
      } else {
        ev.active = false;
      }
    }
    return count;
  }
}

export interface NeoSwipePoint {
  active: boolean;
  x: number;
  y: number;
  timeMs: number;
  strokeId: number;
}

export const MAX_NEO_SWIPE_POINTS = 56;

export class SwipeTrailRingBuffer {
  readonly points: NeoSwipePoint[] = Array.from(
    { length: MAX_NEO_SWIPE_POINTS },
    () => ({
      active: false,
      x: 0,
      y: 0,
      timeMs: 0,
      strokeId: 0,
    })
  );

  private cursor = 0;

  getCursor(): number {
    return this.cursor;
  }

  push(x: number, y: number, timeMs: number, strokeId: number): void {
    const slot = this.points[this.cursor];
    slot.active = true;
    slot.x = x;
    slot.y = y;
    slot.timeMs = timeMs;
    slot.strokeId = strokeId;
    this.cursor = (this.cursor + 1) % MAX_NEO_SWIPE_POINTS;
  }

  clear(): void {
    for (const pt of this.points) {
      pt.active = false;
    }
    this.cursor = 0;
  }

  countActive(nowMs: number, speedPercent: number): number {
    const duration = computeSwipeTrailDurationMs(speedPercent);
    let count = 0;
    for (const pt of this.points) {
      if (!pt.active) continue;
      const elapsed = Math.max(0, nowMs - pt.timeMs);
      if (elapsed < duration) {
        count++;
      } else {
        pt.active = false;
      }
    }
    return count;
  }
}

export const LONG_PRESS_DELAY_MS = 280;
export const LONG_PRESS_RAMP_MS = 180;
export const LONG_PRESS_FADE_MS = 320;

export interface NeoRgbLongPressState {
  active: boolean;
  anchorX: number;
  anchorY: number;
  startedAtMs: number;
  releasedAtMs: number;
}

export interface SpacebarCursorGlowState {
  active: boolean;
  x: number;
  y: number;
  direction: -1 | 0 | 1;
}

export type NeoGestureEffectType = "swipe_up_lift" | "delete_wave" | "select_all_sweep";

export interface NeoGestureEffect {
  active: boolean;
  type: NeoGestureEffectType;
  x: number;
  y: number;
  targetX: number;
  targetY: number;
  startMs: number;
}

export const MAX_NEO_GESTURE_EFFECTS = 8;

export function computeGestureEffectDurationMs(speedPercent: number): number {
  const mult = computeSpeedMultiplier(speedPercent);
  return Math.max(220, Math.min(900, Math.round(460 / Math.max(0.25, mult))));
}

export function computeLongPressIntensity(
  enabled: boolean,
  state: NeoRgbLongPressState | undefined,
  nowMs: number
): number {
  if (!enabled || !state) return 0;
  if (state.active) {
    const heldMs = Math.max(0, nowMs - state.startedAtMs);
    if (heldMs < LONG_PRESS_DELAY_MS) return 0;
    return Math.max(0, Math.min(1, (heldMs - LONG_PRESS_DELAY_MS) / LONG_PRESS_RAMP_MS));
  }
  if (state.releasedAtMs > 0 && state.startedAtMs > 0) {
    const heldBeforeRelease = state.releasedAtMs - state.startedAtMs;
    if (heldBeforeRelease >= LONG_PRESS_DELAY_MS) {
      const fadeElapsed = Math.max(0, nowMs - state.releasedAtMs);
      if (fadeElapsed < LONG_PRESS_FADE_MS) {
        const rem = 1 - fadeElapsed / LONG_PRESS_FADE_MS;
        return Math.max(0, Math.min(1, rem * rem));
      }
    }
  }
  return 0;
}

export class GestureEffectRingBuffer {
  readonly effects: NeoGestureEffect[] = Array.from(
    { length: MAX_NEO_GESTURE_EFFECTS },
    () => ({
      active: false,
      type: "swipe_up_lift",
      x: 0,
      y: 0,
      targetX: 0,
      targetY: 0,
      startMs: 0,
    })
  );

  private cursor = 0;

  push(
    type: NeoGestureEffectType,
    x: number,
    y: number,
    targetX: number,
    targetY: number,
    startMs: number
  ): void {
    const slot = this.effects[this.cursor];
    slot.active = true;
    slot.type = type;
    slot.x = x;
    slot.y = y;
    slot.targetX = targetX;
    slot.targetY = targetY;
    slot.startMs = startMs;
    this.cursor = (this.cursor + 1) % MAX_NEO_GESTURE_EFFECTS;
  }

  clear(): void {
    for (const fx of this.effects) {
      fx.active = false;
    }
    this.cursor = 0;
  }

  countActive(nowMs: number, speedPercent: number): number {
    const duration = computeGestureEffectDurationMs(speedPercent);
    let count = 0;
    for (const fx of this.effects) {
      if (!fx.active) continue;
      const elapsed = Math.max(0, nowMs - fx.startMs);
      if (elapsed < duration) {
        count++;
      } else {
        fx.active = false;
      }
    }
    return count;
  }
}

export function shouldPauseLoop(config: NeoRgbConfig): boolean {
  if (!config.enabled) return true;
  if (config.batterySaverPause && config.simulateBatterySaver) return true;
  if (config.mode === "static_neo") return true;
  return false;
}

export function drawNeoRgbFrame(
  ctx: CanvasRenderingContext2D,
  w: number,
  h: number,
  phase: number,
  nowMs: number,
  topCornerRadiusPx: number,
  config: NeoRgbConfig,
  tapBuffer: TapWaveRingBuffer,
  swipeBuffer?: SwipeTrailRingBuffer,
  fallbackAccentHex = "#00E5FF",
  longPressState?: NeoRgbLongPressState,
  gestureEffects?: GestureEffectRingBuffer,
  cursorGlow?: SpacebarCursorGlowState
): void {
  const hasActiveSwipe = Boolean(
    config.swipeTrailEnabled &&
      swipeBuffer &&
      swipeBuffer.countActive(nowMs, config.speedPercent) > 0
  );
  const hasGestureEffects = Boolean(
    gestureEffects && gestureEffects.countActive(nowMs, config.speedPercent) > 0
  );
  const longPressIntensity = computeLongPressIntensity(
    config.longPressFullRgb,
    longPressState,
    nowMs
  );
  const hasCursorGlow = Boolean(cursorGlow && cursorGlow.active);

  if (
    (!config.enabled &&
      !hasActiveSwipe &&
      !hasGestureEffects &&
      !hasCursorGlow &&
      longPressIntensity <= 0.005) ||
    w <= 0 ||
    h <= 0
  ) {
    return;
  }

  const stops = getPaletteStops(config.palette, config.singleColor);
  const brightness = clampBrightnessPercent(config.brightnessPercent) / 100;
  const speedMult = computeSpeedMultiplier(config.speedPercent);
  const spreadRatio = clampWaveRadiusPercent(config.waveRadiusPercent) / 100;
  const topR = Math.min(topCornerRadiusPx, w * 0.45, h * 0.45);
  const bottomR = 14;

  ctx.save();
  ctx.beginPath();
  ctx.moveTo(0, topR);
  ctx.quadraticCurveTo(0, 0, topR, 0);
  ctx.lineTo(w - topR, 0);
  ctx.quadraticCurveTo(w, 0, w, topR);
  ctx.lineTo(w, h - bottomR);
  ctx.quadraticCurveTo(w, h, w - bottomR, h);
  ctx.lineTo(bottomR, h);
  ctx.quadraticCurveTo(0, h, 0, h - bottomR);
  ctx.closePath();
  ctx.clip();

  if (config.enabled && config.oledBacking) {
    const oledAlpha = 0.22 * (0.55 + 0.45 * brightness);
    ctx.fillStyle = `rgba(5, 7, 11, ${oledAlpha.toFixed(3)})`;
    ctx.fillRect(0, 0, w, h);
  }

  const buildRepeatingGradient = (
    x0: number,
    y0: number,
    x1: number,
    y1: number,
    offsetFrac: number,
    alpha: number
  ) => {
    const grad = ctx.createLinearGradient(x0, y0, x1, y1);
    for (let i = 0; i <= 5; i++) {
      const sampleT = (i / 5 + offsetFrac) % 1;
      grad.addColorStop(i / 5, hexWithAlpha(interpolatePaletteColor(stops, sampleT), alpha));
    }
    return grad;
  };

  if (config.enabled) {
    // Ambient Layer
    if (config.mode === "neo_wave") {
      ctx.fillStyle = buildRepeatingGradient(0, 0, w, 0, phase, 0.16 * brightness);
      ctx.fillRect(0, 0, w, h);
      ctx.strokeStyle = buildRepeatingGradient(0, 0, w, h, phase, 0.68 * brightness);
      ctx.lineWidth = 3.2;
      ctx.stroke();
    } else if (config.mode === "diagonal_spectrum") {
      ctx.fillStyle = buildRepeatingGradient(0, 0, w, h, phase, 0.21 * brightness);
      ctx.fillRect(0, 0, w, h);
      ctx.strokeStyle = buildRepeatingGradient(0, 0, w, h, phase + 0.25, 0.62 * brightness);
      ctx.lineWidth = 2.8;
      ctx.stroke();
    } else if (config.mode === "breathing") {
      const breath = 0.5 - 0.5 * Math.cos(phase * Math.PI * 2);
      const col = interpolatePaletteColor(stops, phase);
      ctx.fillStyle = hexWithAlpha(col, (0.06 + 0.17 * breath) * brightness);
      ctx.fillRect(0, 0, w, h);
      ctx.strokeStyle = hexWithAlpha(col, (0.35 + 0.52 * breath) * brightness);
      ctx.lineWidth = 2.2 + 1.8 * breath;
      ctx.stroke();
    } else if (config.mode === "edge_neon_glow") {
      ctx.strokeStyle = buildRepeatingGradient(0, 0, w, h, phase, 0.28 * brightness);
      ctx.lineWidth = 8;
      ctx.stroke();
      ctx.strokeStyle = buildRepeatingGradient(0, 0, w, h, phase + 0.12, 0.85 * brightness);
      ctx.lineWidth = 2.8;
      ctx.stroke();
    } else if (config.mode === "tap_wave") {
      ctx.strokeStyle = hexWithAlpha(stops[0], 0.28 * brightness);
      ctx.lineWidth = 2;
      ctx.stroke();
    } else {
      // static_neo
      ctx.fillStyle = buildRepeatingGradient(0, 0, w, 0, 0, 0.13 * brightness);
      ctx.fillRect(0, 0, w, h);
      ctx.strokeStyle = buildRepeatingGradient(0, 0, w, 0, 0, 0.72 * brightness);
      ctx.lineWidth = 3;
      ctx.stroke();
    }

    // Reactive Tap Animations
    if (config.tapEffect !== "off") {
      const durationMs = computeTapDurationMs(config.speedPercent);
      const maxRadius = Math.hypot(w, h) * 0.42 * spreadRatio;

      for (let i = 0; i < tapBuffer.events.length; i++) {
        const tap = tapBuffer.events[i];
        if (!tap.active) continue;
        const elapsed = nowMs - tap.startMs;
        if (elapsed < 0 || elapsed >= durationMs) {
          tap.active = false;
          continue;
        }
        const progress = elapsed / durationMs;
        const easeOut = 1 - (1 - progress) * (1 - progress);
        const fade = (1 - progress) * (1 - progress);
        const color = interpolatePaletteColor(
          stops,
          (phase + i * 0.17 + progress * 0.25 * speedMult) % 1
        );

        const doBurst =
          config.tapEffect === "neon_burst" ||
          config.tapEffect === "wave_and_burst";
        const doWave =
          config.tapEffect === "radial_wave" ||
          config.tapEffect === "wave_and_burst";
        const doCross = config.tapEffect === "row_col_cross";

        if (doBurst) {
          const hw = Math.max(14, tap.width * 0.56);
          const hh = Math.max(14, tap.height * 0.56);
          const x = tap.cx - hw;
          const y = tap.cy - hh;
          const r = 10;
          ctx.beginPath();
          ctx.roundRect(x, y, hw * 2, hh * 2, r);
          ctx.fillStyle = hexWithAlpha(color, 0.52 * fade * brightness);
          ctx.fill();
          ctx.strokeStyle = hexWithAlpha(color, 0.9 * fade * brightness);
          ctx.lineWidth = 2.4;
          ctx.stroke();
        }

        if (doWave) {
          const startR = Math.max(10, Math.min(tap.width, tap.height) * 0.35);
          const radius = startR + maxRadius * easeOut;

          ctx.beginPath();
          ctx.arc(tap.cx, tap.cy, radius * 0.78, 0, Math.PI * 2);
          ctx.fillStyle = hexWithAlpha(color, 0.15 * fade * brightness);
          ctx.fill();

          ctx.beginPath();
          ctx.arc(tap.cx, tap.cy, radius, 0, Math.PI * 2);
          ctx.strokeStyle = hexWithAlpha(color, 0.24 * fade * brightness);
          ctx.lineWidth = 10 * (1 - progress * 0.5);
          ctx.stroke();

          ctx.beginPath();
          ctx.arc(tap.cx, tap.cy, radius, 0, Math.PI * 2);
          ctx.strokeStyle = hexWithAlpha(color, 0.85 * fade * brightness);
          ctx.lineWidth = 2.5;
          ctx.stroke();

          if (progress > 0.14) {
            const innerP = (progress - 0.14) / 0.86;
            const innerR = startR + maxRadius * 0.58 * innerP;
            ctx.beginPath();
            ctx.arc(tap.cx, tap.cy, innerR, 0, Math.PI * 2);
            ctx.strokeStyle = hexWithAlpha(color, 0.5 * (1 - innerP) * brightness);
            ctx.lineWidth = 1.6;
            ctx.stroke();
          }
        }

        if (doCross) {
          const rowHalf = Math.max(10, tap.height * 0.44);
          const colHalf = Math.max(10, tap.width * 0.44);
          const hExt = w * (0.25 + 0.85 * easeOut) * spreadRatio;
          const vExt = h * (0.25 + 0.85 * easeOut) * spreadRatio;

          ctx.fillStyle = hexWithAlpha(color, 0.46 * fade * brightness);
          ctx.beginPath();
          ctx.roundRect(tap.cx - hExt, tap.cy - rowHalf, hExt * 2, rowHalf * 2, 6);
          ctx.fill();

          ctx.beginPath();
          ctx.roundRect(tap.cx - colHalf, tap.cy - vExt, colHalf * 2, vExt * 2, 6);
          ctx.fill();

          ctx.beginPath();
          ctx.arc(
            tap.cx,
            tap.cy,
            Math.max(14, tap.height * 0.55) + 18 * easeOut,
            0,
            Math.PI * 2
          );
          ctx.strokeStyle = hexWithAlpha(color, 0.84 * fade * brightness);
          ctx.lineWidth = 2.2;
          ctx.stroke();
        }
      }
    }

    // Synchronized 2.5px Top Rounded Contour LED Bar
    const contourOffset =
      config.mode === "static_neo" || config.mode === "tap_wave" ? 0 : phase;
    ctx.beginPath();
    ctx.moveTo(1.5, topR);
    ctx.quadraticCurveTo(1.5, 1.5, topR, 1.5);
    ctx.lineTo(w - topR, 1.5);
    ctx.quadraticCurveTo(w - 1.5, 1.5, w - 1.5, topR);
    ctx.strokeStyle = buildRepeatingGradient(0, 0, w, 0, contourOffset, 0.88 * brightness);
    ctx.lineWidth = 2.6;
    ctx.lineCap = "round";
    ctx.stroke();
  }

  // Smooth Neo RGB / Accent Swipe Trail Ribbon
  if (hasActiveSwipe && swipeBuffer) {
    const swipeDurationMs = computeSwipeTrailDurationMs(config.speedPercent);
    const effectiveBrightness = config.enabled ? brightness : 0.85;
    const cap = swipeBuffer.points.length;
    const cursor = swipeBuffer.getCursor();

    let prevPrev: NeoSwipePoint | null = null;
    let prev: NeoSwipePoint | null = null;
    let lastX = 0;
    let lastY = 0;
    let headColor = config.enabled ? stops[0] : fallbackAccentHex;
    let headLife = 0;
    let hasHead = false;

    ctx.lineCap = "round";
    ctx.lineJoin = "round";

    for (let step = 0; step < cap; step++) {
      const curr = swipeBuffer.points[(cursor + step) % cap];
      if (!curr.active) continue;
      const elapsed = Math.max(0, nowMs - curr.timeMs);
      if (elapsed >= swipeDurationMs) {
        curr.active = false;
        continue;
      }
      if (!prev || prev.strokeId !== curr.strokeId) {
        prevPrev = null;
        prev = curr;
        continue;
      }

      const life = 1 - elapsed / swipeDurationMs;
      const fade = life * life;
      const taper = 0.22 + 0.78 * life;
      const color = config.enabled
        ? interpolatePaletteColor(stops, (phase + (step / cap) * 0.65) % 1)
        : fallbackAccentHex;
      const coreColor = blendHexColors(color, "#FFFFFF", 0.45 * life);

      ctx.beginPath();
      if (prevPrev && prevPrev.strokeId === curr.strokeId) {
        const mid1X = (prevPrev.x + prev.x) * 0.5;
        const mid1Y = (prevPrev.y + prev.y) * 0.5;
        const mid2X = (prev.x + curr.x) * 0.5;
        const mid2Y = (prev.y + curr.y) * 0.5;
        ctx.moveTo(mid1X, mid1Y);
        ctx.quadraticCurveTo(prev.x, prev.y, mid2X, mid2Y);
      } else {
        ctx.moveTo(prev.x, prev.y);
        ctx.lineTo(curr.x, curr.y);
      }

      ctx.strokeStyle = hexWithAlpha(color, 0.17 * fade * effectiveBrightness);
      ctx.lineWidth = 14 * taper;
      ctx.stroke();

      ctx.strokeStyle = hexWithAlpha(color, 0.53 * fade * effectiveBrightness);
      ctx.lineWidth = 7 * taper;
      ctx.stroke();

      ctx.strokeStyle = hexWithAlpha(coreColor, 0.92 * fade * effectiveBrightness);
      ctx.lineWidth = 3 * taper;
      ctx.stroke();

      lastX = curr.x;
      lastY = curr.y;
      headColor = coreColor;
      headLife = fade;
      hasHead = true;

      prevPrev = prev;
      prev = curr;
    }

    if (hasHead && headLife > 0.1) {
      ctx.beginPath();
      ctx.arc(lastX, lastY, 4.2 * (0.5 + 0.5 * headLife), 0, Math.PI * 2);
      ctx.fillStyle = hexWithAlpha(headColor, 0.75 * headLife * effectiveBrightness);
      ctx.fill();
    }
  }

  // Long-Press Full-System RGB LED Overdrive (>= 280ms stationary hold)
  if (longPressIntensity > 0.005 && longPressState) {
    const effB = config.enabled ? brightness : 0.92;
    ctx.fillStyle = buildRepeatingGradient(0, 0, w, h, phase, 0.28 * longPressIntensity * effB);
    ctx.fillRect(0, 0, w, h);

    ctx.strokeStyle = buildRepeatingGradient(0, 0, w, h, phase + 0.2, 0.95 * longPressIntensity * effB);
    ctx.lineWidth = 4.5 + 3.5 * longPressIntensity;
    ctx.stroke();

    const pulse = ((Math.max(0, nowMs - longPressState.startedAtMs) % 720) / 720);
    const maxR = Math.hypot(w, h) * 0.85;
    const pulseColor = interpolatePaletteColor(stops, (phase + pulse) % 1);
    ctx.beginPath();
    ctx.arc(longPressState.anchorX, longPressState.anchorY, Math.max(14, maxR * pulse), 0, Math.PI * 2);
    ctx.strokeStyle = hexWithAlpha(pulseColor, 0.72 * (1 - pulse) * longPressIntensity * effB);
    ctx.lineWidth = 3;
    ctx.stroke();
  }

  // Dedicated Gesture Effects (Swipe Up Lift Arc, Swipe Delete Wave, Select All Sweep)
  if (hasGestureEffects && gestureEffects) {
    const effDuration = computeGestureEffectDurationMs(config.speedPercent);
    const effB = config.enabled ? brightness : 0.88;
    for (let i = 0; i < gestureEffects.effects.length; i++) {
      const fx = gestureEffects.effects[i];
      if (!fx.active) continue;
      const elapsed = Math.max(0, nowMs - fx.startMs);
      if (elapsed >= effDuration) {
        fx.active = false;
        continue;
      }
      const p = elapsed / effDuration;
      const fade = (1 - p) * (1 - p);
      const ease = 1 - (1 - p) * (1 - p);
      const col = config.enabled
        ? interpolatePaletteColor(stops, (phase + i * 0.2) % 1)
        : fallbackAccentHex;

      if (fx.type === "swipe_up_lift") {
        const cx = fx.x + (fx.targetX - fx.x) * ease;
        const cy = fx.y + (fx.targetY - fx.y) * ease;
        ctx.beginPath();
        ctx.moveTo(fx.x, fx.y);
        ctx.quadraticCurveTo((fx.x + cx) * 0.5, Math.min(fx.y, cy) - 18, cx, cy);
        ctx.strokeStyle = hexWithAlpha(col, 0.68 * fade * effB);
        ctx.lineWidth = 6 * (1 - p * 0.4);
        ctx.stroke();

        ctx.beginPath();
        ctx.arc(cx, cy, 5.5 * (1 - p * 0.3), 0, Math.PI * 2);
        ctx.fillStyle = hexWithAlpha("#FFFFFF", 0.86 * fade * effB);
        ctx.fill();
      } else if (fx.type === "delete_wave") {
        const curX = fx.x + (fx.targetX - fx.x) * ease;
        const x0 = Math.min(fx.x, curX) - 24;
        const x1 = Math.max(fx.x, curX) + 12;
        ctx.beginPath();
        ctx.roundRect(x0, fx.y - 22, x1 - x0, 44, 12);
        ctx.fillStyle = hexWithAlpha("#FF4D6D", 0.52 * fade * effB);
        ctx.fill();
      } else if (fx.type === "select_all_sweep") {
        const sweepW = Math.max(48, w * 0.28);
        const sweepX = -sweepW + (w + sweepW * 2) * ease;
        ctx.beginPath();
        ctx.roundRect(sweepX, 0, sweepW, h, 14);
        ctx.fillStyle = hexWithAlpha(col, 0.34 * fade * effB);
        ctx.fill();
      }
    }
  }

  // Spacebar Cursor Control Directional Glow Pill
  if (hasCursorGlow && cursorGlow) {
    const effB = config.enabled ? brightness : 0.90;
    const col = config.enabled ? stops[0] : fallbackAccentHex;
    const pillW = Math.min(w * 0.48, 170);
    const cx = Math.max(pillW * 0.5, Math.min(w - pillW * 0.5, cursorGlow.x));
    const cy = cursorGlow.y > 0 ? cursorGlow.y : h * 0.88;
    ctx.beginPath();
    ctx.roundRect(cx - pillW * 0.5, cy - 13, pillW, 26, 13);
    ctx.fillStyle = hexWithAlpha(col, 0.48 * effB);
    ctx.fill();

    ctx.beginPath();
    ctx.arc(cx + cursorGlow.direction * 16, cy, 4.5, 0, Math.PI * 2);
    ctx.fillStyle = hexWithAlpha("#FFFFFF", 0.85 * effB);
    ctx.fill();
  }

  ctx.restore();
}
