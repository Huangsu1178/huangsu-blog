package me.huangsu.gamehub.service;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Service;

@Service
public class GameHubDistributionService {

    public record SiteInfo(String baseUrl, String host) {}
    public record DownloadAsset(String filename, MediaType mediaType, boolean attachment, byte[] content) {}

    private static final Map<String, String> TEXT_FILES = new LinkedHashMap<>();
    static {
        TEXT_FILES.put("gamehub-sync.py", "text/x-python;charset=UTF-8");
        TEXT_FILES.put("gamehub-config.example.json", "application/json;charset=UTF-8");
        TEXT_FILES.put("gamehub-web-bridge.user.js", "application/javascript;charset=UTF-8");
        TEXT_FILES.put("start-silent.vbs", "text/plain;charset=UTF-8");
        TEXT_FILES.put("README.md", "text/markdown;charset=UTF-8");
    }

    public SiteInfo resolveSite(ServerHttpRequest req) {
        String proto = firstHeader(req, "X-Forwarded-Proto");
        String host = firstHeader(req, "X-Forwarded-Host");
        if (host.isBlank()) host = firstHeader(req, "Host");

        URI uri = req.getURI();
        if (proto.isBlank()) proto = uri.getScheme() != null ? uri.getScheme() : "https";
        if (host.isBlank()) {
            host = uri.getHost() != null ? uri.getHost() : "localhost";
            if (uri.getPort() > 0 && uri.getPort() != 80 && uri.getPort() != 443) {
                host = host + ":" + uri.getPort();
            }
        }
        String pureHost = host.contains(":") ? host.substring(0, host.indexOf(':')) : host;
        return new SiteInfo(proto + "://" + host, pureHost);
    }

    public DownloadAsset buildDownload(String filename, SiteInfo site) {
        if ("gamehub-client-bundle.zip".equals(filename)) {
            return new DownloadAsset(
                "gamehub-client-bundle.zip",
                MediaType.parseMediaType("application/zip"),
                true,
                buildZipBundle(site)
            );
        }
        String mime = TEXT_FILES.get(filename);
        if (mime == null) return null;
        String text = renderTemplate(filename, site);
        if (text == null) return null;
        // .user.js served inline so Tampermonkey triggers native 1-click install prompt!
        boolean attachment = !filename.endsWith(".user.js");
        return new DownloadAsset(
            filename,
            MediaType.parseMediaType(mime),
            attachment,
            text.getBytes(StandardCharsets.UTF_8)
        );
    }

    private byte[] buildZipBundle(SiteInfo site) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
             ZipOutputStream zos = new ZipOutputStream(baos, StandardCharsets.UTF_8)) {
            for (String file : TEXT_FILES.keySet()) {
                String content = renderTemplate(file, site);
                if (content == null) continue;
                zos.putNextEntry(new ZipEntry("gamehub-client/" + file));
                zos.write(content.getBytes(StandardCharsets.UTF_8));
                zos.closeEntry();
            }
            zos.finish();
            return baos.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Failed to package gamehub-client-bundle.zip", e);
        }
    }

    private String renderTemplate(String filename, SiteInfo site) {
        String resourcePath = "/client/" + filename;
        try (InputStream in = getClass().getResourceAsStream(resourcePath)) {
            if (in == null) return null;
            String raw = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            return raw
                .replace("{{BLOG_URL}}", site.baseUrl())
                .replace("{{BLOG_HOST}}", site.host());
        } catch (Exception e) {
            return null;
        }
    }

    public String renderGuideHtml(SiteInfo site) {
        String u = esc(site.baseUrl());
        String api = u + "/apis/api.gamehub.huangsu.me/v1alpha1";
        return """
            <!doctype html>
            <html lang="zh-CN">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <title>荒溯游戏中心 (GameHub) · 完整配置与脚本指南</title>
              <style>
                :root {
                  color-scheme: light dark;
                  --bg: #f4f6f7;
                  --card: #ffffff;
                  --soft: #f8fafc;
                  --ink: #0f172a;
                  --muted: #475569;
                  --line: rgba(15, 23, 42, 0.1);
                  --teal: #0f766e;
                  --teal-soft: rgba(15, 118, 110, 0.1);
                  --coral: #e11d48;
                  --code-bg: #0f172a;
                  --code-fg: #e2e8f0;
                }
                @media (prefers-color-scheme: dark) {
                  :root {
                    --bg: #0e1114;
                    --card: #161a1f;
                    --soft: #1d232a;
                    --ink: #f1f5f9;
                    --muted: #94a3b8;
                    --line: rgba(255, 255, 255, 0.11);
                    --teal: #5eead4;
                    --teal-soft: rgba(94, 234, 212, 0.12);
                    --code-bg: #0a0d10;
                    --code-fg: #e2e8f0;
                  }
                }
                * { box-sizing: border-box; }
                body {
                  margin: 0;
                  font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", "PingFang SC", "HarmonyOS Sans SC", sans-serif;
                  background: var(--bg);
                  color: var(--ink);
                  line-height: 1.68;
                }
                .wrap { max-width: 980px; margin: 0 auto; padding: 2.2rem 1.2rem 4rem; }
                .hero {
                  background: var(--card);
                  border: 1px solid var(--line);
                  border-radius: 1.15rem;
                  padding: 1.8rem 1.9rem;
                  box-shadow: 0 14px 40px rgba(0,0,0,0.06);
                }
                .eyebrow {
                  display: inline-flex; align-items: center; gap: 0.45rem;
                  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
                  font-size: 0.74rem; font-weight: 700; letter-spacing: 0.08em;
                  color: var(--teal); background: var(--teal-soft);
                  padding: 0.22rem 0.7rem; border-radius: 999px;
                }
                h1 { margin: 0.75rem 0 0.5rem; font-size: clamp(1.5rem, 3vw, 2.05rem); line-height: 1.25; }
                .lead { margin: 0; color: var(--muted); font-size: 0.96rem; }
                .status-row {
                  margin-top: 1rem; display: flex; flex-wrap: wrap; align-items: center; gap: 0.6rem;
                  font-size: 0.82rem; color: var(--muted);
                }
                .badge {
                  display: inline-flex; align-items: center; gap: 0.35rem;
                  padding: 0.2rem 0.68rem; border-radius: 999px;
                  border: 1px solid var(--line); background: var(--soft);
                  font-family: ui-monospace, monospace; font-size: 0.76rem; color: var(--ink);
                }
                .badge.ok { border-color: rgba(16, 185, 129, 0.4); color: #10b981; }
                .badge.warn { border-color: rgba(245, 158, 11, 0.45); color: #d97706; }
                .btns { margin-top: 1.25rem; display: flex; flex-wrap: wrap; gap: 0.65rem; }
                .btn {
                  display: inline-flex; align-items: center; gap: 0.4rem;
                  padding: 0.6rem 1.05rem; border-radius: 0.65rem;
                  font-size: 0.86rem; font-weight: 600; text-decoration: none;
                  border: 1px solid var(--line); background: var(--soft); color: var(--ink);
                  transition: transform 0.16s ease, border-color 0.2s ease;
                }
                .btn:hover { transform: translateY(-1px); border-color: var(--teal); }
                .btn.primary { background: #0f766e; color: #ffffff; border-color: #0f766e; }
                .section {
                  margin-top: 1.4rem;
                  background: var(--card);
                  border: 1px solid var(--line);
                  border-radius: 1rem;
                  padding: 1.45rem 1.65rem;
                }
                .section h2 {
                  margin: 0 0 0.85rem; font-size: 1.15rem;
                  display: flex; align-items: center; gap: 0.5rem;
                }
                .step-num {
                  display: inline-grid; place-items: center;
                  width: 1.55rem; height: 1.55rem; border-radius: 50%;
                  background: var(--teal-soft); color: var(--teal);
                  font-family: ui-monospace, monospace; font-size: 0.8rem; font-weight: 700;
                }
                .grid-2 { display: grid; grid-template-columns: repeat(auto-fit, minmax(260px, 1fr)); gap: 0.85rem; }
                .mini-card {
                  padding: 0.95rem 1.05rem; border-radius: 0.78rem;
                  border: 1px solid var(--line); background: var(--soft);
                }
                .mini-card h3 { margin: 0 0 0.35rem; font-size: 0.94rem; }
                .mini-card p { margin: 0; font-size: 0.83rem; color: var(--muted); }
                table { width: 100%; border-collapse: collapse; font-size: 0.84rem; margin-top: 0.5rem; }
                th, td { text-align: left; padding: 0.58rem 0.7rem; border-bottom: 1px solid var(--line); }
                th { color: var(--muted); font-weight: 600; font-size: 0.78rem; }
                code {
                  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
                  font-size: 0.82em; padding: 0.12rem 0.38rem; border-radius: 0.32rem;
                  background: var(--teal-soft); color: var(--teal);
                }
                .code-wrap { position: relative; margin: 0.7rem 0; }
                pre {
                  margin: 0; padding: 0.95rem 1.05rem; border-radius: 0.72rem;
                  background: var(--code-bg); color: var(--code-fg);
                  overflow-x: auto; font-size: 0.8rem; line-height: 1.58;
                  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
                }
                pre code { background: none; color: inherit; padding: 0; }
                .copy-btn {
                  position: absolute; top: 0.55rem; right: 0.55rem;
                  padding: 0.25rem 0.62rem; border-radius: 0.45rem;
                  border: 1px solid rgba(255,255,255,0.18); background: rgba(255,255,255,0.08);
                  color: #e2e8f0; font-size: 0.72rem; cursor: pointer;
                }
                .copy-btn:hover { background: rgba(94, 234, 212, 0.22); }
                .note {
                  margin-top: 0.75rem; padding: 0.7rem 0.95rem; border-radius: 0.65rem;
                  background: var(--teal-soft); color: var(--ink); font-size: 0.83rem;
                }
              </style>
            </head>
            <body>
              <div class="wrap">
                <header class="hero">
                  <span class="eyebrow">HALO PLUGIN · GAMEHUB v1.1</span>
                  <h1>荒溯游戏中心（GameHub）配置与脚本指南</h1>
                  <p class="lead">为任意 Halo 2.x 站点提供非 Steam 游戏数据聚合：支持 <strong>英雄联盟国服 LCU 自动同步</strong>、<strong>暗区突围端游时长与 WeGame 战绩同步</strong>、<strong>雀魂全段位同步</strong> 及任意 PC/主机/手游扩展。</p>
                  <div class="status-row">
                    <span class="badge">当前站点：__SITE_URL__</span>
                    <span class="badge" id="gh-live-status">正在检测插件状态…</span>
                  </div>
                  <div class="btns">
                    <a class="btn primary" href="__API_BASE__/downloads/gamehub-client-bundle.zip">📦 一键下载 PC 同步工具包 (.zip)</a>
                    <a class="btn" href="__API_BASE__/downloads/gamehub-web-bridge.user.js">🧩 一键安装油猴脚本 (.user.js)</a>
                    <a class="btn" href="/gamehub">🎮 打开独立游戏档案页 (/gamehub)</a>
                    <a class="btn" href="/console">⚙️ 返回 Halo 后台设置</a>
                  </div>
                </header>

                <section class="section">
                  <h2><span class="step-num">1</span> 在 Halo 后台生成并保存推送令牌（Ingest Token）</h2>
                  <p style="margin:0;color:var(--muted);font-size:0.88rem;">
                    进入 Halo 后台 <strong>插件 → 荒溯游戏中心 (GameHub) → 设置 → 同步令牌与总览</strong>，填入一串至少 16 位的自定义随机字符串作为 <code>数据推送令牌</code> 并保存。该令牌仅用于保护数据写入接口，切勿公开泄露。
                  </p>
                  <div class="note">所有下载地址产出的配置文件与油猴脚本均已自动预填当前站点域名 <code>__SITE_URL__</code>，但出于安全原因<strong>绝不包含你的私密令牌</strong>，下载后自行填入即可。</div>
                </section>

                <section class="section">
                  <h2><span class="step-num">2</span> Windows PC 自动同步（LoL 国服战绩 + 暗区等游戏时长）</h2>
                  <p style="margin:0 0 0.6rem;color:var(--muted);font-size:0.88rem;">
                    点击顶部「一键下载 PC 同步工具包 (.zip)」解压到电脑（需 Python 3.9+，<strong>零第三方依赖，无需 pip install</strong>）。本脚本仅调用 LoL 官方本地 LCU 接口与系统标准进程列表，<strong>绝不读取游戏内存、绝不拦截游戏封包、零反作弊封号风险</strong>。
                  </p>
                  <ol style="margin:0.4rem 0 0.8rem;padding-left:1.3rem;font-size:0.86rem;">
                    <li>将解压目录中的 <code>gamehub-config.example.json</code> 复制改名为 <code>gamehub-config.json</code>；</li>
                    <li>把其中的 <code>"token"</code> 替换为你第一步设置的令牌（<code>blog_url</code> 已自动填为 <code>__SITE_URL__</code>）；</li>
                    <li>终端执行测试命令验证连通性：</li>
                  </ol>
                  <div class="code-wrap">
                    <button class="copy-btn" onclick="copyCode(this)">复制</button>
                    <pre><code>python gamehub-sync.py --test
# 看到「博客连通性正常」后，双击 start-silent.vbs 即可无黑框后台静默运行
# 开机自启：Win+R 输入 shell:startup，把 start-silent.vbs 快捷方式放进去即可</code></pre>
                  </div>
                  <div class="btns" style="margin-top:0.65rem;">
                    <a class="btn" href="__API_BASE__/downloads/gamehub-sync.py">单独下载 gamehub-sync.py</a>
                    <a class="btn" href="__API_BASE__/downloads/gamehub-config.example.json">单独下载配置模板</a>
                    <a class="btn" href="__API_BASE__/downloads/start-silent.vbs">单独下载静默启动脚本</a>
                  </div>
                </section>

                <section class="section">
                  <h2><span class="step-num">3</span> 浏览器油猴同源同步（WeGame 暗区战绩 + 雀魂全段位）</h2>
                  <div class="grid-2">
                    <div class="mini-card">
                      <h3>🎯 暗区突围：无限（WeGame 网页战绩）</h3>
                      <p>在 Chrome / Edge 安装 <strong>Tampermonkey（篡改猴）</strong> 后点击顶部「一键安装油猴脚本」。点油猴菜单「⚙️ 配置荒溯 GameHub 令牌」填入 Token；之后平时打开一次 WeGame 网页版暗区战绩页，脚本自动静默捕获并同步段位、资产、撤离率与近期对局。</p>
                    </div>
                    <div class="mini-card">
                      <h3>🀄 雀魂麻将（铜 / 银 / 金 / 友人全段位）</h3>
                      <p>同一套油猴脚本支持 <code>game.maj-soul.com</code> 网页大厅——登录后 1 秒自动同步四麻/三麻段位与 PT（不依赖金之间门槛）。若已达金之间及以上，还可在插件后台「雀魂麻将」标签直接开启免 Cookie 的「雀魂牌谱屋」每 6 小时自动拉取。</p>
                    </div>
                  </div>
                </section>

                <section class="section">
                  <h2><span class="step-num">4</span> 常见非 Steam 游戏进程名速查（添加到 gamehub-config.json）</h2>
                  <table>
                    <thead><tr><th>游戏名称</th><th>推荐 game_key</th><th>平台标签</th><th>常见 Windows 进程名</th></tr></thead>
                    <tbody>
                      <tr><td>暗区突围：无限</td><td><code>arena</code></td><td>WeGame 端游</td><td><code>UAGame.exe</code> / <code>UAGame-Win64-Shipping.exe</code> / <code>ABInfinite.exe</code></td></tr>
                      <tr><td>英雄联盟（对局时长）</td><td><code>lol</code></td><td>国服 · LCU</td><td><code>League of Legends.exe</code></td></tr>
                      <tr><td>三角洲行动</td><td><code>delta-force</code></td><td>WeGame</td><td><code>DeltaForceClient-Win64-Shipping.exe</code></td></tr>
                      <tr><td>鸣潮</td><td><code>wuwa</code></td><td>PC 端游</td><td><code>Client-Win64-Shipping.exe</code></td></tr>
                      <tr><td>原神</td><td><code>genshin</code></td><td>PC 端游</td><td><code>YuanShen.exe</code></td></tr>
                      <tr><td>崩坏：星穹铁道</td><td><code>starrail</code></td><td>PC 端游</td><td><code>StarRail.exe</code></td></tr>
                    </tbody>
                  </table>
                </section>

                <section class="section">
                  <h2><span class="step-num">5</span> 开放 REST / Webhook 接口（Playnite 或自定义脚本接入）</h2>
                  <p style="margin:0 0 0.6rem;color:var(--muted);font-size:0.86rem;">
                    支持任意客户端（Playnite 插件、快捷指令、国内定时脚本）通过标准 JSON Webhook 推送数据，所有写入接口需附带请求头 <code>X-GameHub-Token</code>：
                  </p>
                  <div class="code-wrap">
                    <button class="copy-btn" onclick="copyCode(this)">复制</button>
                    <pre><code># 1) 上报游玩时长（自动计入每日热力图与总时长）
curl -X POST "__API_BASE__/sessions" \\
  -H "Content-Type: application/json" \\
  -H "X-GameHub-Token: YOUR_TOKEN" \\
  -d '{"gameKey":"arena","gameName":"暗区突围：无限","platform":"WeGame 端游","minutes":45}'

# 2) 上报自定义战绩档案（暗区 / LoL / 雀魂 / 任意游戏通用）
curl -X POST "__API_BASE__/profiles" \\
  -H "Content-Type: application/json" \\
  -H "X-GameHub-Token: YOUR_TOKEN" \\
  -d '{"gameKey":"arena","playerName":"荒溯","rankText":"传说","syncSource":"wegame-bridge","metrics":{"extractionRate":"56.2%","totalAssets":"4,850 万","kdRatio":"3.4"}}'

# 3) 公开只读接口（供任意 Halo 主题二次开发调用）
# GET __API_BASE__/overview
# GET __API_BASE__/heatmap?startDate=2026-01-01&endDate=2026-12-31</code></pre>
                  </div>
                </section>
              </div>
              <script>
                function copyCode(btn) {
                  const code = btn.parentElement.querySelector('pre')?.innerText || '';
                  navigator.clipboard?.writeText(code).then(() => {
                    btn.textContent = '已复制 ✓';
                    setTimeout(() => btn.textContent = '复制', 1800);
                  });
                }
                fetch('__API_BASE__/health').then(r => r.json()).then(d => {
                  const el = document.getElementById('gh-live-status');
                  if (!el) return;
                  if (d.tokenConfigured) {
                    el.className = 'badge ok';
                    el.textContent = '● 插件运行正常 · 令牌已配置';
                  } else {
                    el.className = 'badge warn';
                    el.textContent = '▲ 插件已启动 · 尚未配置推送令牌';
                  }
                }).catch(() => {});
              </script>
            </body>
            </html>
            """
            .replace("__SITE_URL__", u)
            .replace("__API_BASE__", api);
    }

    public String renderStandalonePageHtml(SiteInfo site) {
        String u = esc(site.baseUrl());
        String api = u + "/apis/api.gamehub.huangsu.me/v1alpha1";
        return """
            <!doctype html>
            <html lang="zh-CN">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <title>游戏档案中心 · GameHub</title>
              <style>
                :root {
                  color-scheme: light dark;
                  --bg: #f3f5f6; --card: rgba(255,255,255,0.88); --soft: rgba(15,23,42,0.035);
                  --ink: #0f172a; --muted: #52606d; --line: rgba(15,23,42,0.1);
                  --teal: #0e7c74; --teal-rgb: 14 124 116; --coral: #e15a5a;
                  --hm0: rgba(15,23,42,0.06); --hm1: #cbeee7; --hm2: #7ad5ca; --hm3: #2eb2a6; --hm4: #0e7c74;
                }
                @media (prefers-color-scheme: dark) {
                  :root {
                    --bg: #0f1215; --card: rgba(24,28,33,0.88); --soft: rgba(255,255,255,0.05);
                    --ink: #f1f5f9; --muted: #94a3b8; --line: rgba(255,255,255,0.11);
                    --teal: #5eead4; --teal-rgb: 94 234 212;
                    --hm0: rgba(255,255,255,0.06); --hm1: rgba(42,152,144,0.34); --hm2: rgba(54,188,176,0.56); --hm3: rgba(78,205,196,0.78); --hm4: #84f2e8;
                  }
                }
                * { box-sizing: border-box; }
                body { margin: 0; background: var(--bg); color: var(--ink); font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", "PingFang SC", sans-serif; }
                .wrap { max-width: 1120px; margin: 0 auto; padding: 2rem 1.15rem 4rem; }
                .topbar { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 0.8rem; margin-bottom: 1.5rem; }
                .topbar h1 { margin: 0; font-size: 1.55rem; letter-spacing: -0.02em; }
                .topbar p { margin: 0.2rem 0 0; font-size: 0.85rem; color: var(--muted); }
                .nav-btns { display: flex; gap: 0.5rem; flex-wrap: wrap; }
                .btn {
                  padding: 0.45rem 0.85rem; border-radius: 999px; border: 1px solid var(--line);
                  background: var(--card); color: var(--ink); text-decoration: none; font-size: 0.8rem; font-weight: 600;
                }
                .btn:hover { border-color: var(--teal); color: var(--teal); }
                .panel { background: var(--card); border: 1px solid var(--line); border-radius: 1.05rem; padding: 1.15rem 1.25rem; margin-bottom: 1.25rem; }
                .hm-head { display: flex; align-items: center; justify-content: space-between; gap: 0.75rem; flex-wrap: wrap; margin-bottom: 0.85rem; }
                .hm-head h2 { margin: 0; font-size: 1rem; }
                .hm-grid { display: grid; grid-auto-flow: column; grid-template-rows: repeat(7, 14px); grid-auto-columns: 14px; gap: 3.5px; overflow-x: auto; padding-bottom: 0.35rem; }
                .hm-cell { width: 14px; height: 14px; border-radius: 3.5px; background: var(--hm0); }
                .hm-cell[data-lv="1"] { background: var(--hm1); }
                .hm-cell[data-lv="2"] { background: var(--hm2); }
                .hm-cell[data-lv="3"] { background: var(--hm3); }
                .hm-cell[data-lv="4"] { background: var(--hm4); }
                .grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(310px, 1fr)); gap: 1rem; }
                .card { background: var(--card); border: 1px solid var(--line); border-radius: 1rem; overflow: hidden; display: flex; flex-direction: column; }
                .banner { position: relative; aspect-ratio: 460/175; background: #13191d; overflow: hidden; }
                .banner img { width: 100%; height: 100%; object-fit: cover; display: block; }
                .scrim { position: absolute; inset: 0; background: linear-gradient(180deg, rgba(10,14,18,0.28), rgba(10,14,18,0.88)); }
                .btop { position: absolute; top: 0.6rem; left: 0.65rem; right: 0.65rem; display: flex; justify-content: space-between; gap: 0.4rem; }
                .pill { padding: 0.16rem 0.54rem; border-radius: 999px; font-size: 0.68rem; font-family: ui-monospace, monospace; background: rgba(12,18,22,0.68); color: #f1f5f9; border: 1px solid rgba(255,255,255,0.18); }
                .bbot { position: absolute; left: 0.75rem; right: 0.75rem; bottom: 0.62rem; display: flex; align-items: flex-end; justify-content: space-between; gap: 0.5rem; color: #fff; }
                .bbot h3 { margin: 0; font-size: 1rem; }
                .bbot small { opacity: 0.8; font-size: 0.74rem; }
                .rank { font-family: ui-monospace, monospace; font-size: 0.72rem; font-weight: 700; padding: 0.2rem 0.5rem; border-radius: 0.5rem; background: rgba(14,124,116,0.88); }
                .body { padding: 0.9rem; display: flex; flex-direction: column; gap: 0.65rem; flex: 1; }
                .stats { display: grid; grid-template-columns: repeat(2, 1fr); gap: 0.48rem; }
                .stat { padding: 0.48rem 0.6rem; border-radius: 0.6rem; background: var(--soft); border: 1px solid var(--line); }
                .stat span { display: block; font-size: 0.68rem; color: var(--muted); }
                .stat strong { font-family: ui-monospace, monospace; font-size: 0.85rem; }
                .foot { margin-top: auto; padding-top: 0.5rem; border-top: 1px solid var(--line); display: flex; justify-content: space-between; font-size: 0.72rem; color: var(--muted); }
              </style>
            </head>
            <body>
              <div class="wrap">
                <div class="topbar">
                  <div>
                    <h1 id="gh-h1">非 Steam 战绩档案</h1>
                    <p id="gh-sub">正在加载游戏数据…</p>
                  </div>
                  <div class="nav-btns">
                    <a class="btn" href="/">← 返回首页</a>
                    <a class="btn" href="__API_BASE__/guide">📖 配置与脚本指南</a>
                  </div>
                </div>
                <div class="panel">
                  <div class="hm-head">
                    <h2>近 180 天游玩热力图</h2>
                    <span id="gh-hm-summary" style="font-size:0.8rem;color:var(--muted);font-family:ui-monospace,monospace;">加载中…</span>
                  </div>
                  <div class="hm-grid" id="gh-hm-grid"></div>
                </div>
                <div class="grid" id="gh-cards"></div>
              </div>
              <script>
                const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
                const fmtM = m => !m ? '—' : m < 60 ? m + ' 分钟' : (m / 60).toFixed(1) + ' h';
                const lv = m => !m ? 0 : m < 45 ? 1 : m < 120 ? 2 : m < 240 ? 3 : 4;
                Promise.all([
                  fetch('__API_BASE__/overview').then(r => r.json()),
                  fetch('__API_BASE__/heatmap').then(r => r.json())
                ]).then(([ov, hm]) => {
                  document.getElementById('gh-h1').textContent = ov.sectionTitle || '非 Steam 战绩档案';
                  document.getElementById('gh-sub').textContent = ov.sectionSubtitle || '';
                  const dayMap = new Map();
                  (hm.items || []).forEach(it => {
                    const s = it.spec || {};
                    dayMap.set(s.date, (dayMap.get(s.date) || 0) + (Number(s.playtimeMinutes) || 0));
                  });
                  const today = new Date(); today.setHours(0,0,0,0);
                  const cells = []; let total = 0, active = 0;
                  for (let i = 179; i >= 0; i--) {
                    const d = new Date(today); d.setDate(today.getDate() - i);
                    const ds = d.toISOString().slice(0,10);
                    const mins = dayMap.get(ds) || 0;
                    if (mins > 0) { active++; total += mins; }
                    cells.push(`<div class="hm-cell" data-lv="${lv(mins)}" title="${ds} · ${mins > 0 ? fmtM(mins) : '无记录'}"></div>`);
                  }
                  document.getElementById('gh-hm-grid').innerHTML = cells.join('');
                  document.getElementById('gh-hm-summary').textContent = `活跃 ${active} 天 · 累计 ${fmtM(total)}`;

                  const all = [...(ov.featured || []), ...(ov.customGames || [])];
                  document.getElementById('gh-cards').innerHTML = all.map(g => {
                    const m = g.metrics || {};
                    const pairs = g.gameKey === 'arena'
                      ? [['撤离率', m.extractionRate || '—'], ['仓库资产', m.totalAssets || '—'], ['K/D', m.kdRatio || '—'], ['累计时长', fmtM(g.totalPlaytimeMinutes)]]
                      : g.gameKey === 'lol'
                        ? [['单双排', m.soloRank || g.rankText || '—'], ['灵活组排', m.flexRank || '—'], ['胜率', m.recentWinRate || '—'], ['等级', m.level ? 'Lv.' + m.level : fmtM(g.totalPlaytimeMinutes)]]
                        : g.gameKey === 'majsoul'
                          ? [['四麻段位', m.rank4p || g.rankText || '—'], ['三麻/PT', m.rank3p || g.rankSubText || '—'], ['和/铳率', m.agariRate ? m.agariRate + '/' + (m.houjuuRate || '—') : '—'], ['累计时长', fmtM(g.totalPlaytimeMinutes)]]
                          : [['状态', g.statusText || '游玩中'], ['累计时长', fmtM(g.totalPlaytimeMinutes)]];
                    return `<article class="card">
                      <div class="banner">
                        ${g.coverUrl ? `<img src="${esc(g.coverUrl)}" alt="${esc(g.gameName)}" loading="lazy" />` : ''}
                        <div class="scrim"></div>
                        <div class="btop"><span class="pill">${esc(g.platform || 'PC')}</span><span class="pill">${g.synced ? '已同步' : '待同步'}</span></div>
                        <div class="bbot"><div><h3>${esc(g.gameName)}</h3><small>${esc(g.playerName || g.serverName || '实时档案')}</small></div>${g.rankText ? `<span class="rank">${esc(g.rankText)}</span>` : ''}</div>
                      </div>
                      <div class="body">
                        <div class="stats">${pairs.map(([k, v]) => `<div class="stat"><span>${esc(k)}</span><strong>${esc(v)}</strong></div>`).join('')}</div>
                        <div class="foot"><span>${esc(g.syncSource || '等待首次推送')}</span><span>${esc(g.lastPlayedDate || '')}</span></div>
                      </div>
                    </article>`;
                  }).join('');
                });
              </script>
            </body>
            </html>
            """
            .replace("__SITE_URL__", u)
            .replace("__API_BASE__", api);
    }

    private static String firstHeader(ServerHttpRequest req, String name) {
        String v = req.getHeaders().getFirst(name);
        if (v == null) return "";
        int comma = v.indexOf(',');
        return (comma > 0 ? v.substring(0, comma) : v).trim();
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
