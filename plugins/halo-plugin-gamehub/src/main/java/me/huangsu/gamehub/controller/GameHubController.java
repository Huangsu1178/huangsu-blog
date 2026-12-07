package me.huangsu.gamehub.controller;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import me.huangsu.gamehub.service.GameHubDistributionService;
import me.huangsu.gamehub.service.GameHubSettingService;
import me.huangsu.gamehub.service.GameHubStorageService;
import me.huangsu.gamehub.service.MajsoulSyncService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;
import run.halo.app.plugin.ApiVersion;

@ApiVersion("api.gamehub.huangsu.me/v1alpha1")
@RestController
public class GameHubController {

    private final GameHubSettingService settingService;
    private final GameHubStorageService storageService;
    private final MajsoulSyncService majsoulSyncService;
    private final GameHubDistributionService distributionService;

    public GameHubController(
        GameHubSettingService settingService,
        GameHubStorageService storageService,
        MajsoulSyncService majsoulSyncService,
        GameHubDistributionService distributionService
    ) {
        this.settingService = settingService;
        this.storageService = storageService;
        this.majsoulSyncService = majsoulSyncService;
        this.distributionService = distributionService;
    }

    @GetMapping("/health")
    public Mono<Map<String, Object>> health() {
        return settingService.getBasic().map(b -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("status", "ok");
            m.put("plugin", "gamehub");
            m.put("version", "1.1.0");
            m.put("enabled", b.getEnable_gamehub());
            m.put("standalonePage", b.getEnable_standalone_page());
            m.put("tokenConfigured", !b.getIngest_token().isBlank());
            m.put("time", Instant.now().toString());
            return m;
        });
    }

    @GetMapping(value = "/guide", produces = "text/html;charset=UTF-8")
    public Mono<ResponseEntity<String>> guide(ServerHttpRequest request) {
        var site = distributionService.resolveSite(request);
        return Mono.just(ResponseEntity.ok()
            .contentType(MediaType.parseMediaType("text/html;charset=UTF-8"))
            .body(distributionService.renderGuideHtml(site)));
    }

    @GetMapping("/downloads/{filename}")
    public Mono<ResponseEntity<byte[]>> downloadScript(
        @PathVariable("filename") String filename,
        ServerHttpRequest request
    ) {
        var site = distributionService.resolveSite(request);
        var asset = distributionService.buildDownload(filename, site);
        if (asset == null) {
            return Mono.just(ResponseEntity.notFound().build());
        }
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(asset.mediaType());
        if (asset.attachment()) {
            headers.setContentDisposition(ContentDisposition.attachment().filename(asset.filename()).build());
        } else {
            headers.setContentDisposition(ContentDisposition.inline().filename(asset.filename()).build());
        }
        return Mono.just(ResponseEntity.ok().headers(headers).body(asset.content()));
    }

    @GetMapping("/overview")
    public Mono<Map<String, Object>> overview() {
        return storageService.getOverview();
    }

    @GetMapping("/heatmap")
    public Mono<Map<String, Object>> heatmap(
        @RequestParam(name = "startDate", required = false) String startDate,
        @RequestParam(name = "endDate", required = false) String endDate
    ) {
        return storageService.getHeatmap(startDate, endDate);
    }

    @PostMapping("/sessions")
    public Mono<ResponseEntity<Map<String, Object>>> ingestSession(
        @RequestHeader(name = "X-GameHub-Token", required = false) String tokenHeader,
        @RequestHeader(name = "Authorization", required = false) String authHeader,
        @RequestBody Map<String, Object> body
    ) {
        return authorize(tokenHeader, authHeader).flatMap(ok -> {
            if (!ok) return unauthorized();
            return storageService.recordSession(body)
                .map(saved -> ResponseEntity.ok(Map.<String, Object>of(
                    "ok", true,
                    "date", saved.getSpec().getDate(),
                    "gameKey", saved.getSpec().getGameKey(),
                    "playtimeMinutes", saved.getSpec().getPlaytimeMinutes(),
                    "sessionsCount", saved.getSpec().getSessionsCount()
                )))
                .onErrorResume(IllegalArgumentException.class, e -> badRequest(e.getMessage()));
        });
    }

    @PostMapping("/profiles")
    public Mono<ResponseEntity<Map<String, Object>>> ingestProfile(
        @RequestHeader(name = "X-GameHub-Token", required = false) String tokenHeader,
        @RequestHeader(name = "Authorization", required = false) String authHeader,
        @RequestBody Map<String, Object> body
    ) {
        return authorize(tokenHeader, authHeader).flatMap(ok -> {
            if (!ok) return unauthorized();
            return storageService.upsertProfile(body)
                .map(saved -> ResponseEntity.ok(Map.<String, Object>of(
                    "ok", true,
                    "gameKey", saved.getSpec().getGameKey(),
                    "syncSource", String.valueOf(saved.getSpec().getSyncSource()),
                    "lastSyncedAt", String.valueOf(saved.getSpec().getLastSyncedAt())
                )))
                .onErrorResume(IllegalArgumentException.class, e -> badRequest(e.getMessage()));
        });
    }

    @PostMapping("/wegame")
    public Mono<ResponseEntity<Map<String, Object>>> ingestWeGame(
        @RequestHeader(name = "X-GameHub-Token", required = false) String tokenHeader,
        @RequestHeader(name = "Authorization", required = false) String authHeader,
        @RequestBody Map<String, Object> body
    ) {
        return authorize(tokenHeader, authHeader).flatMap(ok -> {
            if (!ok) return unauthorized();
            return storageService.ingestWeGameRaw(body)
                .map(saved -> ResponseEntity.ok(Map.<String, Object>of(
                    "ok", true,
                    "gameKey", saved.getSpec().getGameKey(),
                    "rankText", String.valueOf(saved.getSpec().getRankText()),
                    "lastSyncedAt", String.valueOf(saved.getSpec().getLastSyncedAt())
                )))
                .onErrorResume(IllegalArgumentException.class, e -> badRequest(e.getMessage()));
        });
    }

    @PostMapping("/majsoul-sync")
    public Mono<ResponseEntity<Map<String, Object>>> triggerMajsoulSync(
        @RequestHeader(name = "X-GameHub-Token", required = false) String tokenHeader,
        @RequestHeader(name = "Authorization", required = false) String authHeader
    ) {
        return authorize(tokenHeader, authHeader).flatMap(ok -> {
            if (!ok) return unauthorized();
            return majsoulSyncService.syncIfEnabled(true).map(ResponseEntity::ok);
        });
    }

    @PostMapping("/reset")
    public Mono<ResponseEntity<Map<String, Object>>> resetGame(
        @RequestHeader(name = "X-GameHub-Token", required = false) String tokenHeader,
        @RequestHeader(name = "Authorization", required = false) String authHeader,
        @RequestBody Map<String, Object> body
    ) {
        return authorize(tokenHeader, authHeader).flatMap(ok -> {
            if (!ok) return unauthorized();
            String key = body.get("gameKey") == null ? "" : String.valueOf(body.get("gameKey"));
            return storageService.deleteByGameKey(key)
                .map(ResponseEntity::ok)
                .onErrorResume(IllegalArgumentException.class, e -> badRequest(e.getMessage()));
        });
    }

    private Mono<Boolean> authorize(String tokenHeader, String authHeader) {
        return settingService.getBasic().map(basic -> {
            String expected = basic.getIngest_token();
            if (expected.isBlank()) return false;
            String provided = tokenHeader != null && !tokenHeader.isBlank() ? tokenHeader.trim() : "";
            if (provided.isBlank() && authHeader != null && authHeader.regionMatches(true, 0, "Bearer ", 0, 7)) {
                provided = authHeader.substring(7).trim();
            }
            if (provided.isBlank()) return false;
            return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                provided.getBytes(StandardCharsets.UTF_8)
            );
        });
    }

    private static Mono<ResponseEntity<Map<String, Object>>> unauthorized() {
        return Mono.just(ResponseEntity.status(HttpStatus.UNAUTHORIZED)
            .body(Map.of("ok", false, "error", "Invalid or missing X-GameHub-Token")));
    }

    private static Mono<ResponseEntity<Map<String, Object>>> badRequest(String msg) {
        return Mono.just(ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(Map.of("ok", false, "error", msg == null ? "Bad request" : msg)));
    }
}
