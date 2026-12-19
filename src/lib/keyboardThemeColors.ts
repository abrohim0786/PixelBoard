/**
 * TypeScript port of PixelBoard's KeyboardThemeColors.java
 * Extracts/derives elevated surfaces, menu card surfaces, and WCAG-compliant
 * contrasting ink colors from the active keyboard theme palette.
 */

const MIN_ICON_CONTRAST = 2.4;

function clampChannel(value: number): number {
  return Math.max(0, Math.min(255, Math.round(value)));
}

export function hexToRgb(hex: string): { r: number; g: number; b: number } {
  const clean = hex.replace("#", "").trim();
  const full =
    clean.length === 3
      ? clean
          .split("")
          .map((c) => c + c)
          .join("")
      : clean.slice(0, 6);
  const num = Number.parseInt(full, 16);
  if (Number.isNaN(num)) {
    return { r: 26, g: 115, b: 232 };
  }
  return {
    r: (num >> 16) & 0xff,
    g: (num >> 8) & 0xff,
    b: num & 0xff,
  };
}

export function rgbToHex(r: number, g: number, b: number): string {
  return (
    "#" +
    [clampChannel(r), clampChannel(g), clampChannel(b)]
      .map((c) => c.toString(16).padStart(2, "0"))
      .join("")
      .toUpperCase()
  );
}

function linearize(channel: number): number {
  return channel <= 0.03928
    ? channel / 12.92
    : Math.pow((channel + 0.055) / 1.055, 2.4);
}

export function relativeLuminance(hex: string): number {
  const { r, g, b } = hexToRgb(hex);
  return (
    0.2126 * linearize(r / 255) +
    0.7152 * linearize(g / 255) +
    0.0722 * linearize(b / 255)
  );
}

export function isDarkColor(hex: string): boolean {
  return relativeLuminance(hex) < 0.4;
}

export function contrastRatio(hexA: string, hexB: string): number {
  const lumA = relativeLuminance(hexA);
  const lumB = relativeLuminance(hexB);
  const lighter = Math.max(lumA, lumB);
  const darker = Math.min(lumA, lumB);
  return (lighter + 0.05) / (darker + 0.05);
}

export function blendColors(fromHex: string, toHex: string, ratio: number): string {
  const t = Math.max(0, Math.min(1, ratio));
  const inv = 1 - t;
  const from = hexToRgb(fromHex);
  const to = hexToRgb(toHex);
  return rgbToHex(
    from.r * inv + to.r * t,
    from.g * inv + to.g * t,
    from.b * inv + to.b * t
  );
}

export function deriveSurfaceColor(
  keyboardBg: string,
  accentOrIconColor: string,
  ratio: number
): string {
  const fg =
    accentOrIconColor || (isDarkColor(keyboardBg) ? "#FFFFFF" : "#1F1F1F");
  return blendColors(keyboardBg, fg, ratio);
}

export function deriveMenuCardColor(
  keyboardBg: string,
  iconColor: string
): string {
  if (!isDarkColor(keyboardBg)) {
    return blendColors(keyboardBg, "#FFFFFF", 0.6);
  }
  return deriveSurfaceColor(keyboardBg, iconColor, 0.1);
}

export function ensureContrastingIcon(
  fillColor: string,
  candidateIcon: string
): string {
  if (candidateIcon && contrastRatio(fillColor, candidateIcon) >= MIN_ICON_CONTRAST) {
    return candidateIcon;
  }
  const darkInk = "#1F1F1F";
  const lightInk = "#FFFFFF";
  return contrastRatio(fillColor, darkInk) >= contrastRatio(fillColor, lightInk)
    ? darkInk
    : lightInk;
}

export interface KeyboardThemePreset {
  id: string;
  name: string;
  keyboardBg: string;
  keyFill: string;
  accent: string;
  sunburstBg: string;
}

export const KEYBOARD_THEME_PRESETS: KeyboardThemePreset[] = [
  {
    id: "pixel-ice",
    name: "Pixel Dynamic Light",
    keyboardBg: "#EDF2FA",
    keyFill: "#FFFFFF",
    accent: "#1A73E8",
    sunburstBg: "#D3E3FD",
  },
  {
    id: "pixel-night",
    name: "Material You Dark",
    keyboardBg: "#12151C",
    keyFill: "#252B36",
    accent: "#8AB4F8",
    sunburstBg: "#2B3A55",
  },
  {
    id: "sage-expressive",
    name: "Botanical Sage",
    keyboardBg: "#18241E",
    keyFill: "#27372F",
    accent: "#8CE0B0",
    sunburstBg: "#264635",
  },
  {
    id: "terracotta-warm",
    name: "Warm Sand",
    keyboardBg: "#F7ECE6",
    keyFill: "#FFFDFB",
    accent: "#B8532F",
    sunburstBg: "#F2D5C7",
  },
  {
    id: "amoled-ink",
    name: "AMOLED Ink",
    keyboardBg: "#050608",
    keyFill: "#171A21",
    accent: "#A8C7FA",
    sunburstBg: "#1D2C44",
  },
];
