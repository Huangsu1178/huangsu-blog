# 荒溯小站 GameHub 本机同步工具包

本目录包含两个零反作弊风险、免手工维护的同步工具，配合 Halo 自研插件 `halo-plugin-gamehub` 使用：

1. **`gamehub-sync.py`（Windows PC 后台同步助手，零第三方库依赖）**
   - **英雄联盟国服**：启动客户端后自动通过官方本地 LCU 接口同步召唤师头像、等级、单双排/灵活段位、熟练度 TOP 3 英雄与近 8 场战绩；
   - **暗区突围端游 & 任意非 Steam PC 游戏**：轻量记录进程启停时间，退游戏自动上报游玩时长并实时点亮博客的跨平台热力图。
2. **`gamehub-web-bridge.user.js`（浏览器 Tampermonkey 油猴同源桥接脚本）**
   - **WeGame 暗区突围端游**：浏览器打开一次 WeGame 网页版查看暗区战绩时，自动只读捕获官方 JSON 并静默推送到博客（免抓包软件、免证书、免手抄 Cookie）；
   - **雀魂麻将（全段位：铜/银/金/友人）**：登录雀魂网页大厅后 1 秒自动同步四麻/三麻段位与 PT。

## 快速上手（3 分钟完成）

### 第一步：获取令牌
登录 `{{BLOG_URL}}/console` → **插件 → 荒溯游戏中心 (GameHub) → 设置 → 同步令牌与总览**，复制「数据推送令牌（Ingest Token）」。

### 第二步：启动 PC 同步助手
1. 将本目录复制到你的 Windows 电脑（需已安装 Python 3.9+）；
2. 复制 `gamehub-config.example.json` 为 `gamehub-config.json`，把 `token` 改为第一步复制的令牌；
3. 在终端测试：`python gamehub-sync.py --test`（看到 `博客连通性正常` 即成功）；
4. 双击 `start-silent.vbs` 无黑框静默运行；如需开机自启，将 `start-silent.vbs` 的快捷方式放入 `Win+R → shell:startup` 目录即可。

### 第三步：安装浏览器油猴桥接脚本
1. 在 Chrome / Edge 安装 Tampermonkey（篡改猴）扩展；
2. 新建脚本，粘贴 `gamehub-web-bridge.user.js` 全部内容并保存；
3. 打开 WeGame 网页版或雀魂网页版，点油猴扩展菜单里的「⚙️ 配置荒溯 GameHub 令牌」粘贴 Token 即可生效。

### 扩展更多非 Steam 游戏
在 `gamehub-config.json` 的 `tracked_games` 中追加一条记录（填写 `game_key`、`game_name`、`platform` 和对应 `.exe` 进程名）即可自动计入跨平台热力图和扩展游戏区。
