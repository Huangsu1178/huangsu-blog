# 氢·简 · 荒溯定制版

一款面向个人博客与独立创作者的 Halo 主题。它保留 Hydro-Minim 的灰白纸面、Space Mono、细线框和低饱和配色，并加入首页技术贴纸、内容侧栏、可交互氢粒子、分时问候、渐进式图片状态，以及会随指针与环境光响应的深浅色清透描边材质。

本仓库是荒溯维护的定制版本，基于 [liuyiwuqing/halo-theme-hydro-minim](https://github.com/liuyiwuqing/halo-theme-hydro-minim) 继续开发，不是上游官方发行版。首页贴纸、侧栏、问候与粒子体验参考了 GPL-3.0 项目 [chengzhongxue/halo-theme-hao](https://github.com/chengzhongxue/halo-theme-hao) 的设计方向，并使用本主题自己的 Thymeleaf、TypeScript 与 CSS 重新实现。

![Hydro-Minim 主题预览](./docs/promotion/hydro-minim-promo-hero.png)

## 这版有什么

- 首页采用 58/42 首屏舞台：提供 106 项技术栈、应用、网站、游戏与工具标签资源库，默认精选 14 项；后台可按类别关键词或具体名称搜索添加，可开启无重复随机展示，或切换为支持 Iconify 图标的自定义个人标签。
- 桌面端个人资料卡进入 Hero 右列，轻言、微信、瞬间和最近发布继续组成下方内容侧栏；平板与手机恢复 Hero 文章索引和完整纵向侧栏，插件或数据缺失时安全降级。
- 背景氢粒子支持数量、尺寸、透明度、轨道、鼠标交互半径与强度配置，并适配深浅色；红青环境光晕会低幅呼吸和缓慢漂移。
- 首页卡片、贴纸、列表与侧栏取消背景模糊，仅以极低透明色、细边线和鼠标聚光区分结构，让粒子直接穿过内容层。
- 图片使用渐进式加载、静态占位和安静失败态；失败后保持布局，不显示破损位图。
- 首页按访客本地时间显示每会话一次的问候语，并复用主题内置通知组件。
- 适配轻言（Hitokoto Hub）：提供 Hydro 风格 `/hitokoto` 页面、首页侧栏随机轻言、可配置自动换句，以及一行 HTML 声明式嵌入。
- 贴纸、Hero、侧栏个人卡、About 与页脚正文支持站长可信 HTML；社交身份可按“跳转链接、展开气泡、静态标签”三种方式展示。
- 登录与退出页采用氢轨身份舞台和透明任务面板，404/错误页提供首页与归档双恢复入口；三者均支持深浅色、背景粒子和减少动态。
- 提供文章、分类、标签、归档、关于、留言与多种 Halo 插件页面。
- 运行时保持 Halo 原生 Thymeleaf + TypeScript + CSS，不引入 React 或第三方粒子库。

## 安装

要求 Halo `>= 2.25.0`。

1. 打开 [GitHub Releases](https://github.com/Huangsu1178/halo-theme-hydro-minim/releases)。
2. 下载正式附件 `halo-theme-hydro-minim-<版本号>.zip`。
3. 在 Halo Console 的“外观 → 主题”中上传 ZIP，安装或升级后启用。

> [!IMPORTANT]
> 不要下载 GitHub 自动生成的 `Source code (zip)` 或 `Source code (tar.gz)`。源码压缩包不包含构建生成的完整 `templates/`，直接安装可能出现 `Template index not found` 或首页 404。请只使用 Release 附件中的主题安装包。

当前版本的本地构建产物为：

```text
dist/halo-theme-hydro-minim-1.0.1-huangsu.10.zip
```

## 主要配置

配置入口：`Halo Console → 外观 → 主题 → 氢·简 · 荒溯定制版 → 设置`。

| 配置区域   | 能力                                                           |
| ---------- | -------------------------------------------------------------- |
| 品牌与导航 | Logo、站点名、菜单、搜索与快捷入口                             |
| 视觉与动效 | 深浅色、全局动效、背景氢粒子总开关                             |
| 背景氢粒子 | 桌面/手机数量、大小、透明度、轨道、鼠标交互半径与强度          |
| 首页贴纸   | 106 项分类可搜索标签库、随机抽取、Iconify 自定义标签与官网链接 |
| 首页问候   | 分时文案、起止小时与无匹配时的回退文案                         |
| 首页侧栏   | 个人卡、站点统计、随机轻言、微信二维码、瞬间和最近发布         |
| 内容与媒体 | Hero 图片或视频、封面、分页、分享与评论区                      |
| 插件页面   | 轻言分类/点赞/嵌入，以及友链、瞬间、图库、Steam 等适配         |

减少动态偏好、系统省流量模式或关闭全局动效时，粒子和循环贴纸会自动停止或切换为静态布局。二维码未配置、瞬间插件不可用或文章为空时，对应卡片不会留下无效占位。

更完整的站长说明见 [主题使用教程](./docs/theme-usage-guide.md)，功能与降级策略见 [主题功能说明](./docs/theme-features.md)。

## 正文 HTML 与无链接社交身份

首页贴纸描述、Hero 描述、侧栏个人卡简介、About 三段正文和页脚描述会按站长可信 HTML 渲染。例如可直接嵌入一条自动换句的轻言：

```html
<strong>此刻：</strong>
<span data-hydro-hitokoto data-hydro-hitokoto-effect="typewriter-center" data-hydro-hitokoto-auto-refresh="15"></span>
```

社交项的跳转链接不再必填。填写有效链接时正常跳转；链接留空或为 `#`、同时填写“气泡内容”时，点击项目会用原生可键盘操作的气泡展示 QQ 号等联系方式；两者都为空时只显示名称和图标。为兼容旧默认配置，单独填写 `#` 仍表示禁用且不展示；链接与气泡同时填写时以链接为准。

这些配置通过 `th:utext` 输出，不会替站长清洗 HTML。只应填写自己审阅过的标记，不要把访客输入或不可信第三方脚本写入这些字段；轻言插件返回的句子仍由前端作为纯文本写入。

## 轻言插件接入

安装并启用 [imorisun/plugin-hitokoto-hub](https://github.com/imorisun/plugin-hitokoto-hub) 后，插件原生 `/hitokoto` 路由会自动使用主题的 Hydro 适配界面。主轻言卡先返回稳定骨架，接近视口时再读取内容；主题设置中的“插件页面 -> 轻言”可以控制分类轨、点赞、展示效果、自动换句秒数和声明式嵌入生成器，“首页 -> 首页侧栏贴纸”可以控制轻言卡片、指定分类、独立展示效果和侧栏自动换句秒数。

在文章、自定义页面或高级 HTML 注入中加入下面一行，即可显示随机轻言：

```html
<span data-hydro-hitokoto></span>
```

需要固定分类并显示作者、来源时：

```html
<blockquote
  data-hydro-hitokoto
  data-hydro-hitokoto-categories="分类-a,分类-c,分类-e"
  data-hydro-hitokoto-effect="typewriter-center"
  data-hydro-hitokoto-auto-refresh="30"
  data-hydro-hitokoto-lazy="true"
  data-hydro-hitokoto-show-meta="true"
  data-hydro-hitokoto-fallback="今天也要保持好奇。"
></blockquote>
```

`/hitokoto` 页面底部可以直接多选分类、效果和自动刷新秒数，即时预览并一键复制上述 HTML。`data-hydro-hitokoto-categories` 接受逗号分隔的分类元数据名称；效果可选 `typewriter-center`、`typewriter`、`center`、`fade` 或 `none`。`data-hydro-hitokoto-auto-refresh` 使用秒为单位，`0` 或省略表示不自动刷新；手动刷新会重新计时，页面进入后台时暂停。主题只把插件返回内容作为纯文本安全写入 DOM，不会执行句子中的 HTML。动态插入节点后可调用 `window.HydroHitokoto.scan()`；也可通过 `window.HydroHitokoto.random(category)` 获取一句，或用 `window.HydroHitokoto.refresh(target)` 刷新指定嵌入节点。

## 开发

```bash
pnpm install
pnpm test
pnpm run check
pnpm run build
```

只修改源文件；`templates/` 与 `dist/` 由构建命令生成。

关键入口：

- `src/modules/home-poster*.html`、`src/modules/home/`：首页贴纸、主内容与侧栏模板。
- `src/assets/background-particles.ts`：背景粒子、主题调色和鼠标交互。
- `src/assets/home-greeting.ts`：分时问候与会话去重。
- `src/assets/hitokoto.ts`：轻言公开 API、页面/侧栏刷新和声明式 HTML 嵌入。
- `src/assets/media-load.ts`：渐进式媒体加载与失败状态。
- `src/assets/styles/main.css`：主题视觉 token、清透描边材质和响应式布局。
- `settings.yaml`：Halo Console 中可见的主题配置。
- `theme.yaml`：主题名称、作者、版本与兼容信息。

开发约定和构建细节见 [AI 开发指南](./docs/ai-development-guide.md)。

## 上游与许可

- 上游项目：[liuyiwuqing/halo-theme-hydro-minim](https://github.com/liuyiwuqing/halo-theme-hydro-minim)
- Hao 灵感来源：[chengzhongxue/halo-theme-hao](https://github.com/chengzhongxue/halo-theme-hao)
- 本定制仓库：[Huangsu1178/halo-theme-hydro-minim](https://github.com/Huangsu1178/halo-theme-hydro-minim)

本项目遵循仓库中的 [GPL-3.0 License](./LICENSE)。二次发布时请保留上游作者、许可证与修改说明。
