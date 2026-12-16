import test from "node:test";
import assert from "node:assert/strict";
import {
  DEFAULT_NEO_RGB_CONFIG,
  MAX_NEO_TAP_EVENTS,
  TapWaveRingBuffer,
  clampBrightnessPercent,
  clampSpeedPercent,
  clampWaveRadiusPercent,
  computeSpeedMultiplier,
  computeTapDurationMs,
  formatSpeedMultiplier,
  getPaletteStops,
  interpolatePaletteColor,
  shouldPauseLoop,
} from "./neoRgbEngine";

test("clamps and snaps Neo RGB speed, brightness, and spread sliders", () => {
  assert.equal(clampSpeedPercent(-20), 25);
  assert.equal(clampSpeedPercent(102), 100);
  assert.equal(clampSpeedPercent(350), 300);

  assert.equal(clampBrightnessPercent(0), 20);
  assert.equal(clampBrightnessPercent(120), 100);

  assert.equal(clampWaveRadiusPercent(10), 30);
  assert.equal(clampWaveRadiusPercent(140), 100);
});

test("speed multiplier scales tap duration inversely and formats cleanly", () => {
  assert.equal(computeSpeedMultiplier(25), 0.25);
  assert.equal(computeSpeedMultiplier(100), 1);
  assert.equal(computeSpeedMultiplier(300), 3);

  assert.equal(formatSpeedMultiplier(100), "1.00x");
  assert.equal(formatSpeedMultiplier(250), "2.50x");

  assert.ok(computeTapDurationMs(200) < computeTapDurationMs(100));
  assert.ok(computeTapDurationMs(50) > computeTapDurationMs(100));
});

test("TapWaveRingBuffer bounds active capacity to 16 and expires stale taps", () => {
  const buf = new TapWaveRingBuffer();
  for (let i = 0; i < 25; i++) {
    buf.push(i * 12, 60, 32, 36, 1000 + i);
  }
  assert.equal(buf.countActive(1040, 100), MAX_NEO_TAP_EVENTS);
  assert.equal(buf.countActive(5000, 100), 0);
});

test("palette stops and interpolation yield valid 6-digit hex colors", () => {
  const cyber = getPaletteStops("cyber_neo", "#00E5FF");
  assert.equal(cyber.length, 5);
  const single = getPaletteStops("single_neon", "#FF00CC");
  assert.equal(single[0], "#FF00CC");

  const interpolated = interpolatePaletteColor(cyber, 0.42);
  assert.match(interpolated, /^#[0-9A-F]{6}$/);
});

test("shouldPauseLoop freezes when disabled, static mode, or Battery Saver is simulated", () => {
  assert.equal(shouldPauseLoop(DEFAULT_NEO_RGB_CONFIG), true);
  assert.equal(
    shouldPauseLoop({ ...DEFAULT_NEO_RGB_CONFIG, enabled: true, mode: "neo_wave" }),
    false
  );
  assert.equal(
    shouldPauseLoop({
      ...DEFAULT_NEO_RGB_CONFIG,
      enabled: true,
      mode: "static_neo",
    }),
    true
  );
  assert.equal(
    shouldPauseLoop({
      ...DEFAULT_NEO_RGB_CONFIG,
      enabled: true,
      batterySaverPause: true,
      simulateBatterySaver: true,
    }),
    true
  );
});
