// ==UserScript==
// @name         荒溯小站 GameHub 网页同源同步桥 (WeGame 暗区突围 / 雀魂全段位)
// @namespace    {{BLOG_URL}}/gamehub
// @version      1.0.0
// @description  只读捕获 WeGame 暗区突围战绩 JSON 与雀魂网页大厅全段位资料（含铜/银/金/友人场），一键静默同步到荒溯小站博客。绝不修改任何请求或游戏数据。
// @author       huangsu
// @match        https://www.wegame.com.cn/*
// @match        https://wegame.com.cn/*
// @match        https://game.maj-soul.com/*
// @match        https://maj-soul.com/*
// @match        https://game.mahjongsoul.com/*
// @grant        GM_xmlhttpRequest
// @grant        GM_getValue
// @grant        GM_setValue
// @grant        GM_registerMenuCommand
// @connect      {{BLOG_HOST}}
// @run-at       document-start
// ==/UserScript==

(function () {
  "use strict";

  const DEFAULT_BLOG = "{{BLOG_URL}}";
  const getBlog = () => (GM_getValue("blog_url", DEFAULT_BLOG) || DEFAULT_BLOG).replace(/\/+$/, "");
  const getToken = () => (GM_getValue("ingest_token", "") || "").trim();

  GM_registerMenuCommand("⚙️ 配置荒溯 GameHub 令牌 (Token)", () => {
    const blog = prompt("博客地址（默认 {{BLOG_URL}}）：", getBlog());
    if (blog !== null && blog.trim()) GM_setValue("blog_url", blog.trim().replace(/\/+$/, ""));
    const tok = prompt("粘贴 Halo 后台「荒溯游戏中心」中的 Ingest Token：", getToken());
    if (tok !== null) {
      GM_setValue("ingest_token", tok.trim());
      showToast("GameHub 令牌已保存", "ok");
    }
  });

  function showToast(msg, type = "info") {
    const mount = () => {
      let el = document.getElementById("huangsu-gh-toast");
      if (!el) {
        el = document.createElement("div");
        el.id = "huangsu-gh-toast";
        Object.assign(el.style, {
          position: "fixed",
          right: "16px",
          bottom: "16px",
          zIndex: "2147483647",
          padding: "8px 14px",
          borderRadius: "999px",
          fontSize: "12px",
          fontWeight: "600",
          fontFamily: "system-ui, -apple-system, sans-serif",
          color: "#f4fffe",
          background: "rgba(15, 23, 26, 0.9)",
          border: "1px solid rgba(78, 205, 196, 0.48)",
          boxShadow: "0 10px 28px rgba(0,0,0,0.32)",
          backdropFilter: "blur(10px)",
          transition: "opacity 0.25s ease",
          cursor: "pointer",
        });
        el.onclick = () => (el.style.opacity = "0");
        document.body.appendChild(el);
      }
      el.style.borderColor = type === "err" ? "rgba(255,107,107,0.6)" : "rgba(78,205,196,0.55)";
      el.textContent = `荒溯 GameHub · ${msg}`;
      el.style.opacity = "1";
      clearTimeout(el._timer);
      el._timer = setTimeout(() => (el.style.opacity = "0"), 4200);
    };
    if (document.body) mount();
    else window.addEventListener("DOMContentLoaded", mount, { once: true });
  }

  function postToGameHub(endpoint, payload, okMsg) {
    const token = getToken();
    if (!token) {
      showToast("尚未配置 Token，请在油猴菜单中填写", "err");
      return;
    }
    GM_xmlhttpRequest({
      method: "POST",
      url: `${getBlog()}/apis/api.gamehub.huangsu.me/v1alpha1${endpoint}`,
      headers: {
        "Content-Type": "application/json",
        "X-GameHub-Token": token,
      },
      data: JSON.stringify(payload),
      onload(resp) {
        if (resp.status >= 200 && resp.status < 300) {
          showToast(okMsg || "同步成功", "ok");
        } else {
          showToast(`同步失败 (${resp.status})`, "err");
        }
      },
      onerror() {
        showToast("网络请求失败", "err");
      },
    });
  }

  const host = location.hostname;

  /* ========================================================================
     模块 A：WeGame 网页暗区突围（wegame.pallas.*）同源只读捕获
     ======================================================================== */
  if (host.includes("wegame.com.cn")) {
    let lastSyncAt = 0;
    const isTargetPallas = (url) => {
      if (!url || typeof url !== "string") return false;
      if (!url.includes("wegame.pallas")) return false;
      // 匹配暗区突围无限 / 通用战绩与角色资产接口
      return /ab|aqtw|arena|uagame|battle|role|career|stat|asset|profile|record/i.test(url);
    };

    const handlePallasJson = (url, data) => {
      if (!data || typeof data !== "object") return;
      const str = JSON.stringify(data);
      if (str.length < 40) return;
      // 判断是否包含常见生涯/战绩/撤离/资产字段
      const looksLikeStats =
        /extract|evac|asset|stash|koen|rank|segment|battle_list|match_list|kd|kill|role_name|nickname/i.test(str);
      if (!looksLikeStats) return;

      const now = Date.now();
      if (now - lastSyncAt < 8000) return;
      lastSyncAt = now;

      const gameKey = /dfm|delta/i.test(url) ? "delta-force" : /lol/i.test(url) ? "lol" : "arena";
      postToGameHub(
        "/wegame",
        {
          gameKey,
          endpoint: url.split("?")[0],
          data,
        },
        `已自动同步 WeGame 战绩 (${gameKey})`
      );
    };

    const origFetch = window.fetch;
    if (typeof origFetch === "function") {
      window.fetch = function (...args) {
        const url = typeof args[0] === "string" ? args[0] : args[0]?.url || "";
        return origFetch.apply(this, args).then((res) => {
          if (isTargetPallas(url)) {
            res
              .clone()
              .json()
              .then((j) => handlePallasJson(url, j))
              .catch(() => {});
          }
          return res;
        });
      };
    }

    const origOpen = XMLHttpRequest.prototype.open;
    const origSend = XMLHttpRequest.prototype.send;
    XMLHttpRequest.prototype.open = function (method, url, ...rest) {
      this._ghUrl = typeof url === "string" ? url : "";
      return origOpen.call(this, method, url, ...rest);
    };
    XMLHttpRequest.prototype.send = function (...args) {
      if (isTargetPallas(this._ghUrl)) {
        this.addEventListener("load", () => {
          try {
            const j = JSON.parse(this.responseText);
            handlePallasJson(this._ghUrl, j);
          } catch {}
        });
      }
      return origSend.apply(this, args);
    };
  }

  /* ========================================================================
     模块 B：雀魂网页大厅只读同步（全段位：初心/雀士/雀杰/雀豪/雀圣/魂天）
     ======================================================================== */
  if (host.includes("maj-soul.com") || host.includes("mahjongsoul.com")) {
    const formatMajsoulRank = (lvl) => {
      if (!lvl || !lvl.id) return "";
      const id = Number(lvl.id);
      const tier = Math.floor(id / 100) % 100;
      const star = id % 100;
      const names = { 1: "初心", 2: "雀士", 3: "雀杰", 4: "雀豪", 5: "雀圣", 6: "魂天", 7: "魂天" };
      const title = names[tier] || "雀士";
      if (tier >= 6) return `${title}${star > 0 ? " Lv." + star : ""}`;
      return `${title}★${Math.max(1, star)}`;
    };

    let syncedSig = "";
    const trySyncMajsoulLobby = () => {
      try {
        const acc = window.GameMgr?.Inst?.account_data;
        if (!acc || !acc.nickname) return;

        const r4 = formatMajsoulRank(acc.level);
        const r3 = formatMajsoulRank(acc.level3);
        const pt4 = Number(acc.level?.score || 0);
        const pt3 = Number(acc.level3?.score || 0);
        const sig = `${acc.nickname}|${r4}|${pt4}|${r3}|${pt3}`;
        if (sig === syncedSig) return;
        syncedSig = sig;

        postToGameHub(
          "/profiles",
          {
            gameKey: "majsoul",
            gameName: "雀魂麻将",
            platform: "雀魂 · 全段位",
            playerName: String(acc.nickname),
            rankText: r4 || r3 || "雀士",
            rankSubText: r4 ? `${pt4} PT · 四麻${r3 ? " / 三麻 " + r3 : ""}` : `${pt3} PT · 三麻`,
            syncSource: "majsoul-bridge",
            metrics: {
              rank4p: r4,
              pt4p: pt4,
              rank3p: r3,
              pt3p: pt3,
              signature: acc.signature || "",
            },
          },
          `雀魂资料已同步 (${acc.nickname} · ${r4 || r3})`
        );
      } catch {}
    };

    // 进入大厅后轻轮询检测（每 15 秒检查一次，仅数据变化时推送一次）
    setInterval(trySyncMajsoulLobby, 15000);
    GM_registerMenuCommand("🀄 立即同步雀魂大厅资料", () => {
      syncedSig = "";
      trySyncMajsoulLobby();
    });
  }
})();
