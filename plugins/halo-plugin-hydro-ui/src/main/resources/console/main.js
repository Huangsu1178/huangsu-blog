const definePlugin = window.HaloUiShared?.definePlugin || ((m) => m);

(() => {
  if (window.__HYDRO_UI_BRIDGE_BOOTED__) return;
  window.__HYDRO_UI_BRIDGE_BOOTED__ = true;

  const root = document.documentElement;
  const isUC = () => window.location.pathname.startsWith("/uc");
  const isEditorRoute = () => /\/editor(?:\/|$|\?)/.test(window.location.pathname);
  const isUcProfileRoute = () => /^\/uc\/profile(?:\/|$)/.test(window.location.pathname);

  root.dataset.hydroAdmin = "on";

  const injectLink = (id, href, rel = "stylesheet", extra = {}) => {
    if (document.getElementById(id)) return;
    const el = document.createElement("link");
    el.id = id;
    el.rel = rel;
    el.href = href;
    Object.entries(extra).forEach(([k, v]) => el.setAttribute(k, v));
    document.head.appendChild(el);
  };

  // 1. 复用前台自托管 HarmonyOS Sans，并将主样式表挂载至 <head> 末尾以稳健覆盖默认样式
  injectLink(
    "hydro-adm-font-harmony",
    "/themes/halo-theme-hydro-minim/assets/fonts/harmonyos-sans.css?v=1",
    "stylesheet"
  );
  const adminCssHref = new URL("./hydro-admin.css?v=1.0.0", import.meta.url).href;
  injectLink("hydro-adm-main-css", adminCssHref, "stylesheet");

  // 2. 极轻双色氛围纸底（挂在 body，z-index: -1，绝不遮挡任何控件）
  const ensureAura = () => {
    if (!document.body || document.querySelector(".hydro-adm-aura")) return;
    const aura = document.createElement("div");
    aura.className = "hydro-adm-aura";
    aura.setAttribute("aria-hidden", "true");
    document.body.prepend(aura);
  };

  const getCurrentUsername = () => {
    try {
      const store = window.HaloUiShared?.stores?.currentUser?.();
      const name = store?.currentUser?.user?.metadata?.name;
      if (name && name !== "anonymousUser") return name;
    } catch {}
    const atEl = document.querySelector(".main-content > header.bg-white h1 + span");
    const raw = atEl?.textContent?.trim() || "";
    if (raw.startsWith("@") && raw.length > 1) return raw.slice(1).trim();
    return "";
  };

  const canAccessConsole = () => {
    try {
      const perms = window.HaloUiShared?.utils?.permission?.getUserPermissions?.() || [];
      return perms.some((p) => p === "*" || p.startsWith("system:"));
    } catch {
      return false;
    }
  };

  // 3. 侧栏品牌标识 + 快捷跳转胶囊（保留原生 Logo 节点与点击事件）
  const enhanceSidebar = () => {
    const logo = document.querySelector(".sidebar__logo");
    if (logo && !logo.querySelector(".hydro-adm-brand")) {
      logo.classList.add("is-hydro-branded");
      const brand = document.createElement("div");
      brand.className = "hydro-adm-brand";
      const badgeText = isUC() ? "PERSONAL" : "CONSOLE";
      brand.innerHTML =
        '<span class="hydro-adm-brand__mark" aria-hidden="true">' +
        '<img class="hydro-adm-brand__img" src="/themes/halo-theme-hydro-minim/assets/brand/huangsu-station-mark.svg" alt="" />' +
        "</span>" +
        '<span class="hydro-adm-brand__copy">' +
        '<span class="hydro-adm-brand__title">荒溯小站</span>' +
        `<span class="hydro-adm-brand__sub"><i class="hydro-adm-brand__dot" aria-hidden="true"></i>${badgeText}</span>` +
        "</span>";
      logo.appendChild(brand);
    }

    const logoContainer = document.querySelector(".sidebar__logo-container");
    if (logoContainer && !document.querySelector(".hydro-adm-quickbar")) {
      const bar = document.createElement("div");
      bar.className = "hydro-adm-quickbar";

      const homeLink = document.createElement("a");
      homeLink.className = "hydro-adm-quickbar__link";
      homeLink.href = "/";
      homeLink.textContent = "返回小站 ↗";
      bar.appendChild(homeLink);

      const secondLink = document.createElement("a");
      secondLink.className = "hydro-adm-quickbar__link";
      if (isUC()) {
        if (canAccessConsole()) {
          secondLink.href = "/console";
          secondLink.textContent = "管理后台";
        } else {
          const uname = getCurrentUsername();
          secondLink.href = uname ? `/authors/${encodeURIComponent(uname)}` : "/";
          secondLink.textContent = "公开主页";
        }
      } else {
        secondLink.href = "/uc/profile";
        secondLink.textContent = "个人中心";
      }
      bar.appendChild(secondLink);
      logoContainer.insertAdjacentElement("afterend", bar);
    }
  };

  // 4. 个人中心 (/uc/profile) 头部补充「公开主页 ↗」快捷入口
  const enhanceUcProfile = () => {
    if (!isUcProfileRoute()) return;
    const header = document.querySelector(".main-content > header.bg-white");
    if (!header || header.querySelector(".hydro-adm-profile-ext")) return;
    const uname = getCurrentUsername();
    if (!uname) return;
    const row = header.querySelector(".flex.items-center.justify-between");
    const actionSlot = row?.lastElementChild;
    if (!actionSlot) return;
    actionSlot.style.display = "inline-flex";
    actionSlot.style.alignItems = "center";

    const ext = document.createElement("a");
    ext.className = "hydro-adm-profile-ext";
    ext.href = `/authors/${encodeURIComponent(uname)}`;
    ext.target = "_blank";
    ext.rel = "noreferrer noopener";
    ext.textContent = "公开主页 ↗";
    actionSlot.prepend(ext);
  };

  // 5. 仪表盘/概览卡片克制边界微光（绝不干扰表格点击与编辑器写作）
  const spotCards = new Set();
  const finePointer = window.matchMedia("(hover: hover) and (pointer: fine)");
  const reducedMotion = window.matchMedia("(prefers-reduced-motion: reduce)");

  const scanSpotCards = () => {
    if (!finePointer.matches || reducedMotion.matches || isEditorRoute()) return;
    document.querySelectorAll(".card-wrapper").forEach((card) => {
      if (spotCards.has(card)) return;
      if (card.closest(".ProseMirror, .cm-editor, .modal-wrapper")) return;
      card.dataset.hydroAdmSpot = "1";
      spotCards.add(card);
    });
  };

  if (finePointer.matches && !reducedMotion.matches) {
    let mx = -9999;
    let my = -9999;
    let raf = 0;
    const PROX = 72;

    const tickSpot = () => {
      raf = 0;
      if (isEditorRoute()) return;
      const vh = window.innerHeight;
      spotCards.forEach((el) => {
        if (!el.isConnected) {
          spotCards.delete(el);
          return;
        }
        const r = el.getBoundingClientRect();
        if (r.width === 0 || r.bottom < -PROX || r.top > vh + PROX) {
          if (el.dataset.hmOn === "1") {
            el.dataset.hmOn = "0";
            el.style.setProperty("--hm-so", "0");
          }
          return;
        }
        const near = mx >= r.left - PROX && mx <= r.right + PROX && my >= r.top - PROX && my <= r.bottom + PROX;
        if (near) {
          el.dataset.hmOn = "1";
          el.style.setProperty("--hm-sx", `${(mx - r.left).toFixed(1)}px`);
          el.style.setProperty("--hm-sy", `${(my - r.top).toFixed(1)}px`);
          el.style.setProperty("--hm-so", "1");
        } else if (el.dataset.hmOn === "1") {
          el.dataset.hmOn = "0";
          el.style.setProperty("--hm-so", "0");
        }
      });
    };

    window.addEventListener(
      "pointermove",
      (ev) => {
        if (ev.pointerType && ev.pointerType !== "mouse") return;
        mx = ev.clientX;
        my = ev.clientY;
        if (!raf) raf = requestAnimationFrame(tickSpot);
      },
      { passive: true }
    );
    const clearSpot = () => {
      spotCards.forEach((el) => {
        if (el.dataset.hmOn === "1") {
          el.dataset.hmOn = "0";
          el.style.setProperty("--hm-so", "0");
        }
      });
    };
    window.addEventListener("blur", clearSpot);
    window.addEventListener("pointerout", (ev) => {
      if (ev.relatedTarget === null) clearSpot();
    });
  }

  // 6. 路由与异步 Vue 渲染同步
  const syncState = () => {
    root.dataset.hydroPlatform = isUC() ? "uc" : "console";
    root.dataset.hydroEditor = isEditorRoute() ? "true" : "false";
    root.dataset.hydroRoute = isUcProfileRoute() ? "uc-profile" : "";
    ensureAura();
    enhanceSidebar();
    enhanceUcProfile();
    scanSpotCards();
  };

  let syncScheduled = false;
  const scheduleSync = () => {
    if (syncScheduled) return;
    syncScheduled = true;
    requestAnimationFrame(() => {
      syncScheduled = false;
      syncState();
    });
  };

  // Hook SPA history transitions
  ["pushState", "replaceState"].forEach((fn) => {
    const orig = history[fn];
    if (typeof orig === "function") {
      history[fn] = function (...args) {
        const ret = orig.apply(this, args);
        scheduleSync();
        return ret;
      };
    }
  });
  window.addEventListener("popstate", scheduleSync);

  // Observe #app mount & route DOM changes (childList only, zero attribute/style thrashing)
  const startObserver = () => {
    syncState();
    const appEl = document.getElementById("app") || document.body;
    if (appEl && "MutationObserver" in window) {
      new MutationObserver(scheduleSync).observe(appEl, { childList: true, subtree: true });
    }
  };

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", startObserver, { once: true });
  } else {
    startObserver();
  }
})();

export default definePlugin({});
