#!/usr/bin/env python3
"""
荒溯小站 GameHub 本机同步助手 (gamehub-sync.py)
- 零第三方依赖（仅用 Python 3.9+ 标准库）
- 绝不读取游戏内存、绝不拦截游戏封包、零反作弊风险
功能：
  1. 自动连接本机英雄联盟客户端官方 LCU 接口，同步召唤师资料、单双排/灵活段位、本命英雄 TOP3 与近期战绩
  2. 轻量监听暗区突围端游及其他非 Steam PC 游戏进程启停时长，自动上报并点亮博客跨平台热力图
用法：
  python gamehub-sync.py --test     # 测试与博客连通性与令牌
  python gamehub-sync.py --once     # 立即执行一次 LoL LCU 同步后退出
  python gamehub-sync.py            # 后台持续监听（推荐配合 start-silent.vbs 开机静默运行）
"""

from __future__ import annotations

import argparse
import base64
import csv
import datetime
import io
import json
import os
import re
import ssl
import subprocess
import sys
import time
import urllib.error
import urllib.request
from pathlib import Path
from typing import Any

CONFIG_PATH = Path(__file__).with_name("gamehub-config.json")
DDRAGON_BASE = "https://ddragon.leagueoflegends.com"

TIER_CN = {
    "IRON": "坚韧黑铁",
    "BRONZE": "英勇黄铜",
    "SILVER": "不屈白银",
    "GOLD": "荣耀黄金",
    "PLATINUM": "华贵铂金",
    "EMERALD": "流光翡翠",
    "DIAMOND": "璀璨钻石",
    "MASTER": "超凡大师",
    "GRANDMASTER": "傲世宗师",
    "CHALLENGER": "最强王者",
}

QUEUE_CN = {
    420: "单双排",
    440: "灵活组排",
    450: "极地大乱斗",
    400: "匹配模式",
    430: "匹配模式",
    490: "快速匹配",
    1700: "斗魂竞技场",
    900: "无限火力",
    1900: "无限火力",
}


def log(msg: str) -> None:
    ts = datetime.datetime.now().strftime("%H:%M:%S")
    print(f"[{ts}] {msg}", flush=True)


def load_config() -> dict[str, Any]:
    if not CONFIG_PATH.exists():
        raise FileNotFoundError(
            f"未找到配置文件 {CONFIG_PATH}，请先复制 gamehub-config.example.json 为 gamehub-config.json 并填入 token。"
        )
    return json.loads(CONFIG_PATH.read_text(encoding="utf-8"))


def blog_post(cfg: dict[str, Any], endpoint: str, payload: dict[str, Any]) -> dict[str, Any]:
    url = cfg["blog_url"].rstrip("/") + "/apis/api.gamehub.huangsu.me/v1alpha1" + endpoint
    data = json.dumps(payload, ensure_ascii=False).encode("utf-8")
    req = urllib.request.Request(
        url,
        data=data,
        method="POST",
        headers={
            "Content-Type": "application/json; charset=utf-8",
            "X-GameHub-Token": cfg["token"].strip(),
            "User-Agent": "GameHubSync/1.0",
        },
    )
    with urllib.request.urlopen(req, timeout=15) as r:
        return json.loads(r.read().decode("utf-8"))


def blog_get(cfg: dict[str, Any], endpoint: str) -> dict[str, Any]:
    url = cfg["blog_url"].rstrip("/") + "/apis/api.gamehub.huangsu.me/v1alpha1" + endpoint
    req = urllib.request.Request(url, headers={"User-Agent": "GameHubSync/1.0"})
    with urllib.request.urlopen(req, timeout=15) as r:
        return json.loads(r.read().decode("utf-8"))


# ---------------------------------------------------------------------------
# 1. Riot Data Dragon 缓存（中文英雄名 & 头像）
# ---------------------------------------------------------------------------
class DDragonCache:
    def __init__(self) -> None:
        self.version: str = "14.23.1"
        self.champions: dict[int, dict[str, str]] = {}
        self.loaded: bool = False

    def ensure(self) -> None:
        if self.loaded:
            return
        try:
            with urllib.request.urlopen(f"{DDRAGON_BASE}/api/versions.json", timeout=8) as r:
                versions = json.loads(r.read().decode("utf-8"))
                if versions:
                    self.version = versions[0]
            with urllib.request.urlopen(
                f"{DDRAGON_BASE}/cdn/{self.version}/data/zh_CN/champion.json", timeout=10
            ) as r:
                raw = json.loads(r.read().decode("utf-8")).get("data", {})
                for key, info in raw.items():
                    cid = int(info.get("key", 0))
                    if cid:
                        self.champions[cid] = {
                            "id": key,
                            "name": info.get("name", key),
                            "title": info.get("title", ""),
                            "icon": f"{DDRAGON_BASE}/cdn/{self.version}/img/champion/{key}.png",
                        }
            self.loaded = True
        except Exception as exc:
            log(f"Data Dragon 加载失败（将降级显示英雄编号）: {exc}")

    def champ_info(self, champ_id: int) -> dict[str, str]:
        self.ensure()
        return self.champions.get(
            champ_id,
            {"id": str(champ_id), "name": f"英雄#{champ_id}", "title": "", "icon": ""},
        )

    def profile_icon(self, icon_id: int) -> str:
        self.ensure()
        return f"{DDRAGON_BASE}/cdn/{self.version}/img/profileicon/{icon_id}.png"


# ---------------------------------------------------------------------------
# 2. 英雄联盟国服官方本地 LCU 客户端同步
# ---------------------------------------------------------------------------
def find_lcu_credentials(cfg: dict[str, Any]) -> tuple[str, str] | None:
    # 方式 A：通过 Windows PowerShell 读取 LeagueClientUx.exe 启动参数（最可靠，兼容任意安装目录）
    if os.name == "nt":
        try:
            ps_cmd = (
                "Get-CimInstance Win32_Process -Filter \"Name='LeagueClientUx.exe'\" "
                "| Select-Object -ExpandProperty CommandLine"
            )
            out = subprocess.check_output(
                ["powershell", "-NoProfile", "-Command", ps_cmd],
                stderr=subprocess.DEVNULL,
                text=True,
                timeout=6,
            )
            m_port = re.search(r"--app-port=(\d+)", out)
            m_token = re.search(r"--remoting-auth-token=([\w-]+)", out)
            if m_port and m_token:
                return m_port.group(1), m_token.group(1)
        except Exception:
            pass

    # 方式 B：扫描配置的 lockfile 路径
    for raw_path in cfg.get("lol_lockfile_paths", []):
        p = Path(raw_path)
        if p.is_file():
            try:
                parts = p.read_text(encoding="utf-8", errors="ignore").strip().split(":")
                if len(parts) >= 4:
                    return parts[2], parts[3]
            except Exception:
                continue
    return None


def lcu_get(port: str, password: str, path: str) -> Any:
    ctx = ssl.create_default_context()
    ctx.check_hostname = False
    ctx.verify_mode = ssl.CERT_NONE
    auth = base64.b64encode(f"riot:{password}".encode("utf-8")).decode("ascii")
    req = urllib.request.Request(
        f"https://127.0.0.1:{port}{path}",
        headers={"Authorization": f"Basic {auth}", "Accept": "application/json"},
    )
    with urllib.request.urlopen(req, context=ctx, timeout=6) as r:
        return json.loads(r.read().decode("utf-8"))


def format_rank(entry: dict[str, Any]) -> tuple[str, str]:
    tier = str(entry.get("tier") or "").upper()
    if not tier or tier in ("NONE", "UNRANKED"):
        return "", ""
    cn = TIER_CN.get(tier, tier)
    div = str(entry.get("division") or "")
    lp = int(entry.get("leaguePoints") or 0)
    wins = int(entry.get("wins") or 0)
    losses = int(entry.get("losses") or 0)
    total = wins + losses
    wr = f"{wins / total * 100:.1f}%" if total > 0 else ""
    if tier in ("MASTER", "GRANDMASTER", "CHALLENGER"):
        rank_str = f"{cn} · {lp} LP"
    else:
        rank_str = f"{cn} {div} · {lp} LP".strip()
    sub_str = f"{wins}胜 {losses}负 ({wr})" if total > 0 else ""
    return rank_str, sub_str


def sync_lol_once(cfg: dict[str, Any], dd: DDragonCache, last_sig: str) -> str:
    creds = find_lcu_credentials(cfg)
    if not creds:
        return last_sig
    port, password = creds
    try:
        summoner = lcu_get(port, password, "/lol-summoner/v1/current-summoner")
    except Exception as exc:
        log(f"LoL LCU 连接失败: {exc}")
        return last_sig

    game_name = summoner.get("gameName") or summoner.get("displayName") or ""
    tag_line = summoner.get("tagLine") or ""
    player_name = f"{game_name}#{tag_line}" if game_name and tag_line else (game_name or "召唤师")
    level = int(summoner.get("summonerLevel") or 0)
    icon_id = int(summoner.get("profileIconId") or 29)
    avatar_url = dd.profile_icon(icon_id)

    # 排位信息
    solo_rank, solo_sub, flex_rank, flex_sub = "", "", "", ""
    solo_wins, solo_losses = 0, 0
    try:
        ranked = lcu_get(port, password, "/lol-ranked/v1/current-ranked-stats")
        qmap = ranked.get("queueMap", {}) if isinstance(ranked, dict) else {}
        solo = qmap.get("RANKED_SOLO_5x5", {})
        flex = qmap.get("RANKED_FLEX_SR", {})
        solo_rank, solo_sub = format_rank(solo)
        flex_rank, flex_sub = format_rank(flex)
        solo_wins = int(solo.get("wins") or 0)
        solo_losses = int(solo.get("losses") or 0)
    except Exception as exc:
        log(f"读取 LoL 排位信息失败: {exc}")

    # 本命英雄熟练度 TOP 3
    top_champs: list[dict[str, Any]] = []
    try:
        masteries = lcu_get(port, password, "/lol-champion-mastery/v1/local-player/champion-mastery")
        if isinstance(masteries, list):
            for item in masteries[:3]:
                cid = int(item.get("championId") or 0)
                info = dd.champ_info(cid)
                top_champs.append({
                    "id": cid,
                    "name": info["name"],
                    "icon": info["icon"],
                    "level": int(item.get("championLevel") or 0),
                    "points": int(item.get("championPoints") or 0),
                })
    except Exception:
        pass

    # 近期对局（近 8 场）
    recent_matches: list[dict[str, Any]] = []
    recent_wins = 0
    try:
        mh = lcu_get(
            port, password, "/lol-match-history/v1/products/lol/current-summoner/matches?begIndex=0&endIndex=10"
        )
        games = mh.get("games", {}).get("games", []) if isinstance(mh, dict) else []
        for g in games[:8]:
            parts = g.get("participants", [])
            if not parts:
                continue
            p0 = parts[0]
            st = p0.get("stats", {})
            win = bool(st.get("win"))
            if win:
                recent_wins += 1
            cid = int(p0.get("championId") or 0)
            info = dd.champ_info(cid)
            dur_min = max(1, round(int(g.get("gameDuration") or 0) / 60))
            qid = int(g.get("queueId") or 0)
            ts_ms = int(g.get("gameCreation") or 0)
            date_str = (
                datetime.datetime.fromtimestamp(ts_ms / 1000).strftime("%Y-%m-%d")
                if ts_ms > 0
                else datetime.date.today().isoformat()
            )
            recent_matches.append({
                "champion": info["name"],
                "icon": info["icon"],
                "win": win,
                "k": int(st.get("kills") or 0),
                "d": int(st.get("deaths") or 0),
                "a": int(st.get("assists") or 0),
                "mode": QUEUE_CN.get(qid, "经典对局"),
                "minutes": dur_min,
                "date": date_str,
            })
    except Exception:
        pass

    sig = json.dumps(
        [player_name, level, solo_rank, flex_rank, recent_matches[:2]], ensure_ascii=False
    )
    if sig == last_sig:
        return last_sig

    display_rank = solo_rank or flex_rank or f"Lv.{level}"
    display_sub = solo_sub or flex_sub or f"召唤师等级 {level}"
    recent_wr = f"{round(recent_wins / len(recent_matches) * 100)}%" if recent_matches else ""

    payload = {
        "gameKey": "lol",
        "gameName": "英雄联盟",
        "platform": "国服 · LCU",
        "serverName": cfg.get("lol_server_name", "国服"),
        "playerName": player_name,
        "avatarUrl": avatar_url,
        "rankText": display_rank,
        "rankSubText": display_sub,
        "statusText": f"Lv.{level}",
        "syncSource": "lcu",
        "metrics": {
            "level": level,
            "soloRank": solo_rank,
            "soloSub": solo_sub,
            "flexRank": flex_rank,
            "flexSub": flex_sub,
            "soloWins": solo_wins,
            "soloLosses": solo_losses,
            "recentWinRate": recent_wr,
            "topChampions": top_champs,
            "recentMatches": recent_matches,
        },
    }
    try:
        res = blog_post(cfg, "/profiles", payload)
        log(f"LoL 国服 LCU 同步成功 -> {player_name} ({display_rank}) | resp={res}")
        return sig
    except Exception as exc:
        log(f"LoL 推送到博客失败: {exc}")
        return last_sig


# ---------------------------------------------------------------------------
# 3. 轻量非 Steam PC 游戏进程时长监听（只读进程名，零内存接触）
# ---------------------------------------------------------------------------
def get_running_processes() -> set[str]:
    if os.name == "nt":
        try:
            out = subprocess.check_output(
                ["tasklist", "/FO", "CSV", "/NH"],
                stderr=subprocess.DEVNULL,
                text=True,
                encoding="gbk",
                errors="ignore",
                timeout=6,
            )
            names = set()
            for row in csv.reader(io.StringIO(out)):
                if row and row[0]:
                    names.add(row[0].strip().lower())
            return names
        except Exception:
            return set()
    return set()


def run_daemon(cfg: dict[str, Any]) -> None:
    dd = DDragonCache()
    poll_sec = max(5, int(cfg.get("poll_interval_seconds", 15)))
    lol_sec = max(30, int(cfg.get("lol_sync_interval_seconds", 180)))
    games = cfg.get("tracked_games", [])

    # game_key -> active start timestamp (monotonic)
    active_since: dict[str, float] = {}
    last_flush: dict[str, float] = {}
    last_lol_check = 0.0
    last_lol_sig = ""

    log(f"GameHub 同步助手已启动 -> 目标博客: {cfg['blog_url']} | 监听游戏数: {len(games)}")

    while True:
        now = time.monotonic()

        # 1) 检查进程游玩时长
        running = get_running_processes()
        for g in games:
            key = g["game_key"]
            procs = [p.lower() for p in g.get("processes", [])]
            is_running = any(p in running for p in procs)

            if is_running:
                if key not in active_since:
                    active_since[key] = now
                    last_flush[key] = now
                    log(f"检测到启动: {g['game_name']} ({key})")
                else:
                    # 超过 15 分钟做一次增量落盘，防止电脑直接关机丢时长
                    elapsed_min = int((now - last_flush[key]) // 60)
                    if elapsed_min >= 15:
                        push_session(cfg, g, elapsed_min)
                        last_flush[key] += elapsed_min * 60
            elif key in active_since:
                elapsed_min = max(1, round((now - last_flush[key]) / 60))
                total_min = round((now - active_since[key]) / 60)
                active_since.pop(key, None)
                last_flush.pop(key, None)
                if total_min >= 2:
                    push_session(cfg, g, elapsed_min)
                else:
                    log(f"{g['game_name']} 运行不足 2 分钟，忽略本次记录")

        # 2) 定期同步 LoL LCU
        if now - last_lol_check >= lol_sec:
            last_lol_check = now
            last_lol_sig = sync_lol_once(cfg, dd, last_lol_sig)

        time.sleep(poll_sec)


def push_session(cfg: dict[str, Any], game: dict[str, Any], minutes: int) -> None:
    payload = {
        "gameKey": game["game_key"],
        "gameName": game["game_name"],
        "platform": game.get("platform", "PC"),
        "coverUrl": game.get("cover_url", ""),
        "minutes": minutes,
        "date": datetime.date.today().isoformat(),
    }
    try:
        res = blog_post(cfg, "/sessions", payload)
        log(f"已上报游玩时长: {game['game_name']} +{minutes} 分钟 -> 当日累计 {res.get('playtimeMinutes')} 分钟")
    except Exception as exc:
        log(f"上报游玩时长失败 ({game['game_name']}): {exc}")


def main() -> None:
    parser = argparse.ArgumentParser(description="荒溯小站 GameHub 本机同步助手")
    parser.add_argument("--test", action="store_true", help="测试博客连通性与令牌状态")
    parser.add_argument("--once", action="store_true", help="立即执行一次 LoL LCU 同步并退出")
    args = parser.parse_args()

    cfg = load_config()
    if args.test:
        health = blog_get(cfg, "/health")
        log(f"博客连通性正常: {health}")
        creds = find_lcu_credentials(cfg)
        log(f"本机 LoL 客户端检测: {'已连接端口 ' + creds[0] if creds else '未运行（启动国服客户端后会自动识别）'}")
        return

    if args.once:
        dd = DDragonCache()
        sync_lol_once(cfg, dd, "")
        return

    run_daemon(cfg)


if __name__ == "__main__":
    main()
