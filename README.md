<div align="center">

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="themes/halo-theme-hydro-minim/templates/assets/brand/huangsu-station-lockup-dark.svg" />
  <source media="(prefers-color-scheme: light)" srcset="themes/halo-theme-hydro-minim/templates/assets/brand/huangsu-station-lockup.svg" />
  <img alt="荒溯小站" src="themes/halo-theme-hydro-minim/templates/assets/brand/huangsu-station-lockup.svg" height="58" />
</picture>

<br />

**荒溯小站 (`huangsu.me`) — Halo 2 全栈定制博客套件**

*清透描边玻璃材质 · 帧率无关阻尼动效 · 跨平台游戏聚合 · 前后台统一「氢·简」设计语言*

<p>
  <a href="https://huangsu.me"><img src="https://img.shields.io/badge/Live-huangsu.me-14948B?style=flat-square" alt="Live Site" /></a>
  <a href="https://github.com/Huangsu1178/huangsu-blog/releases"><img src="https://img.shields.io/github/v/release/Huangsu1178/huangsu-blog?style=flat-square&color=14948B&label=Release" alt="Release" /></a>
  <a href="https://github.com/Huangsu1178/huangsu-blog/actions/workflows/ci.yml"><img src="https://img.shields.io/github/actions/workflow/status/Huangsu1178/huangsu-blog/ci.yml?style=flat-square&label=CI" alt="CI" /></a>
  <img src="https://img.shields.io/badge/Halo-2.27%2B-181B1F?style=flat-square" alt="Halo 2.27+" />
  <img src="https://img.shields.io/badge/Java-21-E65C58?style=flat-square" alt="Java 21" />
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-GPL--3.0%20%2F%20MIT-5C6570?style=flat-square" alt="License" /></a>
</p>

[在线站点](https://huangsu.me) · [Release 产物下载](https://github.com/Huangsu1178/huangsu-blog/releases) · [更新日志](CHANGELOG.md) · [安全说明](SECURITY.md) · [问题反馈](https://github.com/Huangsu1178/huangsu-blog/issues)

</div>

---

## 整体架构

本仓库收录 [荒溯小站](https://huangsu.me) 基于 **Halo 2.27 + PostgreSQL 16** 打造的完整博客工程，将定制前台主题、两款自研 Halo 2 插件与脱敏容器部署编排统一收口，支持开箱构建与一键发布。

```mermaid
flowchart LR
  User["访客 / 站长浏览器"] --> CF["Cloudflare CDN & Tunnel"]
  CF --> Halo["Halo 2.27 容器"]
  Halo --> PG[("PostgreSQL 16")]
  subgraph Custom["本仓库定制套件"]
    Theme["halo-theme-hydro-minim\n前台主题 v1.0.1-huangsu.37"]
    GameHub["halo-plugin-gamehub\n跨平台游戏聚合 v1.1.0"]
    HydroUI["halo-plugin-hydro-ui\n后台/个人中心视觉 v1.0.0"]
  end
  Halo --- Theme
  Halo --- GameHub
  Halo --- HydroUI
  PC["本地端游同步脚本 / 油猴桥接"] -.-> GameHub
```

## 套件清单

| 模块 | 路径 | 当前版本 | 协议 | 核心能力 |
| :--- | :--- | :--- | :--- | :--- |
| **氢·简 定制主题** | `themes/halo-theme-hydro-minim/` | `1.0.1-huangsu.37` | GPL-3.0 | 首页 3D 阻尼卡牌与无边界贴纸墙、临界阻尼顶栏、Solar 双阶细线图标系统、数字通行证认证体系、作者主页、Steam/GameHub 档案页、轻言页与全站微交互 |
| **GameHub 插件** | `plugins/halo-plugin-gamehub/` | `1.1.0` | MIT | 聚合暗区突围端游、LOL 国服、雀魂及自定义游戏游玩时长与战绩，内置桌面静默同步客户端与油猴脚本 |
| **Hydro UI 插件** | `plugins/halo-plugin-hydro-ui/` | `1.0.0` | MIT | 基于 Halo 2.27 官方 ESM 插件规范，同时为 `/console` 与 `/uc` 注入同款浅色清透主题与品牌侧栏，保护编辑器专注区 |
| **部署编排模板** | `deploy/` | — | MIT | 脱敏版 `docker-compose.yml` 与 `.env.example`，开箱启动 Halo 2.27 + PostgreSQL 16 |

---

## 核心特性

### 1. 前台主题 `halo-theme-hydro-minim`
- **视觉与排版**：自托管精简字体栈（`HarmonyOS Sans` + `JetBrains Mono` + `LXGW WenKai Screen`），深浅色双模式，青绿/珊瑚双色呼吸氛围光场与定制 `::selection` 选区高亮。
- **帧率无关动效引擎 (`hydro-motion.js`)**：
  - 60Hz–240Hz 手感一致的指数阻尼与临界阻尼顶栏伸缩形态；
  - 最新文章、侧栏卡片、首页无边界 3 列滚动贴纸墙均支持 3D 阻尼倾角、近场微光边界与斜向镜面水光；
  - 支持 `quiet-flow` / `hydro-ripple` / `star-chart` / `minimal` 四套预设及 `prefers-reduced-motion` 自动降级。
- **精细交互与页面重塑**：
  - 统一重构登录、注册、退出、找回密码、TOTP 两步验证与全站「提醒登录」弹窗为**荒溯数字通行证**；
  - 重构公开作者主页（`/authors/*`）为双栏数字通行证与中文快捷入口；
  - 全站分级 `user-select` 防误选 + 防图片幽灵拖拽，搭配个人标签气泡、统计快跳、轻言一键复制、品牌 `H` 徽标彩蛋等非选中微交互。

### 2. 自研插件 `halo-plugin-gamehub`
- 提供公开只读聚合接口 `/apis/api.gamehub.huangsu.me/v1alpha1/overview`，与前台 `/steam` 页无缝联动渲染跨平台热力图与战绩卡片。
- `plugins/halo-plugin-gamehub/src/main/resources/client/` 内含 Windows 静默端游时长同步脚本与浏览器油猴桥接脚本（附配置示例 `gamehub-config.example.json`）。

### 3. 自研插件 `halo-plugin-hydro-ui`
- 零侵入 Halo 核心镜像，依托 Halo 2.27 官方 `console/ui-plugin.json`（ESM）自动同时加载到 `/console` 与 `/uc`，支持后台「插件管理」随时一键启停。
- 复用前台自托管字体，提供浅纸底、磨砂玻璃侧栏、青色流体胶囊激活态、`/uc/profile` 数字通行证名片与「公开主页 ↗」快捷入口，并在文章编辑器路由自动切换纯净写作态。

---

## 快速使用

### 方式一：直接下载 Release 预打包产物（推荐）
前往 [GitHub Releases](https://github.com/Huangsu1178/huangsu-blog/releases) 下载对应版本的现成安装包：
- `halo-theme-hydro-minim-*.zip` → Halo 后台「外观 → 主题 → 安装主题 → 本地上传」
- `gamehub-*.jar` → Halo 后台「插件 → 安装插件 → 本地上传」
- `hydro-ui-*.jar` → Halo 后台「插件 → 安装插件 → 本地上传」

### 方式二：容器部署 Halo 2 + PostgreSQL 16
```bash
cd deploy
cp .env.example .env
# 编辑 .env 设置强密码 HALO_DB_PASSWORD
docker compose up -d
```

### 方式三：从源码构建插件（JDK 21 + Gradle 8）
```bash
# 构建 GameHub 插件
cd plugins/halo-plugin-gamehub && gradle jar

# 构建 Hydro UI 插件
cd plugins/halo-plugin-hydro-ui && gradle jar
```
产物位于各自 `build/libs/` 目录。

---

## 目录结构

```text
.
├── .github/
│   ├── ISSUE_TEMPLATE/               # Bug 反馈与功能建议表单模板
│   ├── PULL_REQUEST_TEMPLATE.md      # PR 审查清单
│   ├── dependabot.yml                # GitHub Actions 依赖更新配置
│   └── workflows/
│       ├── ci.yml                    # JS V8 语法、CSS 括号与双插件 Gradle 编译校验
│       └── release.yml               # 打 Tag 自动打包主题 ZIP、编译插件 JAR 并发布 Release
├── deploy/
│   ├── docker-compose.yml            # Halo 2.27 + PostgreSQL 16 编排
│   └── .env.example                  # 脱敏环境变量示例
├── themes/
│   └── halo-theme-hydro-minim/       # 定制主题完整目录
├── plugins/
│   ├── halo-plugin-gamehub/          # 跨平台游戏聚合插件源码
│   └── halo-plugin-hydro-ui/         # 后台与个人中心视觉增强插件源码
├── CHANGELOG.md
├── CONTRIBUTING.md
├── SECURITY.md
└── LICENSE
```

## 开源协议

- 仓库根协议与 `themes/halo-theme-hydro-minim/` 沿用上游主题协议 **[GPL-3.0](LICENSE)**。
- 自研插件 `plugins/halo-plugin-gamehub/`、`plugins/halo-plugin-hydro-ui/` 及 `deploy/` 编排模板采用 **[MIT](plugins/halo-plugin-hydro-ui/LICENSE)** 协议。
