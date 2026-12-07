(() => {
  "use strict";

  const root = document.documentElement;
  const reducedMotionMQ = window.matchMedia("(prefers-reduced-motion: reduce)");
  const finePointerMQ = window.matchMedia("(hover: hover) and (pointer: fine)");
  const saveData = navigator.connection?.saveData === true;
  const allowMotion =
    root.dataset.hydroMotion !== "off" &&
    root.dataset.hydroMotionEngine === "v2" &&
    !reducedMotionMQ.matches &&
    !saveData;

  const cfg = {
    preset: root.dataset.hydroMotionPreset || "quiet-flow",
    aura: root.dataset.hydroMotionAura !== "off",
    clickRipple: root.dataset.hydroMotionRipple !== "off",
    spotlight: root.dataset.hydroMotionSpotlight !== "off",
    nav: root.dataset.hydroMotionNav !== "off",
    transitions: root.dataset.hydroMotionTransitions !== "off",
    blueprint: root.dataset.hydroMotionBlueprint === "on",
    cardHover: root.dataset.hydroCardHover !== "false",
  };

  const clamp = (v, min, max) => Math.min(max, Math.max(min, v));
  const lerp = (a, b, t) => a + (b - a) * t;
  // 帧率无关指数阻尼（60Hz / 120Hz / 144Hz / 240Hz 手感完全一致）
  const damp = (cur, tgt, speed, dt) => cur + (tgt - cur) * (1 - Math.exp(-speed * dt));
  const isDark = () => root.dataset.hydroTheme === "dark";

  const readRgb = (style, token, fallback) => {
    const raw = style.getPropertyValue(token).trim().replaceAll(",", " ");
    const parts = raw.split(/\s+/).map(Number).filter(Number.isFinite).slice(0, 3);
    return parts.length === 3 ? parts : fallback;
  };
  const rgba = (rgb, a) => `rgba(${rgb[0]}, ${rgb[1]}, ${rgb[2]}, ${clamp(a, 0, 1).toFixed(4)})`;

  /* ========================================================================
     1. 背景双色呼吸氛围光场 + 柔和滚动视差
     ======================================================================== */
  function initAmbientAura() {
    if (!cfg.aura || !document.body) return;
    if (document.querySelector(".hydro-ambient-aura")) return;

    const wrap = document.createElement("div");
    wrap.className = "hydro-ambient-aura";
    wrap.setAttribute("aria-hidden", "true");
    wrap.innerHTML =
      '<div class="hydro-ambient-aura__layer">' +
      '<div class="hydro-ambient-aura__blob hydro-ambient-aura__blob--a"></div>' +
      '<div class="hydro-ambient-aura__blob hydro-ambient-aura__blob--b"></div>' +
      '<div class="hydro-ambient-aura__blob hydro-ambient-aura__blob--c"></div>' +
      "</div>";

    const canvas = document.querySelector(".hydro-particle-field");
    if (canvas && canvas.parentNode) {
      canvas.parentNode.insertBefore(wrap, canvas);
    } else {
      document.body.prepend(wrap);
    }

    requestAnimationFrame(() => wrap.classList.add("is-ready"));

    const layer = wrap.firstElementChild;
    let curShift = 0;
    let targetShift = 0;
    let rafId = 0;
    let lastTs = 0;

    const tick = (now) => {
      rafId = 0;
      const dt = lastTs > 0 ? clamp((now - lastTs) / 1000, 0.001, 0.05) : 1 / 60;
      lastTs = now;
      curShift = damp(curShift, targetShift, 5.2, dt);
      if (Math.abs(targetShift - curShift) < 0.08) {
        curShift = targetShift;
        lastTs = 0;
      } else {
        rafId = requestAnimationFrame(tick);
      }
      layer.style.setProperty("--hydro-aura-shift", `${curShift.toFixed(2)}px`);
    };

    const onScroll = () => {
      const maxScroll = Math.max(1, document.documentElement.scrollHeight - window.innerHeight);
      const progress = clamp(window.scrollY / maxScroll, 0, 1);
      targetShift = (progress - 0.5) * -46;
      if (!rafId) rafId = requestAnimationFrame(tick);
    };

    window.addEventListener("scroll", onScroll, { passive: true });
    onScroll();
  }

  /* ========================================================================
     2. 隐形坐标点阵 + 鼠标光学探照灯
     ======================================================================== */
  function initBlueprintGrid() {
    if (!cfg.blueprint || !finePointerMQ.matches || !document.body) return;
    if (document.querySelector(".hydro-blueprint-grid")) return;

    const grid = document.createElement("div");
    grid.className = "hydro-blueprint-grid";
    grid.setAttribute("aria-hidden", "true");

    const canvas = document.querySelector(".hydro-particle-field");
    if (canvas && canvas.parentNode) {
      canvas.parentNode.insertBefore(grid, canvas);
    } else {
      document.body.prepend(grid);
    }

    let x = -999;
    let y = -999;
    let tx = -999;
    let ty = -999;
    let hasPos = false;
    let active = false;
    let rafId = 0;
    let lastTs = 0;

    const tick = (now) => {
      rafId = 0;
      const dt = lastTs > 0 ? clamp((now - lastTs) / 1000, 0.001, 0.05) : 1 / 60;
      lastTs = now;
      x = damp(x, tx, 12.5, dt);
      y = damp(y, ty, 12.5, dt);
      grid.style.setProperty("--hm-grid-x", `${x.toFixed(1)}px`);
      grid.style.setProperty("--hm-grid-y", `${y.toFixed(1)}px`);
      if (active && (Math.abs(tx - x) > 0.35 || Math.abs(ty - y) > 0.35)) {
        rafId = requestAnimationFrame(tick);
      } else {
        lastTs = 0;
      }
    };

    window.addEventListener(
      "pointermove",
      (e) => {
        if (e.pointerType && e.pointerType !== "mouse") return;
        tx = e.clientX;
        ty = e.clientY;
        if (!hasPos) {
          x = tx;
          y = ty;
          hasPos = true;
        }
        if (!active) {
          active = true;
          grid.style.setProperty("--hm-grid-o", "1");
        }
        if (!rafId) rafId = requestAnimationFrame(tick);
      },
      { passive: true }
    );

    const hide = () => {
      active = false;
      grid.style.setProperty("--hm-grid-o", "0");
    };
    window.addEventListener("pointerout", (e) => {
      if (e.relatedTarget === null) hide();
    });
    window.addEventListener("blur", hide);
  }

  /* ========================================================================
     3. 升级版氢粒子流场 + 三层景深 + 滚动惯性 + 点击水波 + 预设专属画布特效
     ======================================================================== */
  function initFlowCanvas() {
    const canvas = document.querySelector("[data-hydro-background-particles]");
    if (!canvas) return;
    const ctx = canvas.getContext("2d");
    if (!ctx) return;

    const ds = canvas.dataset;
    const num = (val, def, min, max) => {
      if (val == null || String(val).trim() === "") return def;
      const n = Number(val);
      return Number.isFinite(n) ? clamp(n, min, max) : def;
    };
    const bool = (val, def) => (val === "true" ? true : val === "false" ? false : def);

    const opts = {
      desktopCount: Math.round(num(ds.hydroParticleDesktopCount, 65, 12, 120)),
      mobileCount: Math.round(num(ds.hydroParticleMobileCount, 24, 8, 48)),
      sizeScale: num(ds.hydroParticleSize, 100, 50, 200) / 100,
      opacityScale: num(ds.hydroParticleOpacity, 100, 30, 180) / 100,
      showOrbits: bool(ds.hydroParticleOrbits, true),
      pointerEnabled: bool(ds.hydroParticlePointer, true),
      pointerRadius: num(ds.hydroParticlePointerRadius, 180, 80, 320),
      pointerStrength: num(ds.hydroParticlePointerStrength, 24, 0, 60),
    };

    const isRipplePreset = cfg.preset === "hydro-ripple";
    const isStarPreset = cfg.preset === "star-chart";

    let W = 1;
    let H = 1;
    let rafId = 0;
    let destroyed = false;
    let particles = [];
    const ripples = [];
    const wakePoints = [];

    let palette = {
      dot: [0, 0, 0],
      teal: [46, 178, 166],
      coral: [242, 112, 98],
      dotA: 0.16,
      tealA: 0.34,
      coralA: 0.28,
      orbitA: 0.18,
      lineA: 0.3,
    };

    const refreshPalette = () => {
      const style = window.getComputedStyle(root);
      const dark = isDark();
      const s = opts.opacityScale;
      palette = {
        dot: readRgb(style, "--hydro-ink-rgb", dark ? [245, 243, 239] : [18, 20, 22]),
        teal: readRgb(style, "--hydro-teal-rgb", dark ? [94, 224, 212] : [32, 168, 158]),
        coral: readRgb(style, "--hydro-coral-rgb", dark ? [255, 138, 130] : [236, 102, 92]),
        dotA: clamp((dark ? 0.24 : 0.15) * s, 0, 0.9),
        tealA: clamp((dark ? 0.44 : 0.34) * s, 0, 0.95),
        coralA: clamp((dark ? 0.38 : 0.28) * s, 0, 0.9),
        orbitA: clamp((dark ? 0.22 : 0.16) * s, 0, 0.85),
        lineA: clamp((dark ? 0.36 : 0.28) * s, 0, 0.9),
      };
    };

    const depths = [0.58, 0.86, 1.18];
    const makeParticle = (idx) => {
      const depth = depths[idx % 3];
      const angle = Math.random() * Math.PI * 2;
      const baseSpeed = (0.04 + Math.random() * 0.08) * depth;
      const kind = idx % 9 === 0 ? "coral" : idx % 4 === 0 ? "teal" : "dot";
      return {
        x: Math.random() * W,
        y: Math.random() * H,
        vx: Math.cos(angle) * baseSpeed,
        vy: Math.sin(angle) * baseSpeed,
        px: 0,
        py: 0,
        depth,
        kind,
        radius: (0.85 + Math.random() * 1.15 + (kind !== "dot" ? 0.28 : 0)) * depth * opts.sizeScale,
        phase: Math.random() * Math.PI * 2,
        orbitRadius: (8.5 + Math.random() * 13) * (0.78 + depth * 0.24),
        orbit: opts.showOrbits && idx % 4 === 0,
        pulse: 0,
      };
    };

    const resize = () => {
      const dpr = Math.min(window.devicePixelRatio || 1, 2);
      W = Math.max(1, window.innerWidth);
      H = Math.max(1, window.innerHeight);
      canvas.width = Math.round(W * dpr);
      canvas.height = Math.round(H * dpr);
      canvas.style.width = `${W}px`;
      canvas.style.height = `${H}px`;
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);

      const count = W <= 720 ? opts.mobileCount : opts.desktopCount;
      particles = Array.from({ length: count }, (_, i) => makeParticle(i));
      canvas.dataset.hydroParticleCount = String(particles.length);
    };

    const pointer = {
      x: 0,
      y: 0,
      tx: 0,
      ty: 0,
      lastX: 0,
      lastY: 0,
      strength: 0,
      targetStrength: 0,
      hasPos: false,
    };

    let lastScrollY = window.scrollY;
    let scrollVel = 0;

    const onScroll = () => {
      const ny = window.scrollY;
      const delta = clamp(ny - lastScrollY, -90, 90);
      lastScrollY = ny;
      scrollVel = clamp(scrollVel + delta * 0.055, -7.5, 7.5);
    };

    const onPointerMove = (e) => {
      if (!opts.pointerEnabled || !finePointerMQ.matches) return;
      if (e.pointerType && e.pointerType !== "mouse") return;
      pointer.tx = e.clientX;
      pointer.ty = e.clientY;
      if (!pointer.hasPos) {
        pointer.x = pointer.tx;
        pointer.y = pointer.ty;
        pointer.lastX = pointer.tx;
        pointer.lastY = pointer.ty;
        pointer.hasPos = true;
      }
      pointer.targetStrength = 1;

      if (isRipplePreset) {
        const dist = Math.hypot(pointer.tx - pointer.lastX, pointer.ty - pointer.lastY);
        if (dist > 10) {
          wakePoints.push({ x: pointer.tx, y: pointer.ty, born: performance.now(), speed: Math.min(dist, 42) });
          if (wakePoints.length > 22) wakePoints.shift();
          pointer.lastX = pointer.tx;
          pointer.lastY = pointer.ty;
        }
      }
    };

    const clearPointer = () => {
      pointer.targetStrength = 0;
    };

    const onPointerDown = (e) => {
      if (!cfg.clickRipple) return;
      if (e.pointerType === "mouse" && e.button !== 0) return;
      const now = performance.now();
      ripples.push({
        x: e.clientX,
        y: e.clientY,
        born: now,
        duration: isRipplePreset ? 1120 : isStarPreset ? 920 : 960,
        maxR: isRipplePreset ? 195 : isStarPreset ? 155 : 132,
        baseAlpha: isRipplePreset ? 0.36 : isStarPreset ? 0.3 : 0.24,
        dual: isRipplePreset,
      });
      if (ripples.length > 8) ripples.shift();
    };

    let lastFrameTs = 0;
    const frame = (now) => {
      rafId = 0;
      if (destroyed || document.hidden) {
        lastFrameTs = 0;
        return;
      }

      const dt = lastFrameTs > 0 ? clamp((now - lastFrameTs) / 1000, 0.001, 0.05) : 1 / 60;
      lastFrameTs = now;
      const stepScale = dt * 60;

      ctx.clearRect(0, 0, W, H);
      const t = now * 0.00028;

      pointer.x = damp(pointer.x, pointer.tx, 11, dt);
      pointer.y = damp(pointer.y, pointer.ty, 11, dt);
      pointer.strength = damp(pointer.strength, pointer.targetStrength, 6.5, dt);
      if (pointer.targetStrength === 0 && pointer.strength < 0.003) pointer.strength = 0;

      scrollVel *= Math.pow(0.88, stepScale);
      if (Math.abs(scrollVel) < 0.015) scrollVel = 0;

      // Update active click ripples
      const activeRipples = [];
      for (let i = 0; i < ripples.length; i++) {
        const rp = ripples[i];
        const p = (now - rp.born) / rp.duration;
        if (p >= 1) continue;
        const ease = 1 - Math.pow(1 - p, 3);
        rp.r = 4 + rp.maxR * ease;
        rp.alpha = rp.baseAlpha * (1 - p) * (1 - p * 0.35);
        activeRipples.push(rp);
      }
      ripples.length = 0;
      for (let i = 0; i < activeRipples.length; i++) ripples.push(activeRipples[i]);

      // Draw click ripples behind particles
      for (let i = 0; i < ripples.length; i++) {
        const rp = ripples[i];
        ctx.beginPath();
        ctx.strokeStyle = rgba(palette.teal, rp.alpha);
        ctx.lineWidth = isRipplePreset ? 1.35 : 1.05;
        ctx.arc(rp.x, rp.y, rp.r, 0, Math.PI * 2);
        ctx.stroke();

        if (rp.dual && rp.r > 24) {
          ctx.beginPath();
          ctx.strokeStyle = rgba(palette.coral, rp.alpha * 0.52);
          ctx.lineWidth = 0.85;
          ctx.arc(rp.x, rp.y, rp.r * 0.62, 0, Math.PI * 2);
          ctx.stroke();
        }
      }

      // Draw silk wake in hydro-ripple preset
      if (isRipplePreset && wakePoints.length > 1) {
        const life = 340;
        let firstAlive = 0;
        while (firstAlive < wakePoints.length && now - wakePoints[firstAlive].born > life) {
          firstAlive++;
        }
        if (firstAlive > 0) wakePoints.splice(0, firstAlive);

        if (wakePoints.length > 1) {
          ctx.lineCap = "round";
          for (let i = 1; i < wakePoints.length; i++) {
            const a = wakePoints[i - 1];
            const b = wakePoints[i];
            const age = 1 - (now - b.born) / life;
            if (age <= 0) continue;
            const segAlpha = age * age * 0.26 * opts.opacityScale;
            ctx.beginPath();
            ctx.strokeStyle = rgba(i % 3 === 0 ? palette.coral : palette.teal, segAlpha);
            ctx.lineWidth = 0.8 + age * 1.45;
            ctx.moveTo(a.x, a.y);
            ctx.lineTo(b.x, b.y);
            ctx.stroke();
          }
        }
      }

      const flowAmp = isRipplePreset ? 0.24 : isStarPreset ? 0.08 : 0.14;
      const pRadius = opts.pointerRadius;
      const coords = isStarPreset ? new Array(particles.length) : null;

      for (let i = 0; i < particles.length; i++) {
        const pt = particles[i];
        // Subtle meandering water-vein flow field
        const fx = Math.sin(pt.y * 0.0034 + t * 1.35) * flowAmp * pt.depth;
        const fy = Math.cos(pt.x * 0.0029 - t * 1.05) * (flowAmp * 0.68) * pt.depth;

        pt.x += (pt.vx + fx) * stepScale;
        pt.y += (pt.vy + fy - scrollVel * pt.depth * 0.62) * stepScale;

        const pad = pt.orbitRadius + 6;
        if (pt.x < -pad) pt.x = W + pad;
        else if (pt.x > W + pad) pt.x = -pad;
        if (pt.y < -pad) pt.y = H + pad;
        else if (pt.y > H + pad) pt.y = -pad;

        let rx = pt.x;
        let ry = pt.y;
        let pForce = 0;

        // Ripple crest impulse & orbit pulse shimmer
        for (let rIdx = 0; rIdx < ripples.length; rIdx++) {
          const rp = ripples[rIdx];
          const dx = rx - rp.x;
          const dy = ry - rp.y;
          const dist = Math.hypot(dx, dy);
          const band = Math.abs(dist - rp.r);
          if (band < 28 && dist > 1) {
            const waveStrength = (1 - band / 28) * (rp.alpha / rp.baseAlpha);
            const push = waveStrength * (isRipplePreset ? 10 : 6.5) * pt.depth;
            rx += (dx / dist) * push;
            ry += (dy / dist) * push;
            pt.pulse = Math.max(pt.pulse, waveStrength);
          }
        }
        pt.pulse *= Math.pow(0.93, stepScale);
        if (pt.pulse < 0.01) pt.pulse = 0;

        // Pointer interaction
        if (pointer.hasPos && pointer.strength > 0) {
          const dx = rx - pointer.x;
          const dy = ry - pointer.y;
          const dist = Math.hypot(dx, dy);
          if (dist < pRadius) {
            const norm = 1 - dist / pRadius;
            pForce = norm * norm * pointer.strength;
            const inv = 1 / Math.max(dist, 0.001);
            const dir = isStarPreset ? -0.35 : 1; // star-chart gently attracts, flow/ripple gently parts water
            const disp = pForce * opts.pointerStrength * pt.depth * dir;
            rx += dx * inv * disp;
            ry += dy * inv * disp;

            if (pForce > 0.04) {
              ctx.beginPath();
              ctx.strokeStyle = rgba(palette.teal, Math.min(0.62, pForce * palette.lineA * 2.1));
              ctx.lineWidth = 0.65 + pForce * 0.48;
              ctx.moveTo(pointer.x, pointer.y);
              ctx.lineTo(rx, ry);
              ctx.stroke();
            }
          }
        }

        if (coords) coords[i] = { x: rx, y: ry, depth: pt.depth, pulse: pt.pulse, pForce };

        // Particle core
        const baseColor =
          pt.kind === "teal" ? palette.teal : pt.kind === "coral" ? palette.coral : palette.dot;
        const baseAlpha =
          (pt.kind === "teal" ? palette.tealA : pt.kind === "coral" ? palette.coralA : palette.dotA) *
          (0.65 + pt.depth * 0.35);

        ctx.beginPath();
        ctx.fillStyle = rgba(baseColor, Math.min(0.95, baseAlpha + pt.pulse * 0.42 + pForce * 0.25));
        ctx.arc(rx, ry, pt.radius + pForce * 0.8 + pt.pulse * 0.75, 0, Math.PI * 2);
        ctx.fill();

        // Hydrogen orbit arc
        if (pt.orbit) {
          const orbitColor = pt.kind === "coral" ? palette.coral : palette.teal;
          const oAlpha = Math.min(0.75, palette.orbitA * (0.72 + pt.depth * 0.28) + pt.pulse * 0.34);
          ctx.beginPath();
          ctx.strokeStyle = rgba(orbitColor, oAlpha);
          ctx.lineWidth = 0.75 + pt.pulse * 0.45;
          ctx.arc(rx, ry, pt.orbitRadius, pt.phase + t * pt.depth, pt.phase + t * pt.depth + Math.PI * 0.72);
          ctx.stroke();
        }
      }

      // Star-chart constellation topology mesh (capped degree for steady 60fps)
      if (isStarPreset && coords) {
        const maxDistSq = 118 * 118;
        const linkCounts = new Uint8Array(coords.length);
        ctx.lineWidth = 0.65;
        for (let i = 0; i < coords.length; i++) {
          if (linkCounts[i] >= 3) continue;
          const a = coords[i];
          for (let j = i + 1; j < coords.length; j++) {
            if (linkCounts[j] >= 3) continue;
            const b = coords[j];
            const dx = a.x - b.x;
            const dy = a.y - b.y;
            const d2 = dx * dx + dy * dy;
            if (d2 < maxDistSq) {
              const ratio = 1 - Math.sqrt(d2) / 118;
              const boost = Math.max(a.pForce, b.pForce, a.pulse, b.pulse);
              const lineAlpha = (ratio * 0.14 + boost * 0.22) * opts.opacityScale;
              if (lineAlpha > 0.015) {
                ctx.beginPath();
                ctx.strokeStyle = rgba(palette.teal, Math.min(0.45, lineAlpha));
                ctx.moveTo(a.x, a.y);
                ctx.lineTo(b.x, b.y);
                ctx.stroke();
                linkCounts[i]++;
                linkCounts[j]++;
                if (linkCounts[i] >= 3) break;
              }
            }
          }
        }
      }

      // Subtle background pointer orbital accent (hidden when hydro-ripple ring handles it)
      if (pointer.hasPos && pointer.strength > 0.02 && !isRipplePreset) {
        ctx.beginPath();
        ctx.strokeStyle = rgba(palette.teal, Math.min(0.55, pointer.strength * palette.lineA * 1.35));
        ctx.lineWidth = 0.85;
        const r = isStarPreset ? 14 + pointer.strength * 3 : 10 + pointer.strength * 2.5;
        ctx.arc(pointer.x, pointer.y, r, -t * 2.2, -t * 2.2 + Math.PI * 1.3);
        ctx.stroke();
      }

      rafId = requestAnimationFrame(frame);
    };

    const start = () => {
      if (!destroyed && !document.hidden && !rafId) {
        rafId = requestAnimationFrame(frame);
      }
    };
    const stop = () => {
      if (rafId) {
        cancelAnimationFrame(rafId);
        rafId = 0;
      }
    };

    refreshPalette();
    resize();
    start();

    const themeObs = new MutationObserver(refreshPalette);
    themeObs.observe(root, { attributes: true, attributeFilter: ["data-hydro-theme"] });

    window.addEventListener("resize", resize, { passive: true });
    window.addEventListener("scroll", onScroll, { passive: true });
    window.addEventListener("pointermove", onPointerMove, { passive: true });
    window.addEventListener("pointerdown", onPointerDown, { passive: true });
    window.addEventListener("pointerout", (e) => {
      if (e.relatedTarget === null) clearPointer();
    });
    window.addEventListener("blur", clearPointer);
    document.addEventListener("visibilitychange", () => (document.hidden ? stop() : start()));
    window.addEventListener(
      "pagehide",
      () => {
        destroyed = true;
        stop();
        themeObs.disconnect();
      },
      { once: true }
    );
  }

  /* ========================================================================
     4. 全站卡片微光边界 + 表面冷光（含 90px 近场感应）+ 阻尼 3D 镜面光
     ======================================================================== */
  const SPOTLIGHT_SELECTOR = [
    ".hydro-home-poster",
    ".hydro-sticker-v2 .hydro-home-sticker",
    ".hydro-hero-list",
    ".hydro-card",
    ".hydro-list-card",
    ".hydro-sidebar-card",
    ".hydro-page-panel",
    ".hydro-steam-surface",
    ".hydro-steam-card",
    ".hydro-gh-card",
    ".hydro-gh-custom-card",
    ".hydro-portfolio-card",
    ".hydro-portfolio-featured-card",
    ".hydro-portfolio-overview > div",
    ".hydro-portfolio-detail-panel",
    ".hydro-portfolio-detail-aside",
    ".hydro-hitokoto-quote",
    ".hydro-hk-card",
    ".hydro-about-page__statement",
    ".hydro-about-page__stats",
    ".hydro-about-link",
    ".hydro-post-panel",
    ".hydro-post-related-card a",
    ".hydro-category-row",
    ".hydro-archive__item",
    ".hydro-search-form",
    ".hydro-auth-atmosphere",
    ".hydro-auth-task .halo-form-wrapper",
    ".hydro-author-pass",
    ".hydro-author-quick-card",
    ".hydro-author-index-list",
  ].join(",");

  const TILT_SELECTOR = [
    "[data-tilt-card]",
    ".hydro-sticker-v2 .hydro-home-sticker",
    ".hydro-sidebar-card",
    ".hydro-post-panel",
    ".hydro-portfolio-detail-aside",
    ".hydro-auth-atmosphere",
    ".hydro-author-quick-card",
    ".hydro-portfolio-card",
    ".hydro-steam-card",
    ".hydro-gh-card",
    ".hydro-gh-custom-card",
  ].join(", ");

  function initCardSpotlightAndTilt() {
    if (!cfg.spotlight || !finePointerMQ.matches) return;

    const spotHosts = new Set();
    const tiltBound = new WeakSet();
    let scrollGen = 0;
    const bumpScrollGen = () => {
      scrollGen++;
    };
    window.addEventListener("scroll", bumpScrollGen, { passive: true });
    window.addEventListener("resize", bumpScrollGen, { passive: true });

    const attachSpot = (el) => {
      if (!el || spotHosts.has(el) || el.closest(".hydro-mobile-menu")) return;
      if (window.getComputedStyle(el).position === "static") {
        el.classList.add("hydro-spot-host");
      }
      let layer = el.querySelector(":scope > .hydro-spot-layer");
      if (!layer) {
        layer = document.createElement("i");
        layer.className = "hydro-spot-layer";
        layer.setAttribute("aria-hidden", "true");
        el.appendChild(layer);
      }
      spotHosts.add(el);
    };

    const attachTilt = (card) => {
      if (!cfg.cardHover || !card || tiltBound.has(card)) return;
      tiltBound.add(card);
      card.classList.add("hydro-tilt-spring");

      const isPrimary = card.hasAttribute("data-tilt-card");
      const isSticker = card.classList.contains("hydro-home-sticker");
      const isSidebar = card.classList.contains("hydro-sidebar-card");
      const isAsidePanel = card.classList.contains("hydro-post-panel") || card.classList.contains("hydro-portfolio-detail-aside") || card.classList.contains("hydro-auth-atmosphere");
      const maxDeg = isSticker ? 8.5 : isPrimary ? 5.6 : isSidebar ? 4.2 : isAsidePanel ? 2.6 : 2.8;
      const liftPx = isSticker ? -6 : isPrimary ? -8 : isSidebar ? -5.5 : isAsidePanel ? -3.5 : -4;
      const hoverScale = isSticker ? 1.055 : isPrimary ? 1.018 : isSidebar ? 1.014 : 1.008;

      let rect = null;
      let rectGen = -1;
      let hovered = false;
      let rafId = 0;
      let lastTs = 0;

      const cur = { rx: 0, ry: 0, lift: 0, scale: 1, gx: 50, gy: 50 };
      const tgt = { rx: 0, ry: 0, lift: 0, scale: 1, gx: 50, gy: 50 };

      const tick = (now) => {
        rafId = 0;
        const dt = lastTs > 0 ? clamp((now - lastTs) / 1000, 0.001, 0.05) : 1 / 60;
        lastTs = now;
        const spd = hovered ? 11.5 : 8.5;
        cur.rx = damp(cur.rx, tgt.rx, spd, dt);
        cur.ry = damp(cur.ry, tgt.ry, spd, dt);
        cur.lift = damp(cur.lift, tgt.lift, spd, dt);
        cur.scale = damp(cur.scale, tgt.scale, spd, dt);
        cur.gx = damp(cur.gx, tgt.gx, spd, dt);
        cur.gy = damp(cur.gy, tgt.gy, spd, dt);

        card.style.setProperty("--hydro-card-tilt-x", `${cur.rx.toFixed(3)}deg`);
        card.style.setProperty("--hydro-card-tilt-y", `${cur.ry.toFixed(3)}deg`);
        card.style.setProperty("--hydro-card-lift", `${cur.lift.toFixed(2)}px`);
        card.style.setProperty("--hydro-card-scale", cur.scale.toFixed(4));

        const layer = card.querySelector(":scope > .hydro-spot-layer");
        if (layer) {
          layer.style.setProperty("--hm-gx", `${cur.gx.toFixed(1)}%`);
          layer.style.setProperty("--hm-gy", `${cur.gy.toFixed(1)}%`);
        }

        const settled =
          Math.abs(tgt.rx - cur.rx) < 0.025 &&
          Math.abs(tgt.ry - cur.ry) < 0.025 &&
          Math.abs(tgt.lift - cur.lift) < 0.05 &&
          Math.abs(tgt.scale - cur.scale) < 0.0004;

        if (!settled) {
          rafId = requestAnimationFrame(tick);
        } else {
          lastTs = 0;
          if (!hovered) {
            card.style.setProperty("--hydro-card-tilt-x", "0deg");
            card.style.setProperty("--hydro-card-tilt-y", "0deg");
            card.style.setProperty("--hydro-card-lift", "0px");
            card.style.setProperty("--hydro-card-scale", "1");
          }
        }
      };

      const kick = () => {
        if (!rafId) rafId = requestAnimationFrame(tick);
      };

      card.addEventListener("pointerenter", (e) => {
        if (e.pointerType && e.pointerType !== "mouse") return;
        rect = card.getBoundingClientRect();
        rectGen = scrollGen;
        hovered = true;
        card.classList.add("is-hydro-card-hovered");
        tgt.lift = liftPx;
        tgt.scale = hoverScale;
        kick();
      });

      card.addEventListener(
        "pointermove",
        (e) => {
          if (!hovered || (e.pointerType && e.pointerType !== "mouse")) return;
          if (isSticker || !rect || rectGen !== scrollGen) {
            rect = card.getBoundingClientRect();
            rectGen = scrollGen;
          }
          if (rect.width <= 0 || rect.height <= 0) return;
          const nx = clamp((e.clientX - rect.left) / rect.width, 0, 1);
          const ny = clamp((e.clientY - rect.top) / rect.height, 0, 1);
          tgt.rx = (0.5 - ny) * maxDeg * 2;
          tgt.ry = (nx - 0.5) * maxDeg * 2;
          tgt.gx = 100 - nx * 100;
          tgt.gy = 100 - ny * 100;
          kick();
        },
        { passive: true }
      );

      card.addEventListener("pointerleave", () => {
        hovered = false;
        rect = null;
        rectGen = -1;
        card.classList.remove("is-hydro-card-hovered");
        tgt.rx = 0;
        tgt.ry = 0;
        tgt.lift = 0;
        tgt.scale = 1;
        tgt.gx = 50;
        tgt.gy = 50;
        kick();
      });
    };

    const scan = (scope = document) => {
      scope.querySelectorAll(SPOTLIGHT_SELECTOR).forEach(attachSpot);
      if (cfg.cardHover) {
        scope.querySelectorAll(TILT_SELECTOR).forEach(attachTilt);
      }
    };

    scan();

    // Global proximity spotlight tracker (lights adjacent card edges within 90px)
    let mx = -9999;
    let my = -9999;
    let spotRaf = 0;
    const PROXIMITY = 90;

    const updateSpots = () => {
      spotRaf = 0;
      const vh = window.innerHeight;
      spotHosts.forEach((el) => {
        if (!el.isConnected) {
          spotHosts.delete(el);
          return;
        }
        const layer = el.querySelector(":scope > .hydro-spot-layer");
        if (!layer) return;
        // 滚动图标墙仅对当前悬停（已暂停）列内的卡片亮起近场微光，避免相邻滚动列带走静态残留光斑
        if (el.classList.contains("hydro-home-sticker") && !el.closest(".hydro-sticker-v2__col:hover")) {
          if (layer.dataset.hmOn === "1") {
            layer.dataset.hmOn = "0";
            layer.style.setProperty("--hm-so", "0");
          }
          return;
        }
        const r = el.getBoundingClientRect();
        if (r.bottom < -PROXIMITY || r.top > vh + PROXIMITY || r.width === 0) {
          if (layer.dataset.hmOn === "1") {
            layer.dataset.hmOn = "0";
            layer.style.setProperty("--hm-so", "0");
          }
          return;
        }
        const near =
          mx >= r.left - PROXIMITY &&
          mx <= r.right + PROXIMITY &&
          my >= r.top - PROXIMITY &&
          my <= r.bottom + PROXIMITY;
        if (near) {
          layer.dataset.hmOn = "1";
          layer.style.setProperty("--hm-sx", `${(mx - r.left).toFixed(1)}px`);
          layer.style.setProperty("--hm-sy", `${(my - r.top).toFixed(1)}px`);
          layer.style.setProperty("--hm-so", "1");
        } else if (layer.dataset.hmOn === "1") {
          layer.dataset.hmOn = "0";
          layer.style.setProperty("--hm-so", "0");
        }
      });
    };

    window.addEventListener(
      "pointermove",
      (e) => {
        if (e.pointerType && e.pointerType !== "mouse") return;
        mx = e.clientX;
        my = e.clientY;
        if (!spotRaf) spotRaf = requestAnimationFrame(updateSpots);
      },
      { passive: true }
    );

    const clearSpots = () => {
      mx = -9999;
      my = -9999;
      spotHosts.forEach((el) => {
        const layer = el.querySelector(":scope > .hydro-spot-layer");
        if (layer && layer.dataset.hmOn === "1") {
          layer.dataset.hmOn = "0";
          layer.style.setProperty("--hm-so", "0");
        }
      });
    };
    window.addEventListener("pointerout", (e) => {
      if (e.relatedTarget === null) clearSpots();
    });
    window.addEventListener("blur", clearSpots);

    // Watch async containers (Steam game grid, GameHub non-Steam grid, Hitokoto gallery)
    const asyncHosts = document.querySelectorAll(
      ".hydro-steam-lib-grid, .hydro-steam-recent-grid, .hydro-gh-grid, .hydro-gh-custom-grid, .hydro-hk-grid"
    );
    if (asyncHosts.length && "MutationObserver" in window) {
      const mo = new MutationObserver((muts) => {
        for (const m of muts) {
          m.addedNodes.forEach((n) => {
            if (n instanceof Element) {
              if (n.matches(SPOTLIGHT_SELECTOR)) attachSpot(n);
              if (cfg.cardHover && n.matches(TILT_SELECTOR)) attachTilt(n);
              scan(n);
            }
          });
        }
      });
      asyncHosts.forEach((h) => mo.observe(h, { childList: true, subtree: true }));
    }
  }

  /* ========================================================================
     5. 导航滑动流体胶囊 + 轻磁吸按钮
     ======================================================================== */
  function initFluidNavAndMagnetic() {
    if (!cfg.nav || !finePointerMQ.matches) return;

    const header = document.querySelector(".hydro-nav");
    const navLinks = header?.querySelector(".hydro-nav__links");

    if (navLinks) {
      const items = Array.from(navLinks.querySelectorAll(":scope > a, :scope > .hydro-dropdown > a"));
      if (items.length > 0) {
        const pill = document.createElement("span");
        pill.className = "hydro-nav-pill is-instant";
        pill.setAttribute("aria-hidden", "true");
        navLinks.prepend(pill);

        const normPath = (href) => {
          try {
            const u = new URL(href, window.location.origin);
            if (u.origin !== window.location.origin) return null;
            return u.pathname.replace(/\/+$/, "") || "/";
          } catch {
            return null;
          }
        };

        const curPath = window.location.pathname.replace(/\/+$/, "") || "/";
        let activeLink = null;
        let bestLen = -1;
        items.forEach((a) => {
          const p = normPath(a.getAttribute("href"));
          if (!p) return;
          const exact = p === curPath;
          const prefix = p !== "/" && curPath.startsWith(p + "/");
          if ((exact || prefix) && p.length > bestLen) {
            bestLen = p.length;
            activeLink = a;
          }
        });
        if (activeLink) activeLink.classList.add("is-hydro-nav-active");

        const movePill = (target, instant = false) => {
          if (!target) {
            pill.style.setProperty("--pill-o", "0");
            return;
          }
          if (header.dataset.hydroNavMeasuring === "1") return;
          const navRect = navLinks.getBoundingClientRect();
          const r = target.getBoundingClientRect();
          if (navRect.width === 0 || r.width === 0) return;

          if (instant) pill.classList.add("is-instant");
          const padX = 11;
          pill.style.setProperty("--pill-x", `${(r.left - navRect.left - padX).toFixed(1)}px`);
          pill.style.setProperty("--pill-w", `${(r.width + padX * 2).toFixed(1)}px`);
          pill.style.setProperty("--pill-o", "1");
          if (instant) {
            requestAnimationFrame(() => pill.classList.remove("is-instant"));
          }
        };

        let hoveredLink = null;
        items.forEach((a) => {
          a.addEventListener("pointerenter", () => {
            hoveredLink = a;
            pill.classList.add("is-hovering");
            movePill(a, false);
          });
          a.addEventListener("focus", () => {
            hoveredLink = a;
            pill.classList.add("is-hovering");
            movePill(a, false);
          });
        });

        const resetPill = () => {
          hoveredLink = null;
          pill.classList.remove("is-hovering");
          if (activeLink) movePill(activeLink, false);
          else pill.style.setProperty("--pill-o", "0");
        };

        navLinks.addEventListener("pointerleave", resetPill);
        navLinks.addEventListener("focusout", (e) => {
          if (!navLinks.contains(e.relatedTarget)) resetPill();
        });

        const reposition = () => movePill(hoveredLink || activeLink, true);
        if (activeLink) {
          requestAnimationFrame(() => movePill(activeLink, true));
        }

        if ("ResizeObserver" in window) {
          new ResizeObserver(() => {
            if (header.dataset.hydroNavMeasuring === "1") return;
            reposition();
          }).observe(navLinks);
        }
        const navClassObs = new MutationObserver(() => {
          if (header.dataset.hydroNavMeasuring === "1") return;
          if (!header.classList.contains("is-nav-morphing")) {
            requestAnimationFrame(reposition);
          }
        });
        navClassObs.observe(header, { attributes: true, attributeFilter: ["class"] });
        document.fonts?.ready?.then(() => requestAnimationFrame(reposition));
        document.fonts?.addEventListener?.("loadingdone", () => requestAnimationFrame(reposition));
        window.addEventListener("resize", reposition, { passive: true });
      }
    }

    // Subtle magnetic pull on tactile buttons/icons
    const MAG_SELECTOR = [
      ".hydro-nav__actions .hydro-icon-button",
      ".hydro-sp2__social-btn",
      ".hydro-steam-action",
      ".hydro-hk-btn",
      ".hydro-fab-trigger",
      ".hydro-back-to-top",
      ".hydro-pill-link",
      ".hydro-hm-step-btn",
    ].join(",");

    document.querySelectorAll(MAG_SELECTOR).forEach((el) => {
      if (el.dataset.hydroMag === "1") return;
      el.dataset.hydroMag = "1";
      const strength = el.classList.contains("hydro-icon-button") || el.classList.contains("hydro-sp2__social-btn") ? 4.2 : 3.4;

      el.addEventListener("pointerenter", () => el.classList.add("is-mag-active"));
      el.addEventListener(
        "pointermove",
        (e) => {
          if (e.pointerType && e.pointerType !== "mouse") return;
          const r = el.getBoundingClientRect();
          if (!r.width || !r.height) return;
          const dx = clamp((e.clientX - (r.left + r.width / 2)) / (r.width / 2), -1, 1);
          const dy = clamp((e.clientY - (r.top + r.height / 2)) / (r.height / 2), -1, 1);
          el.style.translate = `${(dx * strength).toFixed(2)}px ${(dy * strength).toFixed(2)}px`;
        },
        { passive: true }
      );
      el.addEventListener("pointerleave", () => {
        el.classList.remove("is-mag-active");
        el.style.translate = "";
      });
    });
  }

  /* ========================================================================
     6. 预设专属光标：hydro-ripple 阻尼水环 / star-chart 全站语义胶囊
     ======================================================================== */
  function initPresetCursor() {
    if (!finePointerMQ.matches || !document.body) return;

    const INTERACTIVE_SEL =
      'a, button, [role="button"], .hydro-hm-cell:not(.is-pad), .hydro-home-sticker, .hydro-card, .hydro-steam-card, .hydro-portfolio-card, summary';
    const PROSE_SEL = "p, textarea, input, pre, code, .hydro-post-prose li";

    if (cfg.preset === "hydro-ripple") {
      const ring = document.createElement("div");
      ring.className = "hydro-follow-ring";
      ring.setAttribute("aria-hidden", "true");
      document.body.appendChild(ring);

      let x = -100;
      let y = -100;
      let tx = -100;
      let ty = -100;
      let visible = false;
      let rafId = 0;
      let lastTs = 0;

      const tick = (now) => {
        rafId = 0;
        const dt = lastTs > 0 ? clamp((now - lastTs) / 1000, 0.001, 0.05) : 1 / 60;
        lastTs = now;
        x = damp(x, tx, 13.5, dt);
        y = damp(y, ty, 13.5, dt);
        ring.style.transform = `translate3d(${x.toFixed(1)}px, ${y.toFixed(1)}px, 0) translate(-50%, -50%)`;
        if (visible && (Math.abs(tx - x) > 0.25 || Math.abs(ty - y) > 0.25)) {
          rafId = requestAnimationFrame(tick);
        } else {
          lastTs = 0;
        }
      };

      window.addEventListener(
        "pointermove",
        (e) => {
          if (e.pointerType && e.pointerType !== "mouse") return;
          tx = e.clientX;
          ty = e.clientY;
          if (!visible) {
            x = tx;
            y = ty;
            visible = true;
            ring.classList.add("is-visible");
          }
          const catCursor = document.querySelector("[data-hydro-cursor].is-visible");
          ring.classList.toggle("is-hidden", Boolean(catCursor));

          const target = e.target instanceof Element ? e.target : null;
          const isInteractive = Boolean(target?.closest(INTERACTIVE_SEL));
          const isProse = !isInteractive && Boolean(target?.closest(PROSE_SEL));
          ring.classList.toggle("is-hover", isInteractive);
          ring.classList.toggle("is-muted", isProse);

          if (!rafId) rafId = requestAnimationFrame(tick);
        },
        { passive: true }
      );

      window.addEventListener("pointerdown", () => ring.classList.add("is-down"), { passive: true });
      window.addEventListener("pointerup", () => ring.classList.remove("is-down"), { passive: true });
      const hide = () => {
        visible = false;
        ring.classList.remove("is-visible", "is-down");
      };
      window.addEventListener("pointerout", (e) => {
        if (e.relatedTarget === null) hide();
      });
      window.addEventListener("blur", hide);
    }

    if (cfg.preset === "star-chart") {
      const pill = document.createElement("div");
      pill.className = "hydro-smart-cursor";
      pill.setAttribute("aria-hidden", "true");
      pill.innerHTML = '<span class="hydro-smart-cursor__label"></span>';
      document.body.appendChild(pill);
      const labelEl = pill.firstElementChild;

      let x = -100;
      let y = -100;
      let tx = -100;
      let ty = -100;
      let visible = false;
      let rafId = 0;
      let currentLabel = "";

      const getContextLabel = (target) => {
        if (!target) return "";
        if (target.closest(".hydro-card, .hydro-list-card, .hydro-archive__item, .hydro-post-related-card")) {
          return "READ";
        }
        if (target.closest(".hydro-gh-card, .hydro-gh-custom-card")) {
          return "GAME";
        }
        if (target.closest(".hydro-steam-card, .hydro-hm-hero-card, .hydro-hm-game-card, .hydro-steam-spotlight")) {
          return "STEAM";
        }
        if (target.closest(".hydro-portfolio-card, .hydro-portfolio-featured-card")) {
          return "VIEW";
        }
        if (target.closest(".hydro-category-slice, .hydro-category-row, a.hydro-home-sticker")) {
          return "OPEN";
        }
        if (target.closest(".hydro-home-poster__eyebrow, [data-hydro-hitokoto-copy], [data-hydro-copy-author-url]")) {
          return "COPY";
        }
        if (target.closest(".hydro-sp2__tags span, .hydro-sidebar-profile__mark")) {
          return "INFO";
        }
        if (target.closest(".hydro-post-prose img, [data-lightbox-trigger]")) {
          return "ZOOM";
        }
        const anchor = target.closest("a[href]");
        if (anchor && (anchor.target === "_blank" || /^https?:\/\//i.test(anchor.getAttribute("href") || ""))) {
          try {
            if (new URL(anchor.href).origin !== window.location.origin) return "EXT ↗";
          } catch {}
        }
        return "";
      };

      let lastPillTs = 0;
      const tick = (now) => {
        rafId = 0;
        const dt = lastPillTs > 0 ? clamp((now - lastPillTs) / 1000, 0.001, 0.05) : 1 / 60;
        lastPillTs = now;
        x = damp(x, tx, 16, dt);
        y = damp(y, ty, 16, dt);
        pill.style.transform = `translate3d(${x.toFixed(1)}px, ${y.toFixed(1)}px, 0) translate(14px, 14px)`;
        if (visible && (Math.abs(tx - x) > 0.25 || Math.abs(ty - y) > 0.25)) {
          rafId = requestAnimationFrame(tick);
        } else {
          lastPillTs = 0;
        }
      };

      window.addEventListener(
        "pointermove",
        (e) => {
          if (e.pointerType && e.pointerType !== "mouse") return;
          tx = e.clientX;
          ty = e.clientY;
          if (!visible) {
            x = tx;
            y = ty;
            visible = true;
            pill.classList.add("is-visible");
          }

          const target = e.target instanceof Element ? e.target : null;
          const nextLabel = getContextLabel(target);
          if (nextLabel !== currentLabel) {
            currentLabel = nextLabel;
            labelEl.textContent = nextLabel;
            pill.classList.toggle("has-label", Boolean(nextLabel));
          }
          const isMuted = !nextLabel && Boolean(target?.closest("textarea, input, .hydro-post-prose p"));
          pill.classList.toggle("is-muted", isMuted);

          if (!rafId) rafId = requestAnimationFrame(tick);
        },
        { passive: true }
      );

      const hide = () => {
        visible = false;
        pill.classList.remove("is-visible");
      };
      window.addEventListener("pointerout", (e) => {
        if (e.relatedTarget === null) hide();
      });
      window.addEventListener("blur", hide);
    }
  }

  /* ========================================================================
     7. 统一滚动阶梯渐显 + 关键数字平滑递增 + 文章阅读进度丝带
     ======================================================================== */
  function initScrollRevealAndMetrics() {
    if (!cfg.transitions) return;

    // 7A. Post Reading Progress Ribbon
    const prose = document.querySelector(".hydro-post-prose");
    if (prose && document.body) {
      const barWrap = document.createElement("div");
      barWrap.className = "hydro-read-progress";
      barWrap.setAttribute("aria-hidden", "true");
      barWrap.innerHTML = '<div class="hydro-read-progress__bar"></div>';
      document.body.appendChild(barWrap);
      const bar = barWrap.firstElementChild;

      let pRaf = 0;
      const syncProgress = () => {
        pRaf = 0;
        const rect = prose.getBoundingClientRect();
        const vh = Math.max(window.innerHeight, 1);
        const total = Math.max(1, rect.height - vh * 0.65);
        const passed = vh * 0.22 - rect.top;
        const p = clamp(passed / total, 0, 1);
        bar.style.setProperty("--read-p", p.toFixed(4));
        barWrap.classList.toggle("is-active", window.scrollY > 36 && p > 0.002);
      };
      const onScroll = () => {
        if (!pRaf) pRaf = requestAnimationFrame(syncProgress);
      };
      window.addEventListener("scroll", onScroll, { passive: true });
      window.addEventListener("resize", onScroll, { passive: true });
      syncProgress();
    }

    // 7B. Unified Scroll Stagger Reveal (complements existing [data-reveal-section])
    const REVEAL_SEL = [
      ".hydro-sidebar-card",
      ".hydro-steam-surface",
      ".hydro-steam-card",
      ".hydro-gh-card",
      ".hydro-gh-custom-card",
      ".hydro-portfolio-card",
      ".hydro-portfolio-featured-card",
      ".hydro-portfolio-overview > div",
      ".hydro-archive__month",
      ".hydro-category-row",
      ".hydro-hk-card",
      ".hydro-about-link",
      ".hydro-author-quick-card",
      ".hydro-author-index-list",
      ".hydro-post-related-card",
    ].join(",");

    const CURTAIN_SEL = ".hydro-portfolio-card, .hydro-steam-card, .hydro-portfolio-featured-card";
    const observed = new WeakSet();
    let io = null;

    const revealEl = (el, delayMs = 0) => {
      if (!el || !el.classList.contains("hydro-sr-pending")) return;
      el.style.setProperty("--sr-delay", `${delayMs}ms`);
      el.classList.add("hydro-sr-in");
      el.classList.remove("hydro-sr-pending");
      setTimeout(() => {
        el.classList.remove("hydro-sr-in");
        el.style.removeProperty("--sr-delay");
      }, 950 + delayMs);
    };

    if ("IntersectionObserver" in window) {
      io = new IntersectionObserver(
        (entries) => {
          let batch = 0;
          entries.forEach((entry) => {
            if (!entry.isIntersecting) return;
            io.unobserve(entry.target);
            revealEl(entry.target, Math.min(batch * 52, 260));
            batch++;
          });
        },
        { rootMargin: "0px 0px -32px 0px", threshold: 0.04 }
      );
    }

    const registerReveal = (el, idxInBatch = 0) => {
      if (!el || observed.has(el) || el.closest("[data-reveal-section]")) return;
      observed.add(el);
      const r = el.getBoundingClientRect();
      // Only defer items below initial fold (or animate newly injected grids smoothly)
      if (r.top > window.innerHeight * 0.94 && io) {
        el.classList.add("hydro-sr-pending");
        if (cfg.preset === "star-chart" && el.matches(CURTAIN_SEL)) {
          el.classList.add("hydro-sr-curtain");
        }
        io.observe(el);
        // Hard anti-blank safety fallback
        setTimeout(() => {
          if (el.classList.contains("hydro-sr-pending")) {
            const nr = el.getBoundingClientRect();
            if (nr.top < window.innerHeight + 120) revealEl(el, 0);
          }
        }, 1600);
      } else if (idxInBatch > 0 && el.matches(".hydro-steam-card, .hydro-hk-card")) {
        el.classList.add("hydro-sr-pending");
        requestAnimationFrame(() => revealEl(el, Math.min(idxInBatch * 36, 220)));
      }
    };

    document.querySelectorAll(REVEAL_SEL).forEach((el) => registerReveal(el, 0));

    // Observe async card grids (Steam library / GameHub / Hitokoto cards)
    const asyncGrids = document.querySelectorAll(".hydro-steam-lib-grid, .hydro-gh-grid, .hydro-gh-custom-grid, .hydro-hk-grid");
    if (asyncGrids.length && "MutationObserver" in window) {
      const mo = new MutationObserver((muts) => {
        let idx = 0;
        muts.forEach((m) => {
          m.addedNodes.forEach((n) => {
            if (n instanceof Element && n.matches(REVEAL_SEL)) {
              registerReveal(n, ++idx);
            }
          });
        });
      });
      asyncGrids.forEach((g) => mo.observe(g, { childList: true }));
    }

    // 7C. Animated Number Count-Up (static + async Steam stats)
    const METRIC_SEL = [
      ".hydro-archive-hero__meta dd",
      ".hydro-categories-hero__meta dd",
      ".hydro-tags-hero__meta dd",
      ".hydro-about-page__stats dd",
      ".hydro-portfolio-overview strong",
      ".hydro-steam-metrics dd",
      ".hydro-steam-metrics strong",
      ".hydro-steam-heatmap__chip strong",
    ].join(",");

    const animateMetric = (el) => {
      if (!el || el.dataset.hmAnimating === "1") return;
      const raw = el.textContent.trim();
      if (!raw || el.dataset.hmCounted === raw) return;
      if (/^\d{4}[-/.]/.test(raw) || raw.includes(":")) return;
      const m = raw.match(/^([^\d-]*?)([\d,]+(?:\.\d+)?)(.*)$/);
      if (!m) return;
      const prefix = m[1];
      const numStr = m[2];
      const suffix = m[3];
      const target = Number(numStr.replaceAll(",", ""));
      if (!Number.isFinite(target) || target <= 0) return;

      el.dataset.hmCounted = raw;
      el.dataset.hmAnimating = "1";
      const hasComma = numStr.includes(",");
      const decimals = numStr.includes(".") ? numStr.split(".")[1].length : 0;
      const start = performance.now();
      const duration = clamp(560 + Math.log10(target + 1) * 140, 560, 980);

      const fmt = (val) => {
        const fixed = decimals > 0 ? val.toFixed(decimals) : String(Math.round(val));
        if (!hasComma) return fixed;
        const [intPart, fracPart] = fixed.split(".");
        const commaInt = intPart.replace(/\B(?=(\d{3})+(?!\d))/g, ",");
        return fracPart != null ? `${commaInt}.${fracPart}` : commaInt;
      };

      const step = (now) => {
        const p = clamp((now - start) / duration, 0, 1);
        const eased = 1 - Math.pow(1 - p, 4);
        el.textContent = `${prefix}${fmt(target * eased)}${suffix}`;
        if (p < 1) {
          requestAnimationFrame(step);
        } else {
          el.textContent = raw;
          delete el.dataset.hmAnimating;
        }
      };
      requestAnimationFrame(step);
    };

    const metricIO =
      "IntersectionObserver" in window
        ? new IntersectionObserver(
            (entries) => {
              entries.forEach((e) => {
                if (e.isIntersecting) {
                  metricIO.unobserve(e.target);
                  animateMetric(e.target);
                }
              });
            },
            { threshold: 0.25 }
          )
        : null;

    const bindMetrics = () => {
      document.querySelectorAll(METRIC_SEL).forEach((el) => {
        if (metricIO) metricIO.observe(el);
        else animateMetric(el);
      });
    };
    bindMetrics();

    // Watch async Steam metric updates
    const steamStats = document.querySelectorAll(".hydro-steam-metrics, .hydro-steam-heatmap__chips");
    if (steamStats.length && "MutationObserver" in window) {
      const smo = new MutationObserver(() => {
        document.querySelectorAll(METRIC_SEL).forEach((el) => {
          const r = el.getBoundingClientRect();
          if (r.top < window.innerHeight && r.bottom > 0) animateMetric(el);
        });
      });
      steamStats.forEach((s) => smo.observe(s, { childList: true, subtree: true, characterData: true }));
    }
  }

  /* ========================================================================
     8. 微互动细节：按钮点击水波、贴纸墙滚速张力（hydro-ripple）、眉标轻解码（star-chart）
     ======================================================================== */
  function initMicroInteractions() {
    // 8A. Button Micro-Ripple
    if (cfg.clickRipple) {
      const RIPPLE_BTN_SEL = ".hydro-steam-action, .hydro-steam-pill, .hydro-hk-btn, .hydro-pill-link";
      document.addEventListener(
        "pointerdown",
        (e) => {
          if (e.pointerType === "mouse" && e.button !== 0) return;
          const btn = e.target instanceof Element ? e.target.closest(RIPPLE_BTN_SEL) : null;
          if (!btn) return;
          btn.classList.add("hydro-btn-ripple-host");
          const r = btn.getBoundingClientRect();
          const wave = document.createElement("span");
          wave.className = "hydro-btn-ripple-wave";
          const size = Math.max(r.width, r.height) * 2.1;
          wave.style.width = `${size}px`;
          wave.style.height = `${size}px`;
          wave.style.left = `${e.clientX - r.left}px`;
          wave.style.top = `${e.clientY - r.top}px`;
          btn.appendChild(wave);
          wave.addEventListener("animationend", () => wave.remove(), { once: true });
        },
        { passive: true }
      );
    }

    // 8B. Sticker Marquee Scroll-Velocity Tension (hydro-ripple preset)
    if (cfg.preset === "hydro-ripple") {
      const tracks = Array.from(document.querySelectorAll(".hydro-sticker-v2__track"));
      if (tracks.length) {
        let lastY = window.scrollY;
        let boost = 0;
        let mRaf = 0;
        let lastRateTs = 0;

        const syncRate = (now) => {
          mRaf = 0;
          const dt = lastRateTs > 0 ? clamp((now - lastRateTs) / 1000, 0.001, 0.05) : 1 / 60;
          lastRateTs = now;
          boost *= Math.pow(0.9, dt * 60);
          const rate = boost < 0.03 ? 1 : 1 + boost;
          tracks.forEach((tr) => {
            if (typeof tr.getAnimations === "function") {
              tr.getAnimations().forEach((anim) => {
                anim.playbackRate = rate;
              });
            }
          });
          if (boost >= 0.03) mRaf = requestAnimationFrame(syncRate);
          else lastRateTs = 0;
        };

        window.addEventListener(
          "scroll",
          () => {
            const dy = Math.abs(window.scrollY - lastY);
            lastY = window.scrollY;
            if (dy > 1) {
              boost = clamp(boost + dy * 0.016, 0, 1.35);
              if (!mRaf) mRaf = requestAnimationFrame(syncRate);
            }
          },
          { passive: true }
        );
      }
    }

    // 8C. Monospace Eyebrow Scramble on Hover (star-chart preset)
    if (cfg.preset === "star-chart" && finePointerMQ.matches) {
      const CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789/·";
      const EYEBROW_SEL =
        ".hydro-steam-eyebrow, .hydro-home-poster__eyebrow, .hydro-archive-hero__kicker, .hydro-list-hero > .hydro-container > p";

      document.querySelectorAll(EYEBROW_SEL).forEach((el) => {
        const orig = el.textContent.trim();
        if (!orig || orig.length > 34 || !/^[\x20-\x7E·\s]+$/.test(orig)) return;
        let running = false;
        el.addEventListener("pointerenter", () => {
          if (running) return;
          running = true;
          const start = performance.now();
          const dur = 260;
          const step = (now) => {
            const p = clamp((now - start) / dur, 0, 1);
            const revealCount = Math.floor(p * orig.length);
            let out = "";
            for (let i = 0; i < orig.length; i++) {
              const ch = orig[i];
              if (i < revealCount || ch === " " || ch === "/") out += ch;
              else out += CHARS[Math.floor(Math.random() * CHARS.length)];
            }
            el.textContent = out;
            if (p < 1) requestAnimationFrame(step);
            else {
              el.textContent = orig;
              running = false;
            }
          };
          requestAnimationFrame(step);
        });
      });
    }
  }

  /* ========================================================================
     9. 全站非选中微交互反馈（个人标签气泡、统计快跳、轻言一键复制、徽标彩蛋、下滑引导、眉标复制）
     ======================================================================== */
  function initHomepageTactileUX() {
    if (!document.body) return;

    const copyText = async (text) => {
      if (!text) return false;
      try {
        if (navigator.clipboard && window.isSecureContext) {
          await navigator.clipboard.writeText(text);
          return true;
        }
      } catch {}
      try {
        const ta = document.createElement("textarea");
        ta.value = text;
        ta.setAttribute("readonly", "");
        ta.style.cssText = "position:fixed;left:-9999px;top:-9999px;opacity:0;";
        document.body.appendChild(ta);
        ta.select();
        const ok = document.execCommand("copy");
        ta.remove();
        return ok;
      } catch {
        return false;
      }
    };

    const smoothJump = (targetSel) => {
      const target = document.querySelector(targetSel);
      if (!target) return false;
      const lenis = typeof window.getLenis === "function" ? window.getLenis() : null;
      if (lenis && typeof lenis.scrollTo === "function") {
        lenis.scrollTo(target, { offset: -76 });
      } else {
        target.scrollIntoView({ behavior: reducedMotionMQ.matches ? "auto" : "smooth", block: "start" });
      }
      return true;
    };

    const retriggerClass = (el, cls, ms = 720) => {
      if (!el) return;
      el.classList.remove(cls);
      void el.offsetWidth;
      el.classList.add(cls);
      window.clearTimeout(el._hydroAnimTimer);
      el._hydroAnimTimer = window.setTimeout(() => el.classList.remove(cls), ms);
    };

    // Reusable floating glass micro-tip (fixed on body so 3D cards & overflow never clip it)
    let tipEl = null;
    let tipTimer = 0;
    let currentAnchor = null;

    const hideMicroTip = () => {
      window.clearTimeout(tipTimer);
      currentAnchor = null;
      if (tipEl) tipEl.classList.remove("is-visible");
    };

    const showMicroTip = (anchor, text, opts = {}) => {
      if (!anchor || !text) return;
      currentAnchor = anchor;
      if (!tipEl) {
        tipEl = document.createElement("div");
        tipEl.className = "hydro-micro-tip";
        tipEl.setAttribute("role", "status");
        tipEl.setAttribute("aria-live", "polite");
        document.body.appendChild(tipEl);
        window.addEventListener("scroll", hideMicroTip, { passive: true });
        window.addEventListener("resize", hideMicroTip, { passive: true });
        document.addEventListener("pointerdown", (ev) => {
          if (
            tipEl &&
            tipEl.classList.contains("is-visible") &&
            !tipEl.contains(ev.target) &&
            !currentAnchor?.contains?.(ev.target)
          ) {
            hideMicroTip();
          }
        });
      }

      tipEl.textContent = "";
      const dot = document.createElement("span");
      dot.className = "hydro-micro-tip__dot";
      dot.setAttribute("aria-hidden", "true");
      tipEl.appendChild(dot);

      const span = document.createElement("span");
      span.className = "hydro-micro-tip__text";
      span.textContent = text;
      tipEl.appendChild(span);

      const hasLink = Boolean(opts.href && opts.linkLabel);
      tipEl.classList.toggle("has-action", hasLink);
      if (hasLink) {
        const a = document.createElement("a");
        a.className = "hydro-micro-tip__link";
        a.href = opts.href;
        a.textContent = opts.linkLabel;
        tipEl.appendChild(a);
      }

      if (opts.accentRgb) {
        tipEl.style.setProperty("--tip-accent-rgb", opts.accentRgb);
      } else {
        tipEl.style.removeProperty("--tip-accent-rgb");
      }

      const r = anchor.getBoundingClientRect();
      const tipW = tipEl.offsetWidth || 160;
      const tipH = tipEl.offsetHeight || 34;
      const halfW = Math.max(80, tipW / 2);
      const cx = clamp(r.left + r.width / 2, halfW + 12, window.innerWidth - halfW - 12);
      const placeBelow = r.top < 68;
      const topY = placeBelow ? r.bottom + 10 : Math.max(12, r.top - tipH - 10);

      tipEl.classList.toggle("is-below", placeBelow);
      tipEl.style.left = `${cx.toFixed(1)}px`;
      tipEl.style.top = `${topY.toFixed(1)}px`;
      tipEl.classList.remove("is-visible");
      void tipEl.offsetWidth;
      tipEl.classList.add("is-visible");

      window.clearTimeout(tipTimer);
      tipTimer = window.setTimeout(hideMicroTip, opts.duration || (hasLink ? 3800 : 2500));
    };

    const bindClickable = (el, label, handler) => {
      if (!el || el.dataset.hydroTactileBound === "1") return;
      el.dataset.hydroTactileBound = "1";
      if (!el.hasAttribute("tabindex") && el.tagName !== "BUTTON" && el.tagName !== "A") {
        el.setAttribute("tabindex", "0");
        el.setAttribute("role", "button");
      }
      if (label && !el.getAttribute("title")) {
        el.setAttribute("title", label);
      }
      el.addEventListener("click", (e) => handler(e, el));
      el.addEventListener("keydown", (e) => {
        if (e.key === "Enter" || e.key === " ") {
          e.preventDefault();
          handler(e, el);
        }
      });
    };

    // 9A. Hero "向下滚动" -> 平滑滚动至最新文章区
    document.querySelectorAll(".hydro-scroll-hint").forEach((hint) => {
      bindClickable(hint, "跳转到最新文章", () => {
        if (!smoothJump("#articles")) {
          window.scrollBy({ top: Math.round(window.innerHeight * 0.78), behavior: reducedMotionMQ.matches ? "auto" : "smooth" });
        }
      });
    });

    // 9B. 海报眉标 & 作者通行证眉标 -> 点击复制链接
    document.querySelectorAll(".hydro-home-poster__eyebrow").forEach((eyebrow) => {
      bindClickable(eyebrow, "点击复制站点地址", async () => {
        retriggerClass(eyebrow, "is-chip-pop", 420);
        const ok = await copyText(window.location.origin);
        showMicroTip(eyebrow, ok ? `已复制站点地址 · ${window.location.host}` : window.location.origin);
      });
    });
    document.querySelectorAll("[data-hydro-copy-author-url]").forEach((badge) => {
      bindClickable(badge, "点击复制作者主页链接", async () => {
        retriggerClass(badge, "is-chip-pop", 420);
        const ok = await copyText(window.location.href);
        showMicroTip(badge, ok ? "已复制作者主页地址" : window.location.href);
      });
    });

    // 9C. 侧栏品牌 H 徽标 -> 360° 弹簧旋转 + 氢涟漪彩蛋
    const MARK_NOTES = [
      "荒溯小站 · 氢流运转中",
      "写代码，玩游戏，顺便观察世界",
      "静水流光 · 欢迎常来坐坐",
      "每一行代码都是给未来的便签",
    ];
    let markClicks = 0;
    document.querySelectorAll(".hydro-sidebar-profile__mark").forEach((mark) => {
      mark.removeAttribute("aria-hidden");
      mark.setAttribute("aria-label", "荒溯小站徽标");
      bindClickable(mark, "点一下试试", () => {
        markClicks++;
        retriggerClass(mark, "is-mark-burst", 720);
        const note =
          markClicks === 5
            ? "解锁小彩蛋 · 感谢你的好奇心 ✦"
            : MARK_NOTES[(markClicks - 1) % MARK_NOTES.length];
        showMicroTip(mark, note, {
          accentRgb: markClicks % 2 === 0 ? "var(--hydro-coral-rgb)" : "var(--hydro-teal-rgb)",
        });
      });
    });

    // 9D. 侧栏个人标签 -> 点击弹出个性微语与快捷跳转
    const TAG_PROFILES = [
      { match: /游戏|steam|玩家/i, text: "Steam / 独立游戏 / 叙事冒险常驻", href: "/steam", linkLabel: "去游戏库 ↗" },
      { match: /独立开发|开发|全栈|代码/i, text: "偏爱轻盈、克制、打磨到像素的工具", href: "/portfolio", linkLabel: "作品集 ↗" },
      { match: /ai|工作流|智能/i, text: "让 Agent 接管繁琐，留出思考与创造", href: "/archives", linkLabel: "看笔记 ↗" },
      { match: /开源|折腾|linux|自托管/i, text: "Halo · Linux · 容器化自托管实践", href: "/about", linkLabel: "关于小站 ↗" },
    ];
    document.querySelectorAll(".hydro-sp2__tags span").forEach((chip) => {
      const label = chip.textContent.trim();
      bindClickable(chip, `查看「${label}」`, () => {
        retriggerClass(chip, "is-chip-pop", 420);
        const found = TAG_PROFILES.find((p) => p.match.test(label));
        if (found) {
          showMicroTip(chip, found.text, { href: found.href, linkLabel: found.linkLabel });
        } else {
          showMicroTip(chip, `关于荒溯 · ${label}`);
        }
      });
    });

    // 9E. 侧栏与关于区统计数字 -> 点击平滑跳转或弹出温暖反馈
    const handleStatClick = (item, labelText, valText) => {
      retriggerClass(item, "is-stat-pop", 420);
      if (/文章/.test(labelText)) {
        if (!smoothJump("#articles")) window.location.href = "/archives";
        return;
      }
      if (/分类/.test(labelText)) {
        if (!smoothJump("#categories")) window.location.href = "/categories";
        return;
      }
      if (/访问/.test(labelText)) {
        showMicroTip(item, `感谢每一次停留 · 累计 ${valText} 次访问`);
        return;
      }
      if (/评论/.test(labelText)) {
        showMicroTip(item, `已收获 ${valText} 条留言 · 欢迎去文章底部交流`, { href: "/archives", linkLabel: "挑一篇 ↗" });
        return;
      }
      if (/点赞/.test(labelText)) {
        showMicroTip(item, `已点亮 ${valText} 枚喜欢 · 谢谢你的认可`, { accentRgb: "var(--hydro-coral-rgb)" });
        return;
      }
      showMicroTip(item, `${labelText} · ${valText}`);
    };

    document.querySelectorAll(".hydro-sidebar-profile__stats > div").forEach((row) => {
      const dt = row.querySelector("dt")?.textContent.trim() || "";
      const dd = row.querySelector("dd")?.textContent.trim() || "0";
      const hint = /文章/.test(dt) ? "跳转到最新文章" : `查看${dt}说明`;
      bindClickable(row, hint, () => handleStatClick(row, dt, dd));
    });

    document.querySelectorAll(".hydro-about__stat").forEach((box) => {
      const sp = box.querySelector("span")?.textContent.trim() || "";
      const st = box.querySelector("strong")?.textContent.trim() || "0";
      const hint = /文章/.test(sp) ? "跳转到最新文章" : /分类/.test(sp) ? "跳转到分类目录" : `查看${sp}说明`;
      bindClickable(box, hint, () => handleStatClick(box, sp, st));
    });

    // 9F. 侧栏「此刻轻言」一键复制按钮
    document.querySelectorAll("[data-hydro-hitokoto-copy]").forEach((btn) => {
      if (btn.dataset.hydroCopyBound === "1") return;
      btn.dataset.hydroCopyBound = "1";
      btn.addEventListener("click", async () => {
        const card = btn.closest("[data-hydro-hitokoto-surface]");
        const content = card?.querySelector("[data-hydro-hitokoto-content]")?.textContent?.trim() || "";
        const author = card?.querySelector("[data-hydro-hitokoto-author]")?.textContent?.trim() || "";
        const sourceEl = card?.querySelector("[data-hydro-hitokoto-source]");
        const source = sourceEl && !sourceEl.hidden ? sourceEl.textContent.trim() : "";
        if (!content) return;
        const credit = author ? (source ? ` —— ${author} · ${source}` : ` —— ${author}`) : "";
        const payload = `「${content}」${credit}`;
        const ok = await copyText(payload);
        if (ok) {
          btn.classList.add("is-copied");
          const labelEl = btn.querySelector("[data-copy-label]");
          if (labelEl) labelEl.textContent = "已复制";
          showMicroTip(btn, "已复制这句轻言");
          window.clearTimeout(btn._hydroCopyTimer);
          btn._hydroCopyTimer = window.setTimeout(() => {
            btn.classList.remove("is-copied");
            if (labelEl) labelEl.textContent = "复制";
          }, 1800);
        }
      });
    });

    // 9G. 非外链滚动贴纸卡 -> 点击弹跳与生态名片提示
    document.addEventListener("click", (e) => {
      const sticker = e.target instanceof Element ? e.target.closest("div.hydro-home-sticker") : null;
      if (!sticker) return;
      retriggerClass(sticker, "is-chip-pop", 420);
      const id = sticker.dataset.hydroStickerId || sticker.querySelector("small")?.textContent?.trim() || "";
      const cat = sticker.dataset.hydroStickerCategory || "";
      const accent = sticker.style.getPropertyValue("--sticker-accent-rgb").trim();
      if (id) {
        showMicroTip(sticker, cat ? `${id} · ${cat}` : id, { accentRgb: accent || undefined });
      }
    });

    // 9H. 保障友链提交等遗留 <main> 内弹窗也挂载至 document.body，永不被顶栏遮挡
    document.querySelectorAll("#hydro-link-submit-modal, .hydro-link-submit-modal").forEach((modal) => {
      if (modal && modal.parentElement !== document.body) {
        document.body.appendChild(modal);
      }
    });
  }

  /* ========================================================================
     Bootstrap
     ======================================================================== */
  const boot = () => {
    initHomepageTactileUX();
    if (!allowMotion) return;
    initAmbientAura();
    initBlueprintGrid();
    initFlowCanvas();
    initCardSpotlightAndTilt();
    initFluidNavAndMagnetic();
    initPresetCursor();
    initScrollRevealAndMetrics();
    initMicroInteractions();
  };

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", boot, { once: true });
  } else {
    boot();
  }
})();
