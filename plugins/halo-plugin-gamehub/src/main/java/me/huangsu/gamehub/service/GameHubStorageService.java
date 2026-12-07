package me.huangsu.gamehub.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import me.huangsu.gamehub.extension.GameHubProfile;
import me.huangsu.gamehub.extension.GameHubSession;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import run.halo.app.extension.ListOptions;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.ReactiveExtensionClient;

@Service
public class GameHubStorageService {

    private static final ZoneId CN_ZONE = ZoneId.of("Asia/Shanghai");
    private static final Set<String> CORE_KEYS = Set.of("arena", "lol", "majsoul");

    private final ReactiveExtensionClient client;
    private final GameHubSettingService settingService;
    private final ObjectMapper mapper = new ObjectMapper();

    public GameHubStorageService(
        ReactiveExtensionClient client,
        GameHubSettingService settingService
    ) {
        this.client = client;
        this.settingService = settingService;
    }

    public static String sanitizeKey(String raw) {
        if (raw == null) return "";
        String cleaned = raw.trim().toLowerCase(Locale.ROOT)
            .replaceAll("[^a-z0-9-]+", "-")
            .replaceAll("^-+|-+$", "");
        return cleaned.length() > 48 ? cleaned.substring(0, 48) : cleaned;
    }

    public Mono<GameHubProfile> upsertProfile(Map<String, Object> payload) {
        String key = sanitizeKey(str(payload.get("gameKey")));
        if (key.isBlank()) {
            return Mono.error(new IllegalArgumentException("gameKey is required"));
        }
        String name = "profile-" + key;

        return client.fetch(GameHubProfile.class, name)
            .flatMap(existing -> {
                applyProfilePayload(existing.getSpec(), key, payload);
                return client.update(existing);
            })
            .switchIfEmpty(Mono.defer(() -> {
                GameHubProfile created = new GameHubProfile();
                Metadata meta = new Metadata();
                meta.setName(name);
                created.setMetadata(meta);
                applyProfilePayload(created.getSpec(), key, payload);
                return client.create(created);
            }));
    }

    private void applyProfilePayload(GameHubProfile.Spec spec, String key, Map<String, Object> payload) {
        spec.setGameKey(key);
        setIfNotBlank(payload.get("gameName"), spec::setGameName);
        setIfNotBlank(payload.get("platform"), spec::setPlatform);
        setIfNotBlank(payload.get("coverUrl"), spec::setCoverUrl);
        setIfNotBlank(payload.get("playerName"), spec::setPlayerName);
        setIfNotBlank(payload.get("avatarUrl"), spec::setAvatarUrl);
        setIfNotBlank(payload.get("serverName"), spec::setServerName);
        setIfNotBlank(payload.get("season"), spec::setSeason);
        setIfNotBlank(payload.get("rankText"), spec::setRankText);
        setIfNotBlank(payload.get("rankSubText"), spec::setRankSubText);
        setIfNotBlank(payload.get("statusText"), spec::setStatusText);
        setIfNotBlank(payload.get("syncSource"), spec::setSyncSource);

        Integer mins = toInt(payload.get("totalPlaytimeMinutes"));
        if (mins != null && mins >= 0) {
            int prev = spec.getTotalPlaytimeMinutes() == null ? 0 : spec.getTotalPlaytimeMinutes();
            // Prefer authoritative higher value unless replacePlaytime=true
            boolean replace = Boolean.TRUE.equals(payload.get("replacePlaytime"));
            spec.setTotalPlaytimeMinutes(replace ? mins : Math.max(prev, mins));
        }

        Object metricsObj = payload.get("metrics");
        if (metricsObj instanceof Map<?, ?> newMap) {
            Map<String, Object> merged = parseMetrics(spec.getMetricsJson());
            for (Map.Entry<?, ?> e : newMap.entrySet()) {
                if (e.getKey() != null && e.getValue() != null) {
                    merged.put(String.valueOf(e.getKey()), e.getValue());
                }
            }
            spec.setMetricsJson(writeJson(merged));
        } else if (payload.get("metricsJson") instanceof String rawJson && !rawJson.isBlank()) {
            spec.setMetricsJson(rawJson);
        }

        spec.setLastSyncedAt(Instant.now());
    }

    public Mono<GameHubSession> recordSession(Map<String, Object> payload) {
        String key = sanitizeKey(str(payload.get("gameKey")));
        if (key.isBlank()) {
            return Mono.error(new IllegalArgumentException("gameKey is required"));
        }
        Integer deltaObj = toInt(payload.get("minutes"));
        if (deltaObj == null) {
            deltaObj = toInt(payload.get("playtimeMinutes"));
        }
        if (deltaObj == null || deltaObj <= 0 || deltaObj > 1440) {
            return Mono.error(new IllegalArgumentException("minutes must be between 1 and 1440"));
        }
        final int delta = deltaObj;

        String dateStr = str(payload.get("date"));
        if (!dateStr.matches("^\\d{4}-\\d{2}-\\d{2}$")) {
            dateStr = LocalDate.now(CN_ZONE).toString();
        }
        final String finalDate = dateStr;
        final boolean absolute = Boolean.TRUE.equals(payload.get("absolute"));
        final String sessionName = "sess-" + finalDate + "-" + key;

        return settingService.getAll().flatMap(settings -> {
            String resolvedName = firstNonBlank(str(payload.get("gameName")), defaultGameName(key, settings));
            String resolvedPlatform = firstNonBlank(str(payload.get("platform")), defaultPlatform(key, settings));
            String resolvedCover = firstNonBlank(str(payload.get("coverUrl")), defaultCover(key, settings));

            Mono<GameHubSession> sessionOp = client.fetch(GameHubSession.class, sessionName)
                .flatMap(existing -> {
                    GameHubSession.Spec s = existing.getSpec();
                    int prev = s.getPlaytimeMinutes() == null ? 0 : s.getPlaytimeMinutes();
                    int prevCount = s.getSessionsCount() == null ? 0 : s.getSessionsCount();
                    s.setDate(finalDate);
                    s.setGameKey(key);
                    s.setGameName(resolvedName);
                    s.setPlatform(resolvedPlatform);
                    if (!resolvedCover.isBlank()) s.setCoverUrl(resolvedCover);
                    s.setPlaytimeMinutes(absolute ? delta : Math.min(1440, prev + delta));
                    s.setSessionsCount(absolute ? Math.max(1, prevCount) : prevCount + 1);
                    s.setLastPlayedAt(Instant.now());
                    return client.update(existing);
                })
                .switchIfEmpty(Mono.defer(() -> {
                    GameHubSession created = new GameHubSession();
                    Metadata meta = new Metadata();
                    meta.setName(sessionName);
                    created.setMetadata(meta);
                    GameHubSession.Spec s = created.getSpec();
                    s.setDate(finalDate);
                    s.setGameKey(key);
                    s.setGameName(resolvedName);
                    s.setPlatform(resolvedPlatform);
                    s.setCoverUrl(resolvedCover);
                    s.setPlaytimeMinutes(delta);
                    s.setSessionsCount(1);
                    s.setLastPlayedAt(Instant.now());
                    return client.create(created);
                }));

            // Also ensure a profile exists and increment totalPlaytimeMinutes when incremental
            Mono<Void> profileBump = client.fetch(GameHubProfile.class, "profile-" + key)
                .flatMap(p -> {
                    GameHubProfile.Spec ps = p.getSpec();
                    if (!absolute) {
                        int prev = ps.getTotalPlaytimeMinutes() == null ? 0 : ps.getTotalPlaytimeMinutes();
                        ps.setTotalPlaytimeMinutes(prev + delta);
                    }
                    if (isBlank(ps.getGameName())) ps.setGameName(resolvedName);
                    if (isBlank(ps.getPlatform())) ps.setPlatform(resolvedPlatform);
                    if (isBlank(ps.getCoverUrl()) && !resolvedCover.isBlank()) ps.setCoverUrl(resolvedCover);
                    ps.setLastSyncedAt(Instant.now());
                    if (isBlank(ps.getSyncSource())) ps.setSyncSource("session-tracker");
                    return client.update(p).then();
                })
                .switchIfEmpty(Mono.defer(() -> {
                    GameHubProfile created = new GameHubProfile();
                    Metadata meta = new Metadata();
                    meta.setName("profile-" + key);
                    created.setMetadata(meta);
                    GameHubProfile.Spec ps = created.getSpec();
                    ps.setGameKey(key);
                    ps.setGameName(resolvedName);
                    ps.setPlatform(resolvedPlatform);
                    ps.setCoverUrl(resolvedCover);
                    ps.setTotalPlaytimeMinutes(delta);
                    ps.setSyncSource("session-tracker");
                    ps.setLastSyncedAt(Instant.now());
                    return client.create(created).then();
                }));

            return sessionOp.flatMap(saved -> profileBump.thenReturn(saved));
        });
    }

    /**
     * Flexible parser for WeGame wegame.pallas JSON payloads captured by the userscript.
     * Supports Arena Breakout: Infinite (and gracefully handles other WeGame titles).
     */
    @SuppressWarnings("unchecked")
    public Mono<GameHubProfile> ingestWeGameRaw(Map<String, Object> body) {
        String key = sanitizeKey(firstNonBlank(str(body.get("gameKey")), "arena"));
        String endpoint = str(body.get("endpoint"));
        Object rawData = body.get("data");
        if (rawData == null) {
            rawData = body;
        }

        Map<String, Object> flat = new LinkedHashMap<>();
        flattenMap("", rawData, flat, 0);

        Map<String, Object> profilePayload = new LinkedHashMap<>();
        profilePayload.put("gameKey", key);
        profilePayload.put("syncSource", "wegame-bridge");

        String playerName = findFirstString(flat, List.of(
            "role_name", "rolename", "nickname", "nick", "char_name", "player_name", "user_name", "name"
        ));
        if (!playerName.isBlank()) profilePayload.put("playerName", playerName);

        String avatar = findFirstString(flat, List.of("avatar", "head_url", "headimg", "icon_url", "portrait"));
        if (avatar.startsWith("http")) profilePayload.put("avatarUrl", avatar);

        String rank = findFirstString(flat, List.of(
            "rank_name", "rank_title", "segment_name", "tier_name", "grade_name", "rank_text", "rank"
        ));
        if (!rank.isBlank()) profilePayload.put("rankText", rank);

        String season = findFirstString(flat, List.of("season_name", "season_id", "season"));
        if (!season.isBlank()) profilePayload.put("season", season);

        Map<String, Object> metrics = new LinkedHashMap<>();
        String extractRate = findFirstFormattedPercent(flat, List.of(
            "extract_rate", "evac_rate", "evacuate_rate", "escape_rate", "survival_rate", "win_rate"
        ));
        if (!extractRate.isBlank()) metrics.put("extractionRate", extractRate);

        String assets = findFirstFormattedAsset(flat, List.of(
            "total_asset", "total_assets", "stash_value", "warehouse_value", "koen", "money", "asset", "net_worth"
        ));
        if (!assets.isBlank()) metrics.put("totalAssets", assets);

        String kd = findFirstNumberString(flat, List.of("kd", "k_d", "kd_ratio", "kill_death_ratio", "kda"));
        if (!kd.isBlank()) metrics.put("kdRatio", kd);

        Integer raids = findFirstInt(flat, List.of(
            "total_match", "total_raids", "battle_count", "match_count", "raid_count", "total_games", "games"
        ));
        if (raids != null && raids > 0) metrics.put("totalRaids", raids);

        Integer kills = findFirstInt(flat, List.of("total_kill", "kill_num", "kills", "operator_kills"));
        if (kills != null && kills >= 0) metrics.put("totalKills", kills);

        String favMap = findFirstString(flat, List.of("favorite_map", "fav_map", "most_map", "map_name"));
        if (!favMap.isBlank()) metrics.put("favoriteMap", favMap);

        // Extract recent match list if present
        List<Map<String, Object>> recentMatches = extractRecentMatches(rawData);
        if (!recentMatches.isEmpty()) {
            metrics.put("recentMatches", recentMatches);
        }

        if (!endpoint.isBlank()) {
            metrics.put("lastEndpoint", endpoint);
        }
        metrics.put("rawCapturedAt", Instant.now().toString());

        // Allow client-parsed overrides if the userscript already normalized fields
        if (body.get("normalized") instanceof Map<?, ?> norm) {
            for (Map.Entry<?, ?> e : norm.entrySet()) {
                if (e.getKey() != null && e.getValue() != null) {
                    String k = String.valueOf(e.getKey());
                    if (Set.of("playerName", "rankText", "rankSubText", "season", "avatarUrl", "totalPlaytimeMinutes").contains(k)) {
                        profilePayload.put(k, e.getValue());
                    } else {
                        metrics.put(k, e.getValue());
                    }
                }
            }
        }

        profilePayload.put("metrics", metrics);
        return upsertProfile(profilePayload);
    }

    public Mono<Map<String, Object>> getOverview() {
        Mono<List<GameHubProfile>> profilesMono = client
            .listAll(GameHubProfile.class, ListOptions.builder().build(), Sort.unsorted())
            .collectList();
        Mono<List<GameHubSession>> sessionsMono = client
            .listAll(GameHubSession.class, ListOptions.builder().build(), Sort.unsorted())
            .collectList();

        return Mono.zip(settingService.getAll(), profilesMono, sessionsMono)
            .map(tuple -> buildOverviewMap(tuple.getT1(), tuple.getT2(), tuple.getT3()));
    }

    public Mono<Map<String, Object>> getHeatmap(String startDate, String endDate) {
        LocalDate end = parseDateOrDefault(endDate, LocalDate.now(CN_ZONE));
        LocalDate start = parseDateOrDefault(startDate, end.minusDays(365));
        String startStr = start.toString();
        String endStr = end.toString();

        return Mono.zip(
            settingService.getAll(),
            client.listAll(GameHubSession.class, ListOptions.builder().build(), Sort.unsorted()).collectList()
        ).map(tuple -> {
            GameHubSettingService.AllSettings settings = tuple.getT1();
            List<GameHubSession> all = tuple.getT2();

            List<Map<String, Object>> items = new ArrayList<>();
            int totalMinutes = 0;
            for (GameHubSession sess : all) {
                GameHubSession.Spec s = sess.getSpec();
                if (s == null || isBlank(s.getDate())) continue;
                if (s.getDate().compareTo(startStr) < 0 || s.getDate().compareTo(endStr) > 0) continue;
                int mins = s.getPlaytimeMinutes() == null ? 0 : s.getPlaytimeMinutes();
                if (mins <= 0) continue;
                totalMinutes += mins;

                Map<String, Object> specMap = new LinkedHashMap<>();
                specMap.put("date", s.getDate());
                specMap.put("gameKey", s.getGameKey());
                specMap.put("gameName", firstNonBlank(s.getGameName(), defaultGameName(s.getGameKey(), settings)));
                specMap.put("platform", firstNonBlank(s.getPlatform(), defaultPlatform(s.getGameKey(), settings)));
                specMap.put("coverUrl", firstNonBlank(s.getCoverUrl(), defaultCover(s.getGameKey(), settings)));
                specMap.put("playtimeMinutes", mins);
                specMap.put("sessionsCount", s.getSessionsCount() == null ? 1 : s.getSessionsCount());
                specMap.put("source", "gamehub");

                Map<String, Object> item = new LinkedHashMap<>();
                item.put("metadata", Map.of("name", sess.getMetadata().getName()));
                item.put("spec", specMap);
                items.add(item);
            }
            items.sort(Comparator.comparing(m -> str(((Map<?, ?>) m.get("spec")).get("date"))));

            Map<String, Object> out = new LinkedHashMap<>();
            out.put("enabled", settings.basic().getEnable_gamehub() && settings.basic().getMerge_steam_heatmap());
            out.put("startDate", startStr);
            out.put("endDate", endStr);
            out.put("total", items.size());
            out.put("totalMinutes", totalMinutes);
            out.put("items", items);
            return out;
        });
    }

    public Mono<Map<String, Object>> deleteByGameKey(String rawKey) {
        String key = sanitizeKey(rawKey);
        if (key.isBlank()) {
            return Mono.error(new IllegalArgumentException("gameKey is required"));
        }
        Mono<Integer> delProfile = client.fetch(GameHubProfile.class, "profile-" + key)
            .flatMap(p -> client.delete(p).thenReturn(1))
            .defaultIfEmpty(0);

        Mono<Long> delSessions = client
            .listAll(GameHubSession.class, ListOptions.builder().build(), Sort.unsorted())
            .filter(s -> key.equals(s.getSpec().getGameKey()))
            .flatMap(s -> client.delete(s).thenReturn(1))
            .count();

        return Mono.zip(delProfile, delSessions).map(t -> Map.of(
            "deleted", true,
            "gameKey", key,
            "profilesDeleted", t.getT1(),
            "sessionsDeleted", t.getT2()
        ));
    }

    private Map<String, Object> buildOverviewMap(
        GameHubSettingService.AllSettings settings,
        List<GameHubProfile> profiles,
        List<GameHubSession> sessions
    ) {
        Map<String, GameHubProfile> byKey = new HashMap<>();
        for (GameHubProfile p : profiles) {
            if (p.getSpec() != null && !isBlank(p.getSpec().getGameKey())) {
                byKey.put(p.getSpec().getGameKey(), p);
            }
        }

        // Aggregate session playtime & recent 14d playtime per gameKey
        LocalDate cutoff14 = LocalDate.now(CN_ZONE).minusDays(14);
        String cutoff14Str = cutoff14.toString();
        Map<String, Integer> sessionTotalMins = new HashMap<>();
        Map<String, Integer> session14dMins = new HashMap<>();
        Map<String, String> lastPlayedDate = new HashMap<>();
        int allNonSteamMinutes = 0;

        for (GameHubSession s : sessions) {
            GameHubSession.Spec sp = s.getSpec();
            if (sp == null || isBlank(sp.getGameKey())) continue;
            int mins = sp.getPlaytimeMinutes() == null ? 0 : sp.getPlaytimeMinutes();
            if (mins <= 0) continue;
            String k = sp.getGameKey();
            sessionTotalMins.merge(k, mins, Integer::sum);
            allNonSteamMinutes += mins;
            if (!isBlank(sp.getDate())) {
                if (sp.getDate().compareTo(cutoff14Str) >= 0) {
                    session14dMins.merge(k, mins, Integer::sum);
                }
                lastPlayedDate.merge(k, sp.getDate(), (a, b) -> a.compareTo(b) >= 0 ? a : b);
            }
        }

        List<Map<String, Object>> featured = new ArrayList<>();

        // 1. Arena Breakout: Infinite
        if (settings.arena().getEnabled()) {
            GameHubProfile p = byKey.get("arena");
            GameHubSettingService.ArenaSettings cfg = settings.arena();
            Map<String, Object> metrics = parseMetrics(p == null ? null : p.getSpec().getMetricsJson());
            if (isBlank(str(metrics.get("extractionRate"))) && !cfg.getExtraction_rate().isBlank()) {
                metrics.put("extractionRate", cfg.getExtraction_rate());
            }
            if (isBlank(str(metrics.get("totalAssets"))) && !cfg.getTotal_assets().isBlank()) {
                metrics.put("totalAssets", cfg.getTotal_assets());
            }
            if (isBlank(str(metrics.get("kdRatio"))) && !cfg.getKd_ratio().isBlank()) {
                metrics.put("kdRatio", cfg.getKd_ratio());
            }
            if (isBlank(str(metrics.get("favoriteMap"))) && !cfg.getFavorite_map().isBlank()) {
                metrics.put("favoriteMap", cfg.getFavorite_map());
            }

            featured.add(buildCardMap(
                "arena", "arena",
                firstNonBlank(p == null ? null : p.getSpec().getGameName(), cfg.getDisplay_name()),
                firstNonBlank(p == null ? null : p.getSpec().getPlatform(), cfg.getPlatform()),
                firstNonBlank(p == null ? null : p.getSpec().getCoverUrl(), cfg.getCover_url()),
                firstNonBlank(p == null ? null : p.getSpec().getPlayerName(), cfg.getPlayer_name()),
                p == null ? "" : str(p.getSpec().getAvatarUrl()),
                "",
                firstNonBlank(p == null ? null : p.getSpec().getSeason(), cfg.getSeason()),
                firstNonBlank(p == null ? null : p.getSpec().getRankText(), cfg.getRank_text()),
                p == null ? "" : str(p.getSpec().getRankSubText()),
                p == null ? "" : str(p.getSpec().getStatusText()),
                Math.max(p == null || p.getSpec().getTotalPlaytimeMinutes() == null ? 0 : p.getSpec().getTotalPlaytimeMinutes(),
                         sessionTotalMins.getOrDefault("arena", 0)),
                session14dMins.getOrDefault("arena", 0),
                lastPlayedDate.getOrDefault("arena", ""),
                p == null ? null : p.getSpec().getLastSyncedAt(),
                p == null ? "" : str(p.getSpec().getSyncSource()),
                metrics
            ));
        }

        // 2. League of Legends CN
        if (settings.lol().getEnabled()) {
            GameHubProfile p = byKey.get("lol");
            GameHubSettingService.LolSettings cfg = settings.lol();
            Map<String, Object> metrics = parseMetrics(p == null ? null : p.getSpec().getMetricsJson());

            featured.add(buildCardMap(
                "lol", "lol",
                firstNonBlank(p == null ? null : p.getSpec().getGameName(), cfg.getDisplay_name()),
                firstNonBlank(p == null ? null : p.getSpec().getPlatform(), cfg.getPlatform()),
                firstNonBlank(p == null ? null : p.getSpec().getCoverUrl(), cfg.getCover_url()),
                firstNonBlank(p == null ? null : p.getSpec().getPlayerName(), cfg.getPlayer_name()),
                p == null ? "" : str(p.getSpec().getAvatarUrl()),
                firstNonBlank(p == null ? null : p.getSpec().getServerName(), cfg.getServer_name()),
                p == null ? "" : str(p.getSpec().getSeason()),
                firstNonBlank(p == null ? null : p.getSpec().getRankText(), cfg.getRank_text()),
                p == null ? "" : str(p.getSpec().getRankSubText()),
                p == null ? "" : str(p.getSpec().getStatusText()),
                Math.max(p == null || p.getSpec().getTotalPlaytimeMinutes() == null ? 0 : p.getSpec().getTotalPlaytimeMinutes(),
                         sessionTotalMins.getOrDefault("lol", 0)),
                session14dMins.getOrDefault("lol", 0),
                lastPlayedDate.getOrDefault("lol", ""),
                p == null ? null : p.getSpec().getLastSyncedAt(),
                p == null ? "" : str(p.getSpec().getSyncSource()),
                metrics
            ));
        }

        // 3. Mahjong Soul
        if (settings.majsoul().getEnabled()) {
            GameHubProfile p = byKey.get("majsoul");
            GameHubSettingService.MajsoulSettings cfg = settings.majsoul();
            Map<String, Object> metrics = parseMetrics(p == null ? null : p.getSpec().getMetricsJson());
            if (isBlank(str(metrics.get("rank3p"))) && !cfg.getRank_3p().isBlank()) {
                metrics.put("rank3p", cfg.getRank_3p());
            }

            featured.add(buildCardMap(
                "majsoul", "majsoul",
                firstNonBlank(p == null ? null : p.getSpec().getGameName(), cfg.getDisplay_name()),
                firstNonBlank(p == null ? null : p.getSpec().getPlatform(), cfg.getPlatform()),
                firstNonBlank(p == null ? null : p.getSpec().getCoverUrl(), cfg.getCover_url()),
                firstNonBlank(p == null ? null : p.getSpec().getPlayerName(), cfg.getPlayer_name(), cfg.getKoromo_nickname()),
                p == null ? "" : str(p.getSpec().getAvatarUrl()),
                "",
                p == null ? "" : str(p.getSpec().getSeason()),
                firstNonBlank(p == null ? null : p.getSpec().getRankText(), cfg.getRank_4p()),
                firstNonBlank(p == null ? null : p.getSpec().getRankSubText(), cfg.getRank_3p()),
                p == null ? "" : str(p.getSpec().getStatusText()),
                Math.max(p == null || p.getSpec().getTotalPlaytimeMinutes() == null ? 0 : p.getSpec().getTotalPlaytimeMinutes(),
                         sessionTotalMins.getOrDefault("majsoul", 0)),
                session14dMins.getOrDefault("majsoul", 0),
                lastPlayedDate.getOrDefault("majsoul", ""),
                p == null ? null : p.getSpec().getLastSyncedAt(),
                p == null ? "" : str(p.getSpec().getSyncSource()),
                metrics
            ));
        }

        // 4. Custom & dynamically pushed non-Steam games
        List<Map<String, Object>> customGames = new ArrayList<>();
        Set<String> seenCustom = new java.util.HashSet<>();

        for (GameHubSettingService.CustomGameItem item : settings.custom().getGames()) {
            String k = sanitizeKey(item.getGame_key());
            if (k.isBlank() || CORE_KEYS.contains(k) || !seenCustom.add(k)) continue;
            GameHubProfile p = byKey.get(k);
            int baseMins = (int) Math.round(Math.max(0.0, item.getTotal_hours()) * 60.0);
            int syncedMins = Math.max(
                p == null || p.getSpec().getTotalPlaytimeMinutes() == null ? 0 : p.getSpec().getTotalPlaytimeMinutes(),
                sessionTotalMins.getOrDefault(k, 0)
            );
            Map<String, Object> metrics = parseMetrics(p == null ? null : p.getSpec().getMetricsJson());
            if (!item.getNote().isBlank()) metrics.putIfAbsent("note", item.getNote());
            if (!item.getUrl().isBlank()) metrics.putIfAbsent("url", item.getUrl());

            customGames.add(buildCardMap(
                k, "custom",
                firstNonBlank(item.getName(), p == null ? null : p.getSpec().getGameName(), k),
                firstNonBlank(item.getPlatform(), p == null ? null : p.getSpec().getPlatform(), "PC"),
                firstNonBlank(item.getCover_url(), p == null ? null : p.getSpec().getCoverUrl(), "/themes/halo-theme-hydro-minim/assets/images/games/custom-cover.svg"),
                p == null ? "" : str(p.getSpec().getPlayerName()),
                p == null ? "" : str(p.getSpec().getAvatarUrl()),
                p == null ? "" : str(p.getSpec().getServerName()),
                p == null ? "" : str(p.getSpec().getSeason()),
                firstNonBlank(p == null ? null : p.getSpec().getRankText(), item.getRank_text()),
                p == null ? "" : str(p.getSpec().getRankSubText()),
                firstNonBlank(p == null ? null : p.getSpec().getStatusText(), item.getStatus_text()),
                baseMins + syncedMins,
                session14dMins.getOrDefault(k, 0),
                lastPlayedDate.getOrDefault(k, ""),
                p == null ? null : p.getSpec().getLastSyncedAt(),
                p == null ? "manual" : str(p.getSpec().getSyncSource()),
                metrics
            ));
        }

        // Also include any dynamically pushed non-core profile not explicitly configured in repeater
        for (GameHubProfile p : profiles) {
            GameHubProfile.Spec ps = p.getSpec();
            if (ps == null || isBlank(ps.getGameKey())) continue;
            String k = ps.getGameKey();
            if (CORE_KEYS.contains(k) || !seenCustom.add(k)) continue;
            customGames.add(buildCardMap(
                k, "custom",
                firstNonBlank(ps.getGameName(), k),
                firstNonBlank(ps.getPlatform(), "PC"),
                firstNonBlank(ps.getCoverUrl(), "/themes/halo-theme-hydro-minim/assets/images/games/custom-cover.svg"),
                str(ps.getPlayerName()),
                str(ps.getAvatarUrl()),
                str(ps.getServerName()),
                str(ps.getSeason()),
                str(ps.getRankText()),
                str(ps.getRankSubText()),
                firstNonBlank(ps.getStatusText(), "自动追踪"),
                Math.max(ps.getTotalPlaytimeMinutes() == null ? 0 : ps.getTotalPlaytimeMinutes(),
                         sessionTotalMins.getOrDefault(k, 0)),
                session14dMins.getOrDefault(k, 0),
                lastPlayedDate.getOrDefault(k, ""),
                ps.getLastSyncedAt(),
                str(ps.getSyncSource()),
                parseMetrics(ps.getMetricsJson())
            ));
        }

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("nonSteamGameCount", featured.size() + customGames.size());
        summary.put("trackedMinutes", allNonSteamMinutes);
        summary.put("recent14dMinutes", session14dMins.values().stream().mapToInt(Integer::intValue).sum());
        summary.put("tokenConfigured", !settings.basic().getIngest_token().isBlank());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("enabled", settings.basic().getEnable_gamehub());
        result.put("mergeSteamHeatmap", settings.basic().getMerge_steam_heatmap());
        result.put("sectionTitle", settings.basic().getSection_title());
        result.put("sectionSubtitle", settings.basic().getSection_subtitle());
        result.put("summary", summary);
        result.put("featured", featured);
        result.put("customGames", customGames);
        return result;
    }

    private Map<String, Object> buildCardMap(
        String gameKey, String cardType, String gameName, String platform, String coverUrl,
        String playerName, String avatarUrl, String serverName, String season,
        String rankText, String rankSubText, String statusText,
        int totalPlaytimeMinutes, int recent14dMinutes, String lastPlayedDate,
        Instant lastSyncedAt, String syncSource, Map<String, Object> metrics
    ) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("gameKey", gameKey);
        m.put("cardType", cardType);
        m.put("gameName", gameName);
        m.put("platform", platform);
        m.put("coverUrl", coverUrl);
        m.put("playerName", playerName);
        m.put("avatarUrl", avatarUrl);
        m.put("serverName", serverName);
        m.put("season", season);
        m.put("rankText", rankText);
        m.put("rankSubText", rankSubText);
        m.put("statusText", statusText);
        m.put("totalPlaytimeMinutes", totalPlaytimeMinutes);
        m.put("recent14dMinutes", recent14dMinutes);
        m.put("lastPlayedDate", lastPlayedDate);
        m.put("lastSyncedAt", lastSyncedAt == null ? "" : lastSyncedAt.toString());
        m.put("syncSource", syncSource);
        boolean hasData = lastSyncedAt != null || totalPlaytimeMinutes > 0 || !isBlank(rankText) || !isBlank(playerName) || !metrics.isEmpty();
        m.put("synced", hasData);
        m.put("metrics", metrics);
        return m;
    }

    private String defaultGameName(String key, GameHubSettingService.AllSettings s) {
        if ("arena".equals(key)) return s.arena().getDisplay_name();
        if ("lol".equals(key)) return s.lol().getDisplay_name();
        if ("majsoul".equals(key)) return s.majsoul().getDisplay_name();
        for (GameHubSettingService.CustomGameItem c : s.custom().getGames()) {
            if (key.equals(sanitizeKey(c.getGame_key())) && !c.getName().isBlank()) return c.getName();
        }
        return key;
    }

    private String defaultPlatform(String key, GameHubSettingService.AllSettings s) {
        if ("arena".equals(key)) return s.arena().getPlatform();
        if ("lol".equals(key)) return s.lol().getPlatform();
        if ("majsoul".equals(key)) return s.majsoul().getPlatform();
        for (GameHubSettingService.CustomGameItem c : s.custom().getGames()) {
            if (key.equals(sanitizeKey(c.getGame_key()))) return c.getPlatform();
        }
        return "PC";
    }

    private String defaultCover(String key, GameHubSettingService.AllSettings s) {
        if ("arena".equals(key)) return s.arena().getCover_url();
        if ("lol".equals(key)) return s.lol().getCover_url();
        if ("majsoul".equals(key)) return s.majsoul().getCover_url();
        for (GameHubSettingService.CustomGameItem c : s.custom().getGames()) {
            if (key.equals(sanitizeKey(c.getGame_key())) && !c.getCover_url().isBlank()) return c.getCover_url();
        }
        return "/themes/halo-theme-hydro-minim/assets/images/games/custom-cover.svg";
    }

    private Map<String, Object> parseMetrics(String json) {
        if (isBlank(json)) return new LinkedHashMap<>();
        try {
            return mapper.readValue(json, new TypeReference<LinkedHashMap<String, Object>>() {});
        } catch (Exception e) {
            return new LinkedHashMap<>();
        }
    }

    private String writeJson(Object obj) {
        try {
            return mapper.writeValueAsString(obj);
        } catch (Exception e) {
            return "{}";
        }
    }

    private void flattenMap(String prefix, Object obj, Map<String, Object> out, int depth) {
        if (obj == null || depth > 5) return;
        if (obj instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> e : map.entrySet()) {
                if (e.getKey() == null) continue;
                String k = String.valueOf(e.getKey()).toLowerCase(Locale.ROOT);
                Object v = e.getValue();
                if (v instanceof Map<?, ?> || v instanceof List<?>) {
                    flattenMap(prefix.isEmpty() ? k : prefix + "." + k, v, out, depth + 1);
                } else if (v != null) {
                    out.putIfAbsent(k, v);
                    if (!prefix.isEmpty()) out.putIfAbsent(prefix + "." + k, v);
                }
            }
        }
    }

    private List<Map<String, Object>> extractRecentMatches(Object rawData) {
        List<Map<String, Object>> out = new ArrayList<>();
        List<?> rawList = findMatchList(rawData, 0);
        if (rawList == null) return out;
        for (int i = 0; i < Math.min(rawList.size(), 8); i++) {
            Object item = rawList.get(i);
            if (!(item instanceof Map<?, ?> m)) continue;
            Map<String, Object> flat = new LinkedHashMap<>();
            flattenMap("", m, flat, 0);
            Map<String, Object> rec = new LinkedHashMap<>();
            rec.put("map", firstNonBlank(findFirstString(flat, List.of("map_name", "map", "scene_name", "mode_name")), "暗区战局"));
            String res = findFirstString(flat, List.of("result", "is_escape", "escaped", "evacuated", "win", "status"));
            boolean ok = "1".equals(res) || "true".equalsIgnoreCase(res) || res.contains("撤离") || res.contains("胜");
            rec.put("extracted", ok);
            String val = findFirstFormattedAsset(flat, List.of("loot_value", "bring_out_value", "profit", "gain_value", "value", "score"));
            if (!val.isBlank()) rec.put("value", val);
            Integer kills = findFirstInt(flat, List.of("kill_num", "kills", "kill_count", "kill"));
            if (kills != null) rec.put("kills", kills);
            out.add(rec);
        }
        return out;
    }

    private List<?> findMatchList(Object obj, int depth) {
        if (obj == null || depth > 4) return null;
        if (obj instanceof Map<?, ?> map) {
            for (String candidate : List.of("recentMatches", "battle_list", "match_list", "battles", "records", "list", "items")) {
                Object v = map.get(candidate);
                if (v instanceof List<?> l && !l.isEmpty() && l.get(0) instanceof Map<?, ?>) {
                    return l;
                }
            }
            for (Object v : map.values()) {
                List<?> found = findMatchList(v, depth + 1);
                if (found != null) return found;
            }
        }
        return null;
    }

    private String findFirstString(Map<String, Object> flat, List<String> keys) {
        for (String k : keys) {
            Object v = flat.get(k);
            if (v != null && !String.valueOf(v).isBlank()) return String.valueOf(v).trim();
        }
        return "";
    }

    private Integer findFirstInt(Map<String, Object> flat, List<String> keys) {
        for (String k : keys) {
            Integer n = toInt(flat.get(k));
            if (n != null) return n;
        }
        return null;
    }

    private String findFirstNumberString(Map<String, Object> flat, List<String> keys) {
        for (String k : keys) {
            Object v = flat.get(k);
            if (v == null) continue;
            if (v instanceof Number num) {
                double d = num.doubleValue();
                return d == Math.rint(d) ? String.valueOf((long) d) : String.format(Locale.ROOT, "%.2f", d);
            }
            String s = String.valueOf(v).trim();
            if (!s.isBlank()) return s;
        }
        return "";
    }

    private String findFirstFormattedPercent(Map<String, Object> flat, List<String> keys) {
        for (String k : keys) {
            Object v = flat.get(k);
            if (v == null) continue;
            String s = String.valueOf(v).trim();
            if (s.endsWith("%")) return s;
            try {
                double d = Double.parseDouble(s);
                if (d > 0 && d <= 1.0) d = d * 100.0;
                return String.format(Locale.ROOT, "%.1f%%", d);
            } catch (Exception ignored) {}
        }
        return "";
    }

    private String findFirstFormattedAsset(Map<String, Object> flat, List<String> keys) {
        for (String k : keys) {
            Object v = flat.get(k);
            if (v == null) continue;
            String s = String.valueOf(v).trim();
            if (s.contains("万") || s.contains("M") || s.contains("K")) return s;
            try {
                double d = Double.parseDouble(s.replace(",", ""));
                if (d >= 100_000_000) return String.format(Locale.ROOT, "%.2f 亿", d / 100_000_000.0);
                if (d >= 10_000) return String.format(Locale.ROOT, "%.1f 万", d / 10_000.0);
                return String.format(Locale.ROOT, "%,.0f", d);
            } catch (Exception ignored) {
                if (!s.isBlank()) return s;
            }
        }
        return "";
    }

    private static LocalDate parseDateOrDefault(String s, LocalDate def) {
        if (s != null && s.matches("^\\d{4}-\\d{2}-\\d{2}$")) {
            try {
                return LocalDate.parse(s);
            } catch (Exception ignored) {}
        }
        return def;
    }

    private static void setIfNotBlank(Object val, java.util.function.Consumer<String> setter) {
        String s = str(val);
        if (!s.isBlank()) setter.accept(s);
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o).trim();
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) return v.trim();
        }
        return "";
    }

    private static Integer toInt(Object o) {
        if (o == null) return null;
        if (o instanceof Number n) return n.intValue();
        try {
            return (int) Math.round(Double.parseDouble(String.valueOf(o).trim()));
        } catch (Exception e) {
            return null;
        }
    }
}
