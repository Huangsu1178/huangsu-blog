package me.huangsu.gamehub.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

@Service
public class MajsoulSyncService {

    private static final Logger log = LoggerFactory.getLogger(MajsoulSyncService.class);
    private static final ZoneId CN_ZONE = ZoneId.of("Asia/Shanghai");
    private static final List<String> BASES = List.of(
        "https://5-data.amae-koromo.com/api/v2",
        "https://ak-data.sapk.ch/api/v2"
    );

    private final GameHubSettingService settingService;
    private final GameHubStorageService storageService;
    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(8))
        .followRedirects(HttpClient.Redirect.NORMAL)
        .build();

    public MajsoulSyncService(
        GameHubSettingService settingService,
        GameHubStorageService storageService
    ) {
        this.settingService = settingService;
        this.storageService = storageService;
    }

    public Mono<Map<String, Object>> syncIfEnabled(boolean force) {
        return settingService.getMajsoul().flatMap(cfg -> {
            if (!force && !cfg.getEnable_koromo_sync()) {
                return Mono.just(Map.of("synced", false, "reason", "koromo sync disabled"));
            }
            String nickname = cfg.getKoromo_nickname();
            if (nickname.isBlank()) {
                return Mono.just(Map.of("synced", false, "reason", "koromo_nickname is blank"));
            }
            String mode = cfg.getKoromo_mode();
            return Mono.fromCallable(() -> fetchFromKoromo(nickname, mode))
                .subscribeOn(Schedulers.boundedElastic())
                .flatMap(data -> {
                    if (data == null || data.isEmpty()) {
                        return Mono.just(Map.<String, Object>of(
                            "synced", false,
                            "reason", "player not found in amae-koromo (gold+ rooms only)"
                        ));
                    }
                    return storageService.upsertProfile(data)
                        .thenReturn(Map.<String, Object>of(
                            "synced", true,
                            "nickname", nickname,
                            "mode", mode,
                            "rankText", data.getOrDefault("rankText", "")
                        ));
                })
                .onErrorResume(err -> {
                    log.warn("Majsoul koromo sync failed: {}", err.getMessage());
                    return Mono.just(Map.of("synced", false, "error", String.valueOf(err.getMessage())));
                });
        });
    }

    private Map<String, Object> fetchFromKoromo(String nickname, String mode) throws Exception {
        String encoded = URLEncoder.encode(nickname, StandardCharsets.UTF_8);
        JsonNode searchArr = fetchJsonAnyBase("/" + mode + "/search_player/" + encoded + "?limit=10");
        if (searchArr == null || !searchArr.isArray() || searchArr.isEmpty()) {
            return null;
        }
        JsonNode chosen = searchArr.get(0);
        for (JsonNode item : searchArr) {
            if (nickname.equalsIgnoreCase(item.path("nickname").asText(""))) {
                chosen = item;
                break;
            }
        }
        long id = chosen.path("id").asLong(0);
        if (id <= 0) return null;

        long nowSec = Instant.now().getEpochSecond();
        long startSec = 1262304000L; // 2010-01-01
        JsonNode stats = fetchJsonAnyBase("/" + mode + "/player_stats/" + id + "/" + startSec + "/" + nowSec + "?mode=16.12.9.15.11.8");
        JsonNode ext = fetchJsonAnyBase("/" + mode + "/player_extended_stats/" + id + "/" + startSec + "/" + nowSec + "?mode=16.12.9.15.11.8");
        JsonNode records = fetchJsonAnyBase("/" + mode + "/player_records/" + id + "/" + nowSec + "/" + startSec + "?limit=10&descending=true");

        int levelId = chosen.path("level").path("id").asInt(0);
        int score = chosen.path("level").path("score").asInt(0) + chosen.path("level").path("delta").asInt(0);
        String rankName = formatRank(levelId);

        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("mode", mode);
        metrics.put("koromoId", id);
        metrics.put("pt", score);

        if (stats != null && stats.isObject()) {
            int count = stats.path("count").asInt(0);
            metrics.put("totalGames", count);
            if (stats.has("rank_rates") && stats.get("rank_rates").isArray()) {
                List<Double> rates = new ArrayList<>();
                for (JsonNode r : stats.get("rank_rates")) {
                    rates.add(Math.round(r.asDouble(0) * 1000.0) / 10.0);
                }
                metrics.put("rankRates", rates);
            }
            if (stats.has("rank_avg_score")) {
                metrics.put("avgRank", String.format(Locale.ROOT, "%.2f", stats.path("avg_rank").asDouble(0)));
            }
        }

        if (ext != null && ext.isObject()) {
            metrics.put("agariRate", pct(ext.path("和牌率").asDouble(ext.path("agari_rate").asDouble(0))));
            metrics.put("houjuuRate", pct(ext.path("放铳率").asDouble(ext.path("deal_in_rate").asDouble(0))));
            metrics.put("riichiRate", pct(ext.path("立直率").asDouble(ext.path("riichi_rate").asDouble(0))));
            metrics.put("callRate", pct(ext.path("副露率").asDouble(ext.path("call_rate").asDouble(0))));
        }

        List<Map<String, Object>> recent = new ArrayList<>();
        if (records != null && records.isArray()) {
            for (int i = 0; i < Math.min(records.size(), 8); i++) {
                JsonNode rec = records.get(i);
                int place = 0;
                int ptDelta = 0;
                if (rec.has("players") && rec.get("players").isArray()) {
                    List<JsonNode> pls = new ArrayList<>();
                    rec.get("players").forEach(pls::add);
                    pls.sort((a, b) -> Integer.compare(b.path("score").asInt(0), a.path("score").asInt(0)));
                    for (int pIdx = 0; pIdx < pls.size(); pIdx++) {
                        if (pls.get(pIdx).path("accountId").asLong(-1) == id) {
                            place = pIdx + 1;
                            ptDelta = pls.get(pIdx).path("gradingScore").asInt(0);
                            break;
                        }
                    }
                }
                long endTs = rec.path("endTime").asLong(0);
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("place", place > 0 ? place : 1);
                item.put("delta", ptDelta);
                item.put("date", endTs > 0 ? Instant.ofEpochSecond(endTs).atZone(CN_ZONE).toLocalDate().toString() : LocalDate.now(CN_ZONE).toString());
                recent.add(item);
            }
        }
        if (!recent.isEmpty()) {
            metrics.put("recentMatches", recent);
        }

        Map<String, Object> profile = new LinkedHashMap<>();
        profile.put("gameKey", "majsoul");
        profile.put("playerName", chosen.path("nickname").asText(nickname));
        profile.put("rankText", rankName);
        profile.put("rankSubText", score + " PT · 牌谱屋(" + ("pl3".equals(mode) ? "三麻" : "四麻") + ")");
        profile.put("syncSource", "amae-koromo");
        profile.put("metrics", metrics);
        return profile;
    }

    private JsonNode fetchJsonAnyBase(String path) {
        for (String base : BASES) {
            try {
                HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(base + path))
                    .timeout(Duration.ofSeconds(10))
                    .header("User-Agent", "HaloGameHub/1.0 (+https://huangsu.me)")
                    .header("Accept", "application/json")
                    .GET()
                    .build();
                HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                if (resp.statusCode() == 200 && resp.body() != null && !resp.body().isBlank()) {
                    return mapper.readTree(resp.body());
                }
            } catch (Exception ignored) {}
        }
        return null;
    }

    private static String pct(double ratio) {
        if (ratio <= 0) return "";
        double v = ratio <= 1.0 ? ratio * 100.0 : ratio;
        return String.format(Locale.ROOT, "%.1f%%", v);
    }

    private static String formatRank(int id) {
        int tier = (id / 100) % 100;
        int star = id % 100;
        String title = switch (tier) {
            case 1 -> "初心";
            case 2 -> "雀士";
            case 3 -> "雀杰";
            case 4 -> "雀豪";
            case 5 -> "雀圣";
            case 6, 7 -> "魂天";
            default -> "雀士";
        };
        if (tier >= 6) return title + (star > 0 ? " Lv." + star : "");
        return title + "★" + Math.max(1, star);
    }
}
