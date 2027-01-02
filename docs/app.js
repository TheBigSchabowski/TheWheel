/* Interactive PWA controller for The Wheel (Glücksrad) */
(function () {
  "use strict";

  const WP = window.WheelPhysics;
  const STORAGE_PREFIX = "gluecksrad_v1_";
  const TRIPLE_TAP_WINDOW_MS = 450;
  const SINGLE_TAP_SPIN_DELAY_MS = 340;
  const MAX_TAP_DURATION_MS = 380;
  const MAX_TAP_DIST_PX = 24;
  const VELOCITY_WINDOW_MS = 100;

  // --- Persistence ---
  function storageGet(key) {
    try {
      return window.localStorage.getItem(STORAGE_PREFIX + key);
    } catch (_err) {
      return null;
    }
  }

  function storageSet(key, value) {
    try {
      window.localStorage.setItem(STORAGE_PREFIX + key, value);
    } catch (_err) {
      // Ignore storage quota or privacy mode errors
    }
  }

  function loadLabels() {
    const raw = storageGet("labels");
    if (raw) {
      try {
        const parsed = JSON.parse(raw);
        if (Array.isArray(parsed) && parsed.length === WP.SEGMENT_COUNT) {
          return parsed.map((item, idx) => {
            const s = typeof item === "string" ? item.trim() : "";
            return s.length > 0 ? s : WP.DEFAULT_LABELS[idx];
          });
        }
      } catch (_err) {
        // Fallback to defaults
      }
    }
    return WP.DEFAULT_LABELS.slice();
  }

  function saveLabels(labels) {
    storageSet("labels", JSON.stringify(labels));
  }

  function loadTheme() {
    return WP.themeFromId(storageGet("themeId"));
  }

  function saveTheme(theme) {
    storageSet("themeId", theme.id);
  }

  function loadSoundEnabled() {
    const raw = storageGet("soundEnabled");
    return raw === null ? true : raw === "true";
  }

  function saveSoundEnabled(enabled) {
    storageSet("soundEnabled", String(enabled));
  }

  function loadShowCaption() {
    const raw = storageGet("showResultCaption");
    return raw === null ? false : raw === "true";
  }

  function saveShowCaption(enabled) {
    storageSet("showResultCaption", String(enabled));
  }

  // --- Web Audio synthesizer (1:1 match to TickSoundPlayer.kt) ---
  class TickSoundPlayer {
    constructor() {
      this.ctx = null;
      this.tickBuffer = null;
      this.winBuffer = null;
      this.sampleRate = 22050;
    }

    unlock() {
      try {
        if (!this.ctx) {
          const AudioCtx = window.AudioContext || window.webkitAudioContext;
          if (!AudioCtx) return;
          this.ctx = new AudioCtx();
          this.tickBuffer = this._createTickBuffer();
          this.winBuffer = this._createWinBuffer();
        }
        if (this.ctx.state === "suspended") {
          this.ctx.resume().catch(() => {});
        }
      } catch (_err) {
        // Audio unavailable
      }
    }

    _createTickBuffer() {
      const durationMs = 14;
      const n = Math.floor((this.sampleRate * durationMs) / 1000);
      const buffer = this.ctx.createBuffer(1, n, this.sampleRate);
      const data = buffer.getChannelData(0);
      for (let i = 0; i < n; i++) {
        const t = i / this.sampleRate;
        const env = Math.exp(-t * 360.0);
        const s = 0.65 * Math.sin(2.0 * Math.PI * 920.0 * t) + 0.35 * Math.sin(2.0 * Math.PI * 2100.0 * t);
        data[i] = WP.clamp(s * env * (22000.0 / 32768.0), -1, 1);
      }
      return buffer;
    }

    _createWinBuffer() {
      const durationMs = 260;
      const n = Math.floor((this.sampleRate * durationMs) / 1000);
      const buffer = this.ctx.createBuffer(1, n, this.sampleRate);
      const data = buffer.getChannelData(0);
      for (let i = 0; i < n; i++) {
        const t = i / this.sampleRate;
        const note1 = Math.exp(-t * 14.0) * Math.sin(2.0 * Math.PI * 523.25 * t);
        const t2 = t - 0.085;
        const note2 = t2 > 0 ? Math.exp(-t2 * 12.0) * Math.sin(2.0 * Math.PI * 783.99 * t2) : 0.0;
        const s = 0.5 * note1 + 0.6 * note2;
        data[i] = WP.clamp(s * (16000.0 / 32768.0), -1, 1);
      }
      return buffer;
    }

    _play(buffer, volume) {
      if (!this.ctx || !buffer || this.ctx.state !== "running") return;
      try {
        const source = this.ctx.createBufferSource();
        source.buffer = buffer;
        const gain = this.ctx.createGain();
        gain.gain.value = WP.clamp(volume, 0, 1);
        source.connect(gain);
        gain.connect(this.ctx.destination);
        source.start();
      } catch (_err) {
        // Ignore playback errors
      }
    }

    playTick(volume = 0.85) {
      this._play(this.tickBuffer, volume);
    }

    playStop() {
      this._play(this.winBuffer, 0.9);
    }
  }

  // --- DOM references ---
  const el = {
    metaThemeColor: document.getElementById("meta-theme-color"),
    stage: document.getElementById("stage"),
    cardLayer: document.getElementById("card-layer"),
    bgImage: document.getElementById("bg-image"),
    discOuter: document.getElementById("disc-outer"),
    discInner: document.getElementById("disc-inner"),
    discImage: document.getElementById("disc-image"),
    labelsCanvas: document.getElementById("labels-canvas"),
    pointerImage: document.getElementById("pointer-image"),
    initialHint: document.getElementById("initial-hint"),
    resultBanner: document.getElementById("result-banner"),
    resultCard: document.getElementById("result-card"),
    resultTitle: document.getElementById("result-title"),
    resultSubtitle: document.getElementById("result-subtitle"),
    btnSpinAgain: document.getElementById("btn-spin-again"),
    btnResultOk: document.getElementById("btn-result-ok"),
    editTopbar: document.getElementById("edit-topbar"),
    btnPrevTheme: document.getElementById("btn-prev-theme"),
    btnNextTheme: document.getElementById("btn-next-theme"),
    themeName: document.getElementById("theme-name"),
    themeDots: document.getElementById("theme-dots"),
    btnResetAll: document.getElementById("btn-reset-all"),
    btnEditDone: document.getElementById("btn-edit-done"),
    editBottombar: document.getElementById("edit-bottombar"),
    btnToggleSound: document.getElementById("btn-toggle-sound"),
    iconSound: document.getElementById("icon-sound"),
    badgeSound: document.getElementById("badge-sound"),
    btnToggleCaption: document.getElementById("btn-toggle-caption"),
    iconCaption: document.getElementById("icon-caption"),
    badgeCaption: document.getElementById("badge-caption"),
    editDialogBackdrop: document.getElementById("edit-dialog-backdrop"),
    editDialogTitle: document.getElementById("edit-dialog-title"),
    editDialogInput: document.getElementById("edit-dialog-input"),
    btnDialogDefault: document.getElementById("btn-dialog-default"),
    btnDialogCancel: document.getElementById("btn-dialog-cancel"),
    btnDialogSave: document.getElementById("btn-dialog-save"),
    resetDialogBackdrop: document.getElementById("reset-dialog-backdrop"),
    btnResetCancel: document.getElementById("btn-reset-cancel"),
    btnResetConfirm: document.getElementById("btn-reset-confirm"),
  };

  // --- App state ---
  const state = {
    labels: loadLabels(),
    activeTheme: loadTheme(),
    soundEnabled: loadSoundEnabled(),
    showResultCaption: loadShowCaption(),
    isSpinning: false,
    hasSpunOnce: false,
    selectedSegment: null,
    isEditMode: false,
    editingSegmentIndex: null,
    showResetConfirm: false,
    rotation: 0,
    spin: null, // { startAngle, targetAngle, startTime, durationMillis, direction, lastSector, lastAngle }
    pointerDeflection: 0,
    pointerVelocity: 0,
    currentGeom: null,
    themeTransitioning: false,
  };

  const soundPlayer = new TickSoundPlayer();
  let lastFrameTime = 0;
  let rafId = null;

  // --- Gesture tracking state ---
  let activePointerId = null;
  let pointerDownPos = { x: 0, y: 0 };
  let pointerPrevPos = { x: 0, y: 0 };
  let pointerDownTime = 0;
  let totalDragDist = 0;
  let totalDx = 0;
  let totalDy = 0;
  let totalAngularDrag = 0;
  let dragLastSector = 0;
  let wasSpinningOnDown = false;
  let velocitySamples = [];
  let lastTapMs = 0;
  let tapCount = 0;
  let pendingSingleTapTimer = null;

  // --- Preload all theme images so switching is instant ---
  function preloadAssets() {
    for (const theme of WP.WHEEL_THEMES) {
      for (const src of [theme.bgSrc, theme.discSrc, theme.pointerSrc]) {
        const img = new Image();
        img.src = src;
      }
    }
  }

  // --- Styling & Icons ---
  function applyThemeVariables(theme) {
    const root = document.documentElement.style;
    root.setProperty("--bg", theme.screenBgColor);
    root.setProperty("--surface", theme.surfaceColor);
    root.setProperty("--border", theme.borderColor);
    root.setProperty("--accent", theme.accentColor);
    root.setProperty("--text", theme.textColor);
    root.setProperty("--primary-bg", theme.primaryButtonColor);
    root.setProperty("--primary-fg", theme.primaryButtonTextColor);
    root.setProperty("--secondary-bg", theme.secondaryButtonColor);
    root.setProperty("--kicker", theme.isDarkTheme ? theme.accentColor : theme.primaryButtonColor);
    root.setProperty("--surface-alpha", `rgba(${theme.surfaceRgb}, 0.94)`);
    root.setProperty("--surface-alpha-strong", `rgba(${theme.surfaceRgb}, 0.97)`);
    root.setProperty("--surface-alpha-dim", `rgba(${theme.surfaceRgb}, 0.80)`);
    root.setProperty("--border-soft", `rgba(${theme.borderRgb}, 0.50)`);
    root.setProperty("--border-mid", `rgba(${theme.borderRgb}, 0.70)`);
    root.setProperty("--text-soft", `rgba(${theme.textRgb}, 0.72)`);
    root.setProperty("--text-faint", `rgba(${theme.textRgb}, 0.30)`);
    root.setProperty("--badge-off-bg", `rgba(${theme.borderRgb}, 0.16)`);
    if (el.metaThemeColor) {
      el.metaThemeColor.setAttribute("content", theme.screenBgColor);
    }
  }

  function renderSpeakerIcon(enabled, inkColor, muteColor) {
    if (enabled) {
      el.iconSound.innerHTML =
        `<path d="M3.4 8.6H8.2L13.4 4.3V19.7L8.2 15.4H3.4Z" fill="${inkColor}"/>` +
        `<path d="M16.3 8.2Q19.2 12 16.3 15.8" fill="none" stroke="${inkColor}" stroke-width="2.1" stroke-linecap="round"/>` +
        `<path d="M19.2 5.3Q23 12 19.2 18.7" fill="none" stroke="${inkColor}" stroke-width="2.1" stroke-linecap="round"/>`;
    } else {
      el.iconSound.innerHTML =
        `<path d="M3.4 8.6H8.2L13.4 4.3V19.7L8.2 15.4H3.4Z" fill="${inkColor}"/>` +
        `<line x1="16.3" y1="7.7" x2="22.1" y2="16.3" stroke="${muteColor}" stroke-width="2.4" stroke-linecap="round"/>` +
        `<line x1="22.1" y1="7.7" x2="16.3" y2="16.3" stroke="${muteColor}" stroke-width="2.4" stroke-linecap="round"/>`;
    }
  }

  function renderCaptionIcon(enabled, inkColor, muteColor) {
    const slash = enabled
      ? ""
      : `<line x1="3.8" y1="20.2" x2="20.2" y2="3.8" stroke="${muteColor}" stroke-width="2.4" stroke-linecap="round"/>`;
    el.iconCaption.innerHTML =
      `<rect x="2.4" y="4.8" width="19.2" height="14.4" rx="3.3" fill="none" stroke="${inkColor}" stroke-width="2.0" stroke-linejoin="round"/>` +
      `<line x1="6" y1="10.3" x2="18" y2="10.3" stroke="${inkColor}" stroke-width="1.9" stroke-linecap="round"/>` +
      `<line x1="6" y1="14.6" x2="13.9" y2="14.6" stroke="${inkColor}" stroke-width="1.9" stroke-linecap="round"/>` +
      slash;
  }

  function applyGeometry() {
    const theme = state.activeTheme;
    const w = window.innerWidth;
    const h = window.innerHeight;
    const geom = WP.computeCardGeometry(theme, w, h);
    state.currentGeom = geom;

    el.bgImage.src = theme.bgSrc;
    el.bgImage.style.left = `${geom.offsetX}px`;
    el.bgImage.style.top = `${geom.offsetY}px`;
    el.bgImage.style.width = `${geom.cardW}px`;
    el.bgImage.style.height = `${geom.cardH}px`;

    el.discOuter.style.left = `${geom.centerX - geom.discSize / 2}px`;
    el.discOuter.style.top = `${geom.centerY - geom.discSize / 2}px`;
    el.discOuter.style.width = `${geom.discSize}px`;
    el.discOuter.style.height = `${geom.discSize}px`;
    el.discOuter.style.transform = `scaleY(${theme.discScaleY})`;

    el.discImage.src = theme.discSrc;

    el.pointerImage.src = theme.pointerSrc;
    el.pointerImage.style.left = `${geom.ptrLeft}px`;
    el.pointerImage.style.top = `${geom.ptrTop}px`;
    el.pointerImage.style.width = `${geom.ptrWidth}px`;
    el.pointerImage.style.height = `${geom.ptrHeight}px`;
    el.pointerImage.style.transformOrigin = `${theme.pointerPivotXNorm * 100}% ${theme.pointerPivotYNorm * 100}%`;

    updateTransforms();
    renderWheelLabels();
  }

  function updateTransforms() {
    el.discInner.style.transform = `rotate(${state.rotation}deg)`;
    el.pointerImage.style.transform = `rotate(${state.pointerDeflection}deg)`;
  }

  // --- High-DPI canvas label renderer (1:1 to WheelLabelsOverlay) ---
  function renderWheelLabels() {
    const geom = state.currentGeom;
    if (!geom || geom.discSize <= 0) return;

    const theme = state.activeTheme;
    const dpr = Math.min(window.devicePixelRatio || 1, 3);
    const sizeCss = geom.discSize;
    const sizePx = Math.max(1, Math.round(sizeCss * dpr));

    if (el.labelsCanvas.width !== sizePx || el.labelsCanvas.height !== sizePx) {
      el.labelsCanvas.width = sizePx;
      el.labelsCanvas.height = sizePx;
    }

    const ctx = el.labelsCanvas.getContext("2d");
    if (!ctx) return;

    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    ctx.clearRect(0, 0, sizeCss, sizeCss);

    const cx = sizeCss / 2;
    const cy = sizeCss / 2;
    const discRadius = sizeCss / 2;
    const rInner = discRadius * theme.textInnerRadiusFraction;
    const rOuter = discRadius * theme.textOuterRadiusFraction;
    const rMid = (rInner + rOuter) / 2;
    const availRadial = (rOuter - rInner) * 0.90;

    // Dashed wedge guides in edit mode
    if (state.isEditMode) {
      ctx.save();
      ctx.strokeStyle = theme.accentColor;
      ctx.globalAlpha = 0.65;
      ctx.setLineDash([Math.max(4, discRadius * 0.03), Math.max(3, discRadius * 0.025)]);

      ctx.lineWidth = Math.max(1, discRadius * 0.012);
      ctx.beginPath();
      ctx.arc(cx, cy, discRadius * 0.98, 0, Math.PI * 2);
      ctx.stroke();

      ctx.lineWidth = Math.max(1, discRadius * 0.008);
      ctx.beginPath();
      ctx.arc(cx, cy, discRadius * 0.21, 0, Math.PI * 2);
      ctx.stroke();

      ctx.globalAlpha = 0.45;
      ctx.lineWidth = Math.max(1, discRadius * 0.006);
      for (let k = 0; k < WP.SEGMENT_COUNT; k++) {
        const spokeRad = ((22.5 + k * 45.0 - 90.0) * Math.PI) / 180.0;
        ctx.beginPath();
        ctx.moveTo(cx + discRadius * 0.21 * Math.cos(spokeRad), cy + discRadius * 0.21 * Math.sin(spokeRad));
        ctx.lineTo(cx + discRadius * 0.97 * Math.cos(spokeRad), cy + discRadius * 0.97 * Math.sin(spokeRad));
        ctx.stroke();
      }
      ctx.restore();
    }

    // 8 editable wedge labels
    const fontFamily = '"Arial Narrow", "Roboto Condensed", "Helvetica Neue Condensed Bold", -apple-system, sans-serif';
    ctx.textAlign = "center";
    ctx.textBaseline = "middle";

    const sinWedgeHalf = Math.sin((18.5 * Math.PI) / 180);

    for (let i = 0; i < WP.SEGMENT_COUNT; i++) {
      const raw = state.labels[i] || "";
      const lines = WP.formatLabelLinesForWheel(raw);
      if (lines.length === 0) continue;

      ctx.fillStyle = i % 2 === 0 ? theme.evenWedgeTextColor : theme.oddWedgeTextColor;

      let fontSize = discRadius * 0.115;
      const minFontSize = discRadius * 0.044;
      const step = Math.max(0.5, fontSize / 28);
      let maxLineWidth = 0;
      let lineHeight = 0;
      let totalHeight = 0;

      while (true) {
        ctx.font = `700 ${fontSize}px ${fontFamily}`;
        maxLineWidth = 0;
        for (const line of lines) {
          const w = ctx.measureText(line).width;
          if (w > maxLineWidth) maxLineWidth = w;
        }
        lineHeight = fontSize * 1.05;
        totalHeight = lineHeight * lines.length;
        const rLeft = Math.max(rInner, rMid - maxLineWidth / 2);
        const wedgeWidth = 2 * rLeft * sinWedgeHalf;
        if ((maxLineWidth <= availRadial && totalHeight <= wedgeWidth) || fontSize <= minFontSize) {
          break;
        }
        fontSize -= step;
      }

      ctx.save();
      ctx.translate(cx, cy);
      ctx.rotate(((i * 45 - 90) * Math.PI) / 180);
      ctx.translate(rMid, 0);
      if (i >= 5 && i <= 7) {
        ctx.rotate(Math.PI);
      }

      const startY = -((lines.length - 1) * lineHeight) / 2;
      for (let li = 0; li < lines.length; li++) {
        ctx.fillText(lines[li], 0, startY + li * lineHeight);
      }
      ctx.restore();
    }
  }

  // --- UI Synchronization ---
  function renderUI() {
    const theme = state.activeTheme;
    applyThemeVariables(theme);

    const showHint =
      !state.isEditMode &&
      !state.hasSpunOnce &&
      !state.isSpinning &&
      (state.selectedSegment === null || !state.showResultCaption);
    el.initialHint.classList.toggle("hidden", !showHint);

    const showResult =
      !state.isEditMode &&
      state.showResultCaption &&
      state.selectedSegment !== null &&
      !state.isSpinning;
    el.resultBanner.classList.toggle("hidden", !showResult);
    if (showResult) {
      const segIdx = state.selectedSegment;
      const raw = state.labels[segIdx] || WP.DEFAULT_LABELS[segIdx];
      const { title, subtitle } = WP.splitLabelForResult(raw);
      el.resultTitle.textContent = title;
      if (subtitle) {
        el.resultSubtitle.textContent = subtitle;
        el.resultSubtitle.classList.remove("hidden");
      } else {
        el.resultSubtitle.classList.add("hidden");
      }
      const isEven = segIdx % 2 === 0;
      const usePrimary = isEven || theme.isDarkTheme;
      el.btnSpinAgain.style.backgroundColor = usePrimary ? theme.primaryButtonColor : theme.secondaryButtonColor;
      el.btnSpinAgain.style.color = usePrimary ? theme.primaryButtonTextColor : theme.surfaceColor;
    }

    el.editTopbar.classList.toggle("hidden", !state.isEditMode);
    el.editBottombar.classList.toggle("hidden", !state.isEditMode);
    if (state.isEditMode) {
      el.themeName.textContent = theme.displayName;
      el.themeDots.innerHTML = WP.WHEEL_THEMES.map(
        (t) => `<span class="theme-dot${t.id === theme.id ? " active" : ""}"></span>`
      ).join("");

      el.btnToggleSound.classList.toggle("enabled", state.soundEnabled);
      el.btnToggleSound.setAttribute("aria-pressed", String(state.soundEnabled));
      el.badgeSound.textContent = state.soundEnabled ? "An" : "Aus";
      renderSpeakerIcon(state.soundEnabled, theme.textColor, theme.primaryButtonColor);

      el.btnToggleCaption.classList.toggle("enabled", state.showResultCaption);
      el.btnToggleCaption.setAttribute("aria-pressed", String(state.showResultCaption));
      el.badgeCaption.textContent = state.showResultCaption ? "An" : "Aus";
      renderCaptionIcon(state.showResultCaption, theme.textColor, theme.primaryButtonColor);
    }

    const editOpen = state.editingSegmentIndex !== null;
    el.editDialogBackdrop.classList.toggle("hidden", !editOpen);
    el.resetDialogBackdrop.classList.toggle("hidden", !state.showResetConfirm);

    renderWheelLabels();
  }

  // --- Animation loop (spin + damped spring pointer deflection) ---
  function ensureLoopRunning() {
    if (rafId !== null) return;
    lastFrameTime = performance.now();
    rafId = requestAnimationFrame(tick);
  }

  function tick(now) {
    const dt = Math.min(0.05, Math.max(0.001, (now - lastFrameTime) / 1000));
    lastFrameTime = now;

    let keepRunning = false;

    if (state.spin) {
      const s = state.spin;
      const elapsed = now - s.startTime;
      const t = WP.clamp(elapsed / s.durationMillis, 0, 1);
      const eased = WP.quarticEaseOut(t);
      const value = s.startAngle + (s.targetAngle - s.startAngle) * eased;
      state.rotation = value;

      const nowSector = WP.spokeSectorIndex(value);
      if (nowSector !== s.lastSector) {
        const degPerFrame = Math.abs(value - s.lastAngle);
        const intensity = WP.clamp(degPerFrame / 10, 0.55, 1.0);
        triggerSpokeFeedback(s.direction, intensity);
        s.lastSector = nowSector;
      }
      s.lastAngle = value;

      if (t >= 1) {
        state.rotation = s.targetAngle;
        state.spin = null;
        state.isSpinning = false;
        state.selectedSegment = state.showResultCaption ? WP.segmentAtRotation(state.rotation) : null;
        if (state.soundEnabled) {
          soundPlayer.playStop();
        }
        renderUI();
      } else {
        keepRunning = true;
      }
    }

    // Damped spring restoring pointer deflection to 0° (matches MediumBouncy / High stiffness)
    if (Math.abs(state.pointerDeflection) > 0.05 || Math.abs(state.pointerVelocity) > 0.1) {
      const stiffness = 620;
      const damping = 22;
      const accel = -stiffness * state.pointerDeflection - damping * state.pointerVelocity;
      state.pointerVelocity += accel * dt;
      state.pointerDeflection += state.pointerVelocity * dt;
      if (Math.abs(state.pointerDeflection) <= 0.05 && Math.abs(state.pointerVelocity) <= 0.1) {
        state.pointerDeflection = 0;
        state.pointerVelocity = 0;
      } else {
        keepRunning = true;
      }
    } else {
      state.pointerDeflection = 0;
      state.pointerVelocity = 0;
    }

    updateTransforms();

    if (keepRunning) {
      rafId = requestAnimationFrame(tick);
    } else {
      rafId = null;
    }
  }

  function triggerSpokeFeedback(direction, intensity = 1.0) {
    if (state.soundEnabled) {
      soundPlayer.playTick(WP.clamp(0.45 + 0.45 * intensity, 0.35, 0.9));
    }
    const kick = (direction >= 0 ? -6.5 : 6.5) * WP.clamp(intensity, 0.5, 1.0);
    state.pointerDeflection = kick;
    state.pointerVelocity = 0;
    ensureLoopRunning();
  }

  function cancelSpin() {
    if (state.spin) {
      state.spin = null;
      state.isSpinning = false;
    }
  }

  function startRandomSpin(direction, speedFactor) {
    soundPlayer.unlock();
    cancelSpin();
    state.selectedSegment = null;
    state.hasSpunOnce = true;
    state.isSpinning = true;

    const plan = WP.computeRandomSpinTarget(state.rotation, direction, speedFactor);
    state.spin = {
      startAngle: state.rotation,
      targetAngle: plan.targetAngle,
      startTime: performance.now(),
      durationMillis: plan.durationMillis,
      direction: plan.direction,
      lastSector: WP.spokeSectorIndex(state.rotation),
      lastAngle: state.rotation,
    };
    renderUI();
    ensureLoopRunning();
  }

  // --- Theme switching with slide transition ---
  function switchTheme(newTheme, direction) {
    if (newTheme.id === state.activeTheme.id || state.themeTransitioning) return;
    state.themeTransitioning = true;
    const outClass = direction >= 0 ? "slide-out-left" : "slide-out-right";
    const inClass = direction >= 0 ? "slide-in-right" : "slide-in-left";

    el.cardLayer.classList.remove("slide-out-left", "slide-out-right", "slide-in-left", "slide-in-right");
    void el.cardLayer.offsetWidth;
    el.cardLayer.classList.add(outClass);

    window.setTimeout(() => {
      state.activeTheme = newTheme;
      saveTheme(newTheme);
      applyGeometry();
      renderUI();
      el.cardLayer.classList.remove(outClass);
      void el.cardLayer.offsetWidth;
      el.cardLayer.classList.add(inClass);

      window.setTimeout(() => {
        el.cardLayer.classList.remove(inClass);
        state.themeTransitioning = false;
      }, 270);
    }, 150);
  }

  // --- Dialogs ---
  function openEditDialog(segIdx) {
    state.editingSegmentIndex = segIdx;
    el.editDialogTitle.textContent = `Feld ${segIdx + 1} bearbeiten`;
    el.editDialogInput.value = state.labels[segIdx] || "";
    updateSaveButtonState();
    renderUI();
    window.setTimeout(() => {
      el.editDialogInput.focus();
      const len = el.editDialogInput.value.length;
      el.editDialogInput.setSelectionRange(len, len);
    }, 40);
  }

  function closeEditDialog() {
    state.editingSegmentIndex = null;
    el.editDialogInput.blur();
    renderUI();
  }

  function updateSaveButtonState() {
    el.btnDialogSave.disabled = el.editDialogInput.value.trim().length === 0;
  }

  function openResetDialog() {
    state.showResetConfirm = true;
    renderUI();
  }

  function closeResetDialog() {
    state.showResetConfirm = false;
    renderUI();
  }

  // --- Velocity tracking helpers ---
  function recordVelocitySample(timeMs, x, y) {
    velocitySamples.push({ timeMs, x, y });
    const cutoff = timeMs - VELOCITY_WINDOW_MS;
    while (velocitySamples.length > 2 && velocitySamples[0].timeMs < cutoff) {
      velocitySamples.shift();
    }
  }

  function calculateVelocity() {
    if (velocitySamples.length < 2) return { vx: 0, vy: 0 };
    const first = velocitySamples[0];
    const last = velocitySamples[velocitySamples.length - 1];
    const dt = (last.timeMs - first.timeMs) / 1000;
    if (dt < 0.008) return { vx: 0, vy: 0 };
    return {
      vx: (last.x - first.x) / dt,
      vy: (last.y - first.y) / dt,
    };
  }

  function clearPendingSingleTap() {
    if (pendingSingleTapTimer !== null) {
      window.clearTimeout(pendingSingleTapTimer);
      pendingSingleTapTimer = null;
    }
  }

  // --- Gesture handlers on #stage (1:1 to WheelScreen.kt) ---
  function isUIControlTarget(target) {
    return Boolean(
      target.closest("button") ||
      target.closest(".edit-topbar") ||
      target.closest(".edit-bottombar") ||
      target.closest(".result-card") ||
      target.closest(".dialog-backdrop")
    );
  }

  function onPointerDown(e) {
    if (isUIControlTarget(e.target)) return;
    if (state.editingSegmentIndex !== null || state.showResetConfirm) return;
    if (activePointerId !== null) return;

    soundPlayer.unlock();
    activePointerId = e.pointerId;
    if (el.stage.setPointerCapture) {
      try {
        el.stage.setPointerCapture(e.pointerId);
      } catch (_err) {
        // Ignore capture errors
      }
    }

    const now = performance.now();
    pointerDownPos = { x: e.clientX, y: e.clientY };
    pointerPrevPos = { x: e.clientX, y: e.clientY };
    pointerDownTime = now;
    totalDragDist = 0;
    totalDx = 0;
    totalDy = 0;
    totalAngularDrag = 0;
    dragLastSector = WP.spokeSectorIndex(state.rotation);
    velocitySamples = [];
    recordVelocitySample(now, e.clientX, e.clientY);

    wasSpinningOnDown = !state.isEditMode && state.isSpinning;
    if (wasSpinningOnDown) {
      cancelSpin();
      renderUI();
    }
  }

  function onPointerMove(e) {
    if (activePointerId !== e.pointerId) return;
    const geom = state.currentGeom;
    if (!geom) return;

    const now = performance.now();
    const currX = e.clientX;
    const currY = e.clientY;
    recordVelocitySample(now, currX, currY);

    const stepDx = currX - pointerPrevPos.x;
    const stepDy = currY - pointerPrevPos.y;
    const stepDist = Math.hypot(stepDx, stepDy);
    totalDragDist += stepDist;
    totalDx = currX - pointerDownPos.x;
    totalDy = currY - pointerDownPos.y;

    if (stepDist > 0.5) {
      if (!state.isEditMode) {
        clearPendingSingleTap();
        if (totalDragDist > 18) {
          tapCount = 0;
          if (state.selectedSegment !== null) {
            state.selectedSegment = null;
            renderUI();
          }
        }
        const angDelta = WP.computeAngularDelta(
          geom.centerX,
          geom.centerY,
          pointerPrevPos.x,
          pointerPrevPos.y,
          currX,
          currY
        );
        totalAngularDrag += angDelta;
        state.rotation += angDelta;
        updateTransforms();

        const nowSector = WP.spokeSectorIndex(state.rotation);
        if (nowSector !== dragLastSector) {
          triggerSpokeFeedback(angDelta >= 0 ? 1 : -1, 0.55);
          dragLastSector = nowSector;
        }
      }
      pointerPrevPos = { x: currX, y: currY };
    }
  }

  function onPointerUp(e) {
    if (activePointerId !== e.pointerId) return;
    activePointerId = null;

    const geom = state.currentGeom;
    if (!geom) return;

    const now = performance.now();
    recordVelocitySample(now, e.clientX, e.clientY);
    totalDx = e.clientX - pointerDownPos.x;
    totalDy = e.clientY - pointerDownPos.y;

    const { vx, vy } = calculateVelocity();
    const linearSpeed = Math.hypot(vx, vy);
    const tapDuration = now - pointerDownTime;
    const isShortTap = totalDragDist < MAX_TAP_DIST_PX && tapDuration < MAX_TAP_DURATION_MS;

    if (state.isEditMode) {
      const isHorizontalSwipe =
        (Math.abs(totalDx) > 70 && Math.abs(totalDx) > Math.abs(totalDy) * 1.2) ||
        (Math.abs(vx) > 320 && Math.abs(vx) > Math.abs(vy) * 1.2);

      if (isHorizontalSwipe) {
        const goNext = Math.abs(totalDx) > 20 ? totalDx < 0 : vx < 0;
        switchTheme(goNext ? WP.nextTheme(state.activeTheme) : WP.previousTheme(state.activeTheme), goNext ? 1 : -1);
      } else if (isShortTap) {
        const hitIdx = WP.segmentIndexAtPoint(
          pointerDownPos.x,
          pointerDownPos.y,
          geom.centerX,
          geom.centerY,
          geom.discSize / 2,
          state.activeTheme.discScaleY,
          state.rotation
        );
        if (hitIdx !== null) {
          openEditDialog(hitIdx);
        }
      }
    } else {
      const relX = pointerPrevPos.x - geom.centerX;
      const relY = pointerPrevPos.y - geom.centerY;
      const cross = relX * vy - relY * vx;
      const isSwipe = linearSpeed > 260 || Math.abs(totalAngularDrag) > 25;

      if (isSwipe) {
        clearPendingSingleTap();
        tapCount = 0;
        let dir;
        if (Math.abs(cross) > 4000) {
          dir = cross >= 0 ? 1 : -1;
        } else if (Math.abs(totalAngularDrag) > 4) {
          dir = totalAngularDrag >= 0 ? 1 : -1;
        } else if (Math.abs(vx) >= Math.abs(vy)) {
          dir = vx >= 0 ? 1 : -1;
        } else {
          dir = vy >= 0 ? 1 : -1;
        }
        const speedFactor = WP.clamp((linearSpeed - 260) / 2600, 0, 1);
        startRandomSpin(dir, speedFactor);
      } else if (isShortTap) {
        tapCount = now - lastTapMs <= TRIPLE_TAP_WINDOW_MS ? tapCount + 1 : 1;
        lastTapMs = now;

        const isTapOnWheel =
          Math.hypot(pointerDownPos.x - geom.centerX, pointerDownPos.y - geom.centerY) < geom.discSize * 0.52;

        if (tapCount >= 3) {
          clearPendingSingleTap();
          cancelSpin();
          state.selectedSegment = null;
          tapCount = 0;
          state.isEditMode = true;
          renderUI();
        } else if (tapCount === 2) {
          // Hold off spinning so a 3rd tap can cleanly enter edit mode
          clearPendingSingleTap();
        } else if (
          tapCount === 1 &&
          isTapOnWheel &&
          !wasSpinningOnDown &&
          (state.selectedSegment === null || !state.showResultCaption)
        ) {
          clearPendingSingleTap();
          pendingSingleTapTimer = window.setTimeout(() => {
            pendingSingleTapTimer = null;
            if (
              !state.isEditMode &&
              !state.isSpinning &&
              (state.selectedSegment === null || !state.showResultCaption)
            ) {
              startRandomSpin(1, 0.45);
            }
          }, SINGLE_TAP_SPIN_DELAY_MS);
        }
      }
    }
  }

  function onPointerCancel(e) {
    if (activePointerId === e.pointerId) {
      activePointerId = null;
    }
  }

  // --- Wire up UI events ---
  function bindEvents() {
    el.stage.addEventListener("pointerdown", onPointerDown);
    el.stage.addEventListener("pointermove", onPointerMove);
    el.stage.addEventListener("pointerup", onPointerUp);
    el.stage.addEventListener("pointercancel", onPointerCancel);

    // Extra iOS unlock hook
    window.addEventListener("touchstart", () => soundPlayer.unlock(), { passive: true, once: true });

    // Prevent iOS Safari pinch/double-tap zoom on the wheel stage
    document.addEventListener("gesturestart", (e) => e.preventDefault());

    el.resultCard.addEventListener("click", (e) => {
      if (e.target === el.btnSpinAgain) return;
      state.selectedSegment = null;
      renderUI();
    });

    el.btnSpinAgain.addEventListener("click", (e) => {
      e.stopPropagation();
      startRandomSpin(1, 0.55);
    });

    el.btnResultOk.addEventListener("click", (e) => {
      e.stopPropagation();
      state.selectedSegment = null;
      renderUI();
    });

    el.btnPrevTheme.addEventListener("click", () => {
      soundPlayer.unlock();
      switchTheme(WP.previousTheme(state.activeTheme), -1);
    });

    el.btnNextTheme.addEventListener("click", () => {
      soundPlayer.unlock();
      switchTheme(WP.nextTheme(state.activeTheme), 1);
    });

    el.btnResetAll.addEventListener("click", () => {
      soundPlayer.unlock();
      openResetDialog();
    });

    el.btnEditDone.addEventListener("click", () => {
      soundPlayer.unlock();
      state.isEditMode = false;
      state.editingSegmentIndex = null;
      renderUI();
    });

    el.btnToggleSound.addEventListener("click", () => {
      soundPlayer.unlock();
      state.soundEnabled = !state.soundEnabled;
      saveSoundEnabled(state.soundEnabled);
      if (state.soundEnabled) soundPlayer.playTick(0.6);
      renderUI();
    });

    el.btnToggleCaption.addEventListener("click", () => {
      soundPlayer.unlock();
      state.showResultCaption = !state.showResultCaption;
      if (!state.showResultCaption) state.selectedSegment = null;
      saveShowCaption(state.showResultCaption);
      renderUI();
    });

    el.editDialogInput.addEventListener("input", updateSaveButtonState);

    el.btnDialogDefault.addEventListener("click", () => {
      if (state.editingSegmentIndex === null) return;
      el.editDialogInput.value = WP.DEFAULT_LABELS[state.editingSegmentIndex];
      updateSaveButtonState();
    });

    el.btnDialogCancel.addEventListener("click", closeEditDialog);

    el.btnDialogSave.addEventListener("click", () => {
      if (state.editingSegmentIndex === null) return;
      const trimmed = el.editDialogInput.value.trim();
      if (!trimmed) return;
      state.labels[state.editingSegmentIndex] = trimmed;
      saveLabels(state.labels);
      closeEditDialog();
    });

    el.editDialogBackdrop.addEventListener("click", (e) => {
      if (e.target === el.editDialogBackdrop) closeEditDialog();
    });

    el.btnResetCancel.addEventListener("click", closeResetDialog);

    el.btnResetConfirm.addEventListener("click", () => {
      state.labels = WP.DEFAULT_LABELS.slice();
      saveLabels(state.labels);
      closeResetDialog();
    });

    el.resetDialogBackdrop.addEventListener("click", (e) => {
      if (e.target === el.resetDialogBackdrop) closeResetDialog();
    });

    window.addEventListener("keydown", (e) => {
      if (e.key === "Escape") {
        if (state.editingSegmentIndex !== null) {
          closeEditDialog();
        } else if (state.showResetConfirm) {
          closeResetDialog();
        } else if (state.isEditMode) {
          state.isEditMode = false;
          renderUI();
        }
      }
    });

    window.addEventListener("resize", () => applyGeometry());
    window.addEventListener("orientationchange", () => window.setTimeout(() => applyGeometry(), 120));
  }

  // --- Service Worker registration (offline support on HTTPS/localhost) ---
  function registerServiceWorker() {
    if (!("serviceWorker" in navigator)) return;
    const isSecure =
      window.location.protocol === "https:" ||
      window.location.hostname === "localhost" ||
      window.location.hostname === "127.0.0.1";
    if (!isSecure) return;

    window.addEventListener("load", () => {
      navigator.serviceWorker.register("./sw.js").catch(() => {});
    });
  }

  // --- Init ---
  preloadAssets();
  bindEvents();
  applyGeometry();
  renderUI();
  registerServiceWorker();
})();
