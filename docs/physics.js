/* Exact port of WheelTheme.kt, WheelSegment.kt, WheelPhysics.kt, and label helpers */
(function (global) {
  "use strict";

  const SEGMENT_COUNT = 8;
  const DEGREES_PER_SEGMENT = 360 / SEGMENT_COUNT; // 45
  const HALF_SEGMENT = DEGREES_PER_SEGMENT / 2; // 22.5
  const MAX_INNER_OFFSET = 15; // keeps >= 7.5° away from any spoke line

  const DEFAULT_LABELS = [
    "SLAPPING",
    "SPANK",
    "KISS",
    "BLINDFOLDED",
    "BITING",
    "TWISTING",
    "SQUEEZING",
    "SCRATCHING",
  ];

  const WHEEL_THEMES = [
    {
      id: "tarot_classic",
      displayName: "Tarot Klassik",
      bgSrc: "./assets/wheel_card_bg.jpg",
      discSrc: "./assets/wheel_disc.png",
      pointerSrc: "./assets/wheel_pointer.png",
      sourceWidth: 1512,
      sourceHeight: 2688,
      centerXNorm: 0.499636,
      centerYNorm: 0.511097,
      discDiameterNorm: 0.804233,
      discScaleY: 1.019753,
      pointerLeftNorm: 0.460317,
      pointerTopNorm: 0.209821,
      pointerWidthNorm: 0.079365,
      pointerHeightNorm: 0.088914,
      pointerPivotXNorm: 0.495417,
      pointerPivotYNorm: 0.267782,
      textInnerRadiusFraction: 0.26,
      textOuterRadiusFraction: 0.90,
      evenWedgeTextColor: "#1C1A17",
      oddWedgeTextColor: "#F4EDDC",
      screenBgColor: "#F4EDDC",
      isDarkTheme: false,
      surfaceColor: "#F4EDDC",
      surfaceRgb: "244, 237, 220",
      borderColor: "#1C1A17",
      borderRgb: "28, 26, 23",
      accentColor: "#D9A738",
      textColor: "#1C1A17",
      textRgb: "28, 26, 23",
      primaryButtonColor: "#C83E2B",
      primaryButtonTextColor: "#F4EDDC",
      secondaryButtonColor: "#1C1A17",
    },
    {
      id: "tarot_dark_gold",
      displayName: "Tarot Nachtgold",
      bgSrc: "./assets/wheel_dark_bg.jpg",
      discSrc: "./assets/wheel_dark_disc.png",
      pointerSrc: "./assets/wheel_dark_pointer.png",
      sourceWidth: 1512,
      sourceHeight: 2688,
      centerXNorm: 0.499669,
      centerYNorm: 0.510603,
      discDiameterNorm: 0.802910,
      discScaleY: 1.015651,
      pointerLeftNorm: 0.459656,
      pointerTopNorm: 0.209821,
      pointerWidthNorm: 0.080688,
      pointerHeightNorm: 0.090030,
      pointerPivotXNorm: 0.495902,
      pointerPivotYNorm: 0.264463,
      textInnerRadiusFraction: 0.27,
      textOuterRadiusFraction: 0.81,
      evenWedgeTextColor: "#D8BE86",
      oddWedgeTextColor: "#D8BE86",
      screenBgColor: "#331F2B",
      isDarkTheme: true,
      surfaceColor: "#2B1924",
      surfaceRgb: "43, 25, 36",
      borderColor: "#D8BE86",
      borderRgb: "216, 190, 134",
      accentColor: "#D8BE86",
      textColor: "#F0DFB8",
      textRgb: "240, 223, 184",
      primaryButtonColor: "#D8BE86",
      primaryButtonTextColor: "#24141E",
      secondaryButtonColor: "#4A2E3E",
    },
    {
      id: "matchbook",
      displayName: "Streichholzschachtel",
      bgSrc: "./assets/wheel_matchbook_bg.jpg",
      discSrc: "./assets/wheel_matchbook_disc.png",
      pointerSrc: "./assets/wheel_matchbook_pointer.png",
      sourceWidth: 1512,
      sourceHeight: 2688,
      centerXNorm: 0.502139,
      centerYNorm: 0.472718,
      discDiameterNorm: 0.722647,
      discScaleY: 1.000000,
      pointerLeftNorm: 0.458333,
      pointerTopNorm: 0.231771,
      pointerWidthNorm: 0.093254,
      pointerHeightNorm: 0.077009,
      pointerPivotXNorm: 0.469745,
      pointerPivotYNorm: 0.220000,
      textInnerRadiusFraction: 0.28,
      textOuterRadiusFraction: 0.88,
      evenWedgeTextColor: "#EAD6AC",
      oddWedgeTextColor: "#EAD6AC",
      screenBgColor: "#E7D2A5",
      isDarkTheme: false,
      surfaceColor: "#EAD6AC",
      surfaceRgb: "234, 214, 172",
      borderColor: "#262019",
      borderRgb: "38, 32, 25",
      accentColor: "#A6342A",
      textColor: "#262019",
      textRgb: "38, 32, 25",
      primaryButtonColor: "#A6342A",
      primaryButtonTextColor: "#F3E4C2",
      secondaryButtonColor: "#262019",
    },
  ];

  function themeFromId(id) {
    return WHEEL_THEMES.find((t) => t.id === id) || WHEEL_THEMES[0];
  }

  function themeIndex(theme) {
    const idx = WHEEL_THEMES.findIndex((t) => t.id === theme.id);
    return idx >= 0 ? idx : 0;
  }

  function nextTheme(theme) {
    return WHEEL_THEMES[(themeIndex(theme) + 1) % WHEEL_THEMES.length];
  }

  function previousTheme(theme) {
    return WHEEL_THEMES[(themeIndex(theme) - 1 + WHEEL_THEMES.length) % WHEEL_THEMES.length];
  }

  function normalizeDegrees(deg) {
    const m = deg % 360;
    return m < 0 ? m + 360 : m;
  }

  function clamp(val, min, max) {
    return Math.min(max, Math.max(min, val));
  }

  function segmentAtRotation(rotationDegrees) {
    const theta = normalizeDegrees(-rotationDegrees);
    const shifted = normalizeDegrees(theta + HALF_SEGMENT);
    return clamp(Math.floor(shifted / DEGREES_PER_SEGMENT), 0, SEGMENT_COUNT - 1);
  }

  function spokeSectorIndex(rotationDegrees) {
    return Math.floor((rotationDegrees + HALF_SEGMENT) / DEGREES_PER_SEGMENT);
  }

  function defaultCryptoRandomFloat() {
    if (global.crypto && typeof global.crypto.getRandomValues === "function") {
      const buf = new Uint32Array(1);
      global.crypto.getRandomValues(buf);
      return buf[0] / 4294967296;
    }
    return Math.random();
  }

  function defaultCryptoRandomInt(maxExclusive) {
    if (global.crypto && typeof global.crypto.getRandomValues === "function") {
      // Rejection sampling avoids modulo bias
      const limit = Math.floor(4294967296 / maxExclusive) * maxExclusive;
      const buf = new Uint32Array(1);
      let x;
      do {
        global.crypto.getRandomValues(buf);
        x = buf[0];
      } while (x >= limit);
      return x % maxExclusive;
    }
    return Math.floor(Math.random() * maxExclusive);
  }

  function computeRandomSpinTarget(currentAngle, direction, speedFactor, rng) {
    const dir = direction >= 0 ? 1 : -1;
    const clampedSpeed = clamp(speedFactor, 0, 1);

    const targetSegmentIndex = rng
      ? clamp(Math.floor(rng() * SEGMENT_COUNT), 0, SEGMENT_COUNT - 1)
      : defaultCryptoRandomInt(SEGMENT_COUNT);
    const offsetUnit = rng ? rng() : defaultCryptoRandomFloat();
    const innerOffset = (offsetUnit * 2 - 1) * MAX_INNER_OFFSET;

    const desiredTheta = targetSegmentIndex * DEGREES_PER_SEGMENT + innerOffset;
    const desiredMod = normalizeDegrees(-desiredTheta);
    const currentMod = normalizeDegrees(currentAngle);

    const deltaToMod = dir > 0
      ? normalizeDegrees(desiredMod - currentMod)
      : -normalizeDegrees(currentMod - desiredMod);

    const extraTurns = 5 + Math.floor(clampedSpeed * 4); // 5..9 full rotations
    const targetAngle = currentAngle + dir * (extraTurns * 360) + deltaToMod;
    const durationMillis = clamp(4200 + Math.floor(clampedSpeed * 1400), 4200, 5600);

    return {
      targetSegmentIndex,
      targetAngle,
      durationMillis,
      direction: dir,
    };
  }

  function quarticEaseOut(t) {
    const clamped = clamp(t, 0, 1);
    return 1 - Math.pow(1 - clamped, 4);
  }

  function computeAngularDelta(cx, cy, prevX, prevY, currX, currY) {
    const prevAngle = Math.atan2(prevY - cy, prevX - cx);
    const currAngle = Math.atan2(currY - cy, currX - cx);
    let delta = ((currAngle - prevAngle) * 180) / Math.PI;
    while (delta > 180) delta -= 360;
    while (delta < -180) delta += 360;
    return delta;
  }

  function segmentIndexAtPoint(
    tapX,
    tapY,
    cx,
    cy,
    discRadius,
    discScaleY,
    rotationDegrees,
    innerDeadzoneFraction = 0.20
  ) {
    if (discRadius <= 0 || discScaleY <= 0) return null;
    const dx = tapX - cx;
    const dy = (tapY - cy) / discScaleY;
    const dist = Math.hypot(dx, dy);
    if (dist < discRadius * innerDeadzoneFraction || dist > discRadius) return null;

    const tapAngleFromTop = normalizeDegrees((Math.atan2(dx, -dy) * 180) / Math.PI);
    const wheelLocalAngle = normalizeDegrees(tapAngleFromTop - rotationDegrees);
    const shifted = normalizeDegrees(wheelLocalAngle + HALF_SEGMENT);
    return clamp(Math.floor(shifted / DEGREES_PER_SEGMENT), 0, SEGMENT_COUNT - 1);
  }

  function computeCardGeometry(theme, maxW, maxH) {
    const aspect = theme.sourceWidth / theme.sourceHeight;
    let cardW;
    let cardH;
    if (maxW / maxH > aspect) {
      cardH = maxH;
      cardW = maxH * aspect;
    } else {
      cardW = maxW;
      cardH = maxW / aspect;
    }
    const offsetX = (maxW - cardW) / 2;
    const offsetY = (maxH - cardH) / 2;
    return {
      cardW,
      cardH,
      offsetX,
      offsetY,
      centerX: offsetX + cardW * theme.centerXNorm,
      centerY: offsetY + cardH * theme.centerYNorm,
      discSize: cardW * theme.discDiameterNorm,
      ptrLeft: offsetX + cardW * theme.pointerLeftNorm,
      ptrTop: offsetY + cardH * theme.pointerTopNorm,
      ptrWidth: cardW * theme.pointerWidthNorm,
      ptrHeight: cardH * theme.pointerHeightNorm,
    };
  }

  function splitLabelForResult(rawLabel) {
    const lines = String(rawLabel || "")
      .split(/\r?\n/)
      .map((line) => line.trim())
      .filter((line) => line.length > 0);
    if (lines.length === 0) return { title: "", subtitle: null };
    const last = lines[lines.length - 1];
    if (lines.length >= 2 && last.startsWith("(") && last.endsWith(")")) {
      return { title: lines.slice(0, -1).join(" "), subtitle: last };
    }
    return { title: lines.join("\n"), subtitle: null };
  }

  function wrapWordsBalanced(text, maxLines = 3) {
    const words = text.split(/\s+/).filter((w) => w.length > 0);
    if (words.length <= 1) return [text];

    const targetLines = text.length > 26 && maxLines >= 3 && words.length >= 3 ? 3 : 2;
    const targetLen = text.length / targetLines;
    const result = [];
    let current = "";

    for (const word of words) {
      if (current.length === 0) {
        current = word;
      } else if (result.length < targetLines - 1 && current.length + 1 + word.length > targetLen + 3) {
        result.push(current);
        current = word;
      } else {
        current += " " + word;
      }
    }
    if (current.length > 0) result.push(current);
    return result.slice(0, maxLines);
  }

  function formatLabelLinesForWheel(raw) {
    const explicitLines = String(raw || "")
      .split(/\r?\n/)
      .map((line) => line.trim())
      .filter((line) => line.length > 0);
    if (explicitLines.length === 0) return [];

    const lines = explicitLines.length === 1 && explicitLines[0].length > 13 && explicitLines[0].includes(" ")
      ? wrapWordsBalanced(explicitLines[0], 3)
      : explicitLines.slice(0, 3);

    return lines.map((line) => (line.length > 26 ? line.slice(0, 25).trimEnd() + "…" : line));
  }

  global.WheelPhysics = {
    SEGMENT_COUNT,
    DEGREES_PER_SEGMENT,
    DEFAULT_LABELS,
    WHEEL_THEMES,
    themeFromId,
    themeIndex,
    nextTheme,
    previousTheme,
    normalizeDegrees,
    clamp,
    segmentAtRotation,
    spokeSectorIndex,
    computeRandomSpinTarget,
    quarticEaseOut,
    computeAngularDelta,
    segmentIndexAtPoint,
    computeCardGeometry,
    splitLabelForResult,
    wrapWordsBalanced,
    formatLabelLinesForWheel,
  };
})(window);
