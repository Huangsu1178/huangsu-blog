package me.huangsu.gamehub.scheduler;

import me.huangsu.gamehub.service.MajsoulSyncService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class GameHubScheduler {

    private static final Logger log = LoggerFactory.getLogger(GameHubScheduler.class);
    private final MajsoulSyncService majsoulSyncService;

    public GameHubScheduler(MajsoulSyncService majsoulSyncService) {
        this.majsoulSyncService = majsoulSyncService;
    }

    // Every 6 hours, silently pull Majsoul koromo stats if enabled
    @Scheduled(fixedDelay = 6 * 60 * 60 * 1000L, initialDelay = 90 * 1000L)
    public void scheduledMajsoulSync() {
        majsoulSyncService.syncIfEnabled(false)
            .doOnNext(res -> {
                if (Boolean.TRUE.equals(res.get("synced"))) {
                    log.info("GameHub scheduled Majsoul koromo sync OK: {}", res);
                }
            })
            .subscribe();
    }
}
