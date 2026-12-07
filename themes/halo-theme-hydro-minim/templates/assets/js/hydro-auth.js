/* ==========================================================================
   Hydro Auth Suite JS — 全站「提醒登录」玻璃模态框 + 认证页实时交互增强
   ========================================================================== */
(() => {
  "use strict";

  const RETURN_KEY = "hydro:login-return";
  let globalInfoPromise = null;

  const fetchGlobalInfo = () => {
    if (globalInfoPromise) return globalInfoPromise;
    globalInfoPromise = fetch("/actuator/globalinfo", { credentials: "same-origin" })
      .then((r) => (r.ok ? r.json() : null))
      .catch(() => null);
    return globalInfoPromise;
  };

  const isAuthPath = (pathname) =>
    /^\/(login|signup|logout|password-reset|challenges)(\/|$)/.test(pathname || "");

  const rememberReturnUrl = () => {
    try {
      if (!isAuthPath(window.location.pathname)) {
        window.sessionStorage.setItem(RETURN_KEY, window.location.href);
      }
    } catch {}
  };

  const readReturnUrl = () => {
    try {
      const raw = window.sessionStorage.getItem(RETURN_KEY);
      if (!raw) return null;
      const u = new URL(raw, window.location.origin);
      if (u.origin !== window.location.origin || isAuthPath(u.pathname)) return null;
      return u.pathname + u.search + u.hash;
    } catch {
      return null;
    }
  };

  /* ========================================================================
     1. 全站交互式「提醒登录」模态框 (window.HydroAuthPrompt)
     ======================================================================== */
  let modalEl = null;
  let lastTrigger = null;

  const hasOtherLocks = () =>
    Boolean(
      document.querySelector(
        ".hydro-mobile-menu.is-open, .hydro-moment-poster.is-open, .hydro-post-mobile-drawer.is-open, .hydro-post-reward-dialog.is-open"
      )
    );

  const ensureModal = () => {
    if (modalEl && modalEl.isConnected) return modalEl;
    const wrap = document.createElement("div");
    wrap.id = "hydro-auth-prompt";
    wrap.className = "hydro-auth-modal";
    wrap.setAttribute("role", "dialog");
    wrap.setAttribute("aria-modal", "true");
    wrap.setAttribute("aria-hidden", "true");
    wrap.setAttribute("aria-labelledby", "hydro-auth-prompt-title");
    wrap.hidden = true;
    wrap.innerHTML = `
      <div class="hydro-auth-modal__panel" data-lenis-prevent>
        <button type="button" class="hydro-auth-modal__close" data-auth-prompt-close aria-label="关闭弹窗">
          <svg class="hydro-ico" viewBox="0 0 24 24" aria-hidden="true"><path class="hydro-ico__dim" d="M19 5 5 19"/><path d="M19 19 5 5"/></svg>
        </button>
        <div class="hydro-auth-modal__head">
          <span class="hydro-auth-modal__icon" aria-hidden="true">
            <svg class="hydro-ico" viewBox="0 0 24 24" aria-hidden="true"><path d="M8 22h8c2.83 0 4.24 0 5.12-.88C22 20.24 22 18.83 22 16s0-4.24-.88-5.12C20.24 10 18.83 10 16 10H8c-2.83 0-4.24 0-5.12.88C2 11.76 2 13.17 2 16s0 4.24.88 5.12C3.76 22 5.17 22 8 22Z"/><circle class="hydro-ico__dim" cx="12" cy="16" r="2"/><path class="hydro-ico__dim" d="M6 10V8a6 6 0 1 1 12 0v2"/></svg>
          </span>
          <div>
            <span class="hydro-auth-modal__eyebrow" data-auth-prompt-eyebrow>ACCOUNT REQUIRED</span>
            <h2 id="hydro-auth-prompt-title" class="hydro-auth-modal__title" data-auth-prompt-title>需要登录账号</h2>
          </div>
        </div>
        <p class="hydro-auth-modal__desc" data-auth-prompt-desc>
          登录后即可使用该功能并同步你的个人互动记录。
        </p>
        <ul class="hydro-auth-modal__chips" aria-hidden="true">
          <li>安全加密登录</li>
          <li>同步收藏与互动</li>
          <li>可随时返回当前页</li>
        </ul>
        <div class="hydro-auth-modal__actions">
          <a href="/login" class="hydro-auth-modal__btn hydro-auth-modal__btn--primary" data-auth-prompt-login>
            <span>立即登录</span>
            <svg class="hydro-ico hydro-ico--arrow-r hydro-ico--inline" viewBox="0 0 24 24" aria-hidden="true"><path class="hydro-ico__dim" d="M4 12h16"/><path d="m14 6 6 6-6 6"/></svg>
          </a>
          <div class="hydro-auth-modal__row">
            <a href="/signup" class="hydro-auth-modal__btn hydro-auth-modal__btn--secondary" data-auth-prompt-signup hidden>
              创建账号
            </a>
            <button type="button" class="hydro-auth-modal__btn hydro-auth-modal__btn--ghost" data-auth-prompt-close>
              稍后再说
            </button>
          </div>
        </div>
      </div>
    `;
    document.body.appendChild(wrap);

    wrap.addEventListener("click", (e) => {
      if (e.target === wrap) closePrompt();
    });
    wrap.querySelectorAll("[data-auth-prompt-close]").forEach((btn) => {
      btn.addEventListener("click", () => closePrompt());
    });
    wrap.querySelector("[data-auth-prompt-login]")?.addEventListener("click", rememberReturnUrl);
    wrap.querySelector("[data-auth-prompt-signup]")?.addEventListener("click", rememberReturnUrl);

    document.addEventListener("keydown", (e) => {
      if (e.key === "Escape" && wrap.classList.contains("is-open")) {
        closePrompt();
      }
    });

    modalEl = wrap;
    return wrap;
  };

  const closePrompt = () => {
    if (!modalEl || !modalEl.classList.contains("is-open")) return;
    modalEl.classList.remove("is-open");
    modalEl.setAttribute("aria-hidden", "true");
    if (!hasOtherLocks()) {
      document.body.classList.remove("hydro-menu-lock");
      window.getLenis?.()?.start?.();
    }
    const targetToRestore = lastTrigger;
    lastTrigger = null;
    window.setTimeout(() => {
      if (modalEl && !modalEl.classList.contains("is-open")) {
        modalEl.hidden = true;
      }
      targetToRestore?.focus?.({ preventScroll: true });
    }, 220);
  };

  const openPrompt = (opts = {}) => {
    const wrap = ensureModal();
    lastTrigger = document.activeElement instanceof HTMLElement ? document.activeElement : null;

    const feature = (opts.feature || opts.title || "").trim();
    const title = opts.heading || (feature ? `登录后即可使用「${feature}」` : "请先登录账号");
    const desc =
      opts.message ||
      (feature
        ? `登录荒溯小站账号后即可体验「${feature}」，你的收藏与互动状态将自动同步。`
        : "登录荒溯小站账号后，即可同步收藏、互动记录并访问个人中心。");

    const titleEl = wrap.querySelector("[data-auth-prompt-title]");
    const descEl = wrap.querySelector("[data-auth-prompt-desc]");
    const loginLink = wrap.querySelector("[data-auth-prompt-login]");
    const signupLink = wrap.querySelector("[data-auth-prompt-signup]");

    if (titleEl) titleEl.textContent = title;
    if (descEl) descEl.textContent = desc;
    if (loginLink && opts.loginUrl) loginLink.setAttribute("href", opts.loginUrl);

    if (signupLink) {
      signupLink.hidden = true;
      fetchGlobalInfo().then((info) => {
        if (info && info.allowRegistration) {
          signupLink.hidden = false;
          if (opts.signupUrl) signupLink.setAttribute("href", opts.signupUrl);
        }
      });
    }

    rememberReturnUrl();
    wrap.hidden = false;
    wrap.setAttribute("aria-hidden", "false");
    document.body.classList.add("hydro-menu-lock");
    window.getLenis?.()?.stop?.();
    requestAnimationFrame(() => {
      wrap.classList.add("is-open");
      loginLink?.focus?.({ preventScroll: true });
    });
  };

  window.HydroAuthPrompt = {
    open: openPrompt,
    close: closePrompt,
  };

  /* ========================================================================
     2. 访客顶栏登录入口增强 + 声明式触发器 [data-hydro-login-prompt]
     ======================================================================== */
  const initSiteAuthHelpers = () => {
    // 访客点击顶栏或移动菜单登录入口时顺手记住当前页
    document.querySelectorAll('a[href="/login"], a[href="/signup"]').forEach((a) => {
      a.addEventListener("click", rememberReturnUrl);
    });

    // 声明式触发提醒登录模态框
    document.addEventListener("click", (e) => {
      const trigger = e.target instanceof Element ? e.target.closest("[data-hydro-login-prompt]") : null;
      if (!trigger) return;
      if (document.body.dataset.memberAuthenticated === "true") return;
      e.preventDefault();
      openPrompt({
        feature: trigger.getAttribute("data-hydro-login-prompt") || "",
        message: trigger.getAttribute("data-hydro-login-message") || "",
      });
    });

    // 若后台开启了注册，自动在顶栏访客浮卡中展示「创建账号」入口
    const guestSignup = document.querySelector("[data-hydro-guest-signup]");
    if (guestSignup) {
      fetchGlobalInfo().then((info) => {
        if (info && info.allowRegistration) {
          guestSignup.hidden = false;
        }
      });
    }
  };

  /* ========================================================================
     3. 认证页专属交互增强（智能返回上一页 / 实时密码强度 / 用户名校验 / TOTP 粘贴清洗）
     ======================================================================== */
  const initAuthPageEnhancements = () => {
    if (!document.body.classList.contains("hydro-auth-page")) return;

    // 3A. 智能「返回上一页」
    const backUrl = readReturnUrl();
    const backLink = document.querySelector(".returntosite-content a");
    if (backUrl && backLink && backUrl !== "/") {
      backLink.setAttribute("href", backUrl);
      const label = backLink.querySelector("span");
      if (label) label.textContent = "返回上一页";
    }

    // 3B. 实时密码强度条 + 确认密码一致性提示（用于注册页与重置密码页）
    const pwInput = document.getElementById("password");
    const confirmInput = document.getElementById("confirmPassword");
    const meter = document.querySelector("[data-hydro-pw-meter]");
    const matchTip = document.querySelector("[data-hydro-pw-match]");

    if (pwInput && pwInput.type !== "hidden" && meter) {
      const meterText = meter.querySelector("[data-hydro-pw-meter-text]");
      const evalStrength = (val) => {
        if (!val) return { level: 0, label: "建议至少 8 位，包含字母与数字" };
        let score = 0;
        if (val.length >= 6) score++;
        if (val.length >= 10) score++;
        if (/[a-z]/.test(val) && /[A-Z]/.test(val)) score++;
        if (/\d/.test(val)) score++;
        if (/[^A-Za-z0-9]/.test(val)) score++;
        const level = val.length < 5 ? 1 : Math.min(4, Math.max(1, Math.ceil((score * 4) / 5)));
        const labels = ["", "密码强度：较弱，建议增加长度或组合", "密码强度：中等，可加入大小写或符号", "密码强度：良好", "密码强度：极佳"];
        return { level, label: labels[level] };
      };
      const syncPw = () => {
        const { level, label } = evalStrength(pwInput.value);
        meter.dataset.level = String(level);
        if (meterText) meterText.textContent = label;
      };
      pwInput.addEventListener("input", syncPw);
      syncPw();
    }

    if (pwInput && confirmInput && matchTip) {
      const syncMatch = () => {
        if (!confirmInput.value) {
          matchTip.textContent = "";
          matchTip.dataset.state = "";
          return;
        }
        if (pwInput.value === confirmInput.value) {
          matchTip.textContent = "✓ 两次输入的密码一致";
          matchTip.dataset.state = "ok";
        } else {
          matchTip.textContent = "两次输入的密码不一致";
          matchTip.dataset.state = "mismatch";
        }
      };
      pwInput.addEventListener("input", syncMatch);
      confirmInput.addEventListener("input", syncMatch);
    }

    // 3C. 注册页用户名实时格式反馈
    const signupForm = document.getElementById("signup-form");
    const userInput = signupForm?.querySelector("#username");
    const userHelp = userInput?.closest(".form-item")?.querySelector(".form-help");
    if (userInput && userHelp) {
      const re = /^[a-z0-9](?:[a-z0-9.-]{2,61}[a-z0-9])?$/;
      const origHelp = userHelp.textContent;
      const syncUser = () => {
        const v = userInput.value.trim();
        if (!v) {
          userHelp.dataset.state = "";
          userHelp.textContent = origHelp;
        } else if (re.test(v)) {
          userHelp.dataset.state = "ok";
          userHelp.textContent = "✓ 用户名格式有效";
        } else {
          userHelp.dataset.state = "error";
          userHelp.textContent = origHelp;
        }
      };
      userInput.addEventListener("input", syncUser);
    }

    // 3D. TOTP 验证码输入自动清洗空格与非数字
    const totpInput = document.querySelector("#two-factor-form #code");
    if (totpInput) {
      totpInput.setAttribute("maxlength", "6");
      totpInput.addEventListener("input", () => {
        const clean = totpInput.value.replace(/\D+/g, "").slice(0, 6);
        if (totpInput.value !== clean) totpInput.value = clean;
      });
    }

    // 3E. 非登录表单提交防重复点击（登录表单已由 login_local.html 独立控制）
    document.querySelectorAll("body.hydro-auth-page form.halo-form:not(#login-form)").forEach((form) => {
      form.addEventListener("submit", () => {
        const btn = form.querySelector('button[type="submit"]');
        if (btn && !btn.disabled) {
          btn.disabled = true;
          btn.classList.add("disabled");
        }
      });
    });
  };

  const boot = () => {
    initSiteAuthHelpers();
    initAuthPageEnhancements();
  };

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", boot, { once: true });
  } else {
    boot();
  }
})();
