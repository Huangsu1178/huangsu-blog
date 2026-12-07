# Contributing

欢迎对本仓库中的定制主题或自研插件提出建议、反馈问题或提交改进 PR。

## 本地校验清单

提交改动前请确保通过以下检查：

1. **JavaScript 语法检查（Node V8）**
   ```bash
   node --check themes/halo-theme-hydro-minim/templates/assets/js/hydro-motion.js
   node --check themes/halo-theme-hydro-minim/templates/assets/js/hydro-auth.js
   # ES Module 校验
   cp plugins/halo-plugin-hydro-ui/src/main/resources/console/main.js /tmp/hydro-ui-main.mjs
   node --check /tmp/hydro-ui-main.mjs
   ```
2. **插件构建验证（JDK 21 + Gradle 8）**
   ```bash
   (cd plugins/halo-plugin-gamehub && gradle jar)
   (cd plugins/halo-plugin-hydro-ui && gradle jar)
   ```
3. **前端与隐私规范**
   - 修改主题 CSS/JS 后，同步在 `templates/modules/head-enhancements.html` 中递增 `?v=N` 查询参数并更新 `theme.yaml` 版本号；
   - 确保前台改动同时兼顾浅色 / 深色模式与 `prefers-reduced-motion` 降级；
   - 切勿提交 `.env`、`gamehub-config.json`、真实服务器 IP、Token 或任何个人凭据。
