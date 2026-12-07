# 荒溯小站 (huangsu.me) — Halo 2 完整博客套件

本仓库收录 [荒溯小站](https://huangsu.me) 基于 **Halo 2.27 + PostgreSQL 16** 定制开发的整套博客工程，包含定制主题、两款自研插件与脱敏部署编排。

## 目录结构

```text
.
├── deploy/
│   ├── docker-compose.yml            # Halo 2.27 + PostgreSQL 16 Docker Compose 编排
│   └── .env.example                  # 环境变量示例模板
├── themes/
│   └── halo-theme-hydro-minim/       # 「氢·简 · 荒溯定制版」主题 (v1.0.1-huangsu.36)
└── plugins/
    ├── halo-plugin-gamehub/          # 自研跨平台游戏聚合插件 (v1.1.0)
    └── halo-plugin-hydro-ui/         # 自研后台/个人中心氢·简视觉增强插件 (v1.0.0)
```

## 模块亮点

### 1. 定制主题：`halo-theme-hydro-minim` (`1.0.1-huangsu.36`)
- **视觉语言**：清透描边玻璃材质、深浅色双模式、青/珊瑚双色呼吸氛围光场、自托管字体栈（`HarmonyOS Sans` + `JetBrains Mono` + `LXGW WenKai Screen`）。
- **动效与交互引擎 (`hydro-motion.js`)**：帧率无关指数阻尼、临界阻尼顶栏伸缩形态、全站卡片微光边界 + 3D 阻尼卡牌（最新文章、侧栏卡片、首页无边界滚动贴纸墙）、多预设光标与滚动渐显。
- **全站体验精修**：
  - 统一重构登录 / 注册 / 退出 / 找回密码 / TOTP 两步验证与全局「提醒登录」弹窗为「荒溯数字通行证」视觉风格；
  - 重构公开作者主页（`/authors/*`）为双栏数字通行证与中文快捷入口；
  - 深度定制 Steam / GameHub 游戏档案页与轻言（Hitokoto）沉浸页；
  - 全站 `user-select` 分级防误选、防幽灵拖图，以及个人标签气泡、统计快跳、轻言一键复制、徽标彩蛋等非选中微交互。

### 2. 自研插件：`halo-plugin-gamehub` (`v1.1.0`)
- 聚合非 Steam 游戏数据（暗区突围端游、英雄联盟国服、雀魂麻将及自定义游戏），提供公开接口 `/apis/api.gamehub.huangsu.me/v1alpha1/overview` 与跨平台游玩热力图。
- `src/main/resources/client/` 内置本地同步脚本与油猴桥接脚本（附脱敏配置示例 `gamehub-config.example.json`）。

### 3. 自研插件：`halo-plugin-hydro-ui` (`v1.0.0`)
- 通过 Halo 2.27 官方 ESM UI 插件规范（`console/ui-plugin.json`）无侵入地同时接管 `/console`（管理控制台）与 `/uc`（个人中心）。
- 注入「氢·简」浅色清透同款字体、纸底、磨砂品牌侧栏、青色流体胶囊菜单、个人中心数字通行证与快捷入口，同时保护文章编辑器专注区，支持后台一键启停。

## 快速部署与构建

### 部署 Halo + PostgreSQL
```bash
cd deploy
cp .env.example .env
# 编辑 .env 填入 HALO_DB_PASSWORD
docker compose up -d
```

### 安装定制主题
将 `themes/halo-theme-hydro-minim` 放入 Halo 数据目录的 `themes/` 下并在后台启用（或打包为 zip 上传安装）。

### 编译自研插件（JDK 21 + Gradle）
```bash
# GameHub 插件
cd plugins/halo-plugin-gamehub && gradle jar

# Hydro UI 插件
cd plugins/halo-plugin-hydro-ui && gradle jar
```
生成的 JAR 位于各自 `build/libs/` 目录，在 Halo 后台「插件管理」上传安装并启用即可。
