# Security Policy

## 敏感信息自查原则

本仓库严格遵循**零密钥入库**规范：
- 所有生产环境密码、数据库凭据、Cloudflare API Token、Halo 管理员账号、Steam API Key、私有 SSH 密钥与 `gamehub-config.json` 均通过 `.gitignore` 忽略，仅在仓库中提供 `.example` 占位模板。
- 如果你 Fork 或复用本仓库进行自托管，请务必：
  1. 在 `deploy/.env` 中设置高强度随机 `HALO_DB_PASSWORD`；
  2. 为反向代理 / Cloudflare 启用 HTTPS 与最小权限 Token；
  3. 妥善保管 Halo 后台管理员密码与个人访问令牌（PAT），切勿将其提交至任何公开仓库。

## 安全漏洞反馈

如发现本仓库自研插件或主题脚本中存在安全隐患（如 XSS、鉴权绕过或敏感信息泄露），请**不要**直接在公开 Issue 中披露利用细节，请通过仓库作者主页或 GitHub Security Advisories 联系反馈，我会在确认后尽快修复并发布更新版本。
