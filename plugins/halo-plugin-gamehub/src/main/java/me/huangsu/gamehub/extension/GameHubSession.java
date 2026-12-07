package me.huangsu.gamehub.extension;

import java.time.Instant;
import run.halo.app.extension.AbstractExtension;
import run.halo.app.extension.GVK;

@GVK(
    group = "gamehub.huangsu.me",
    version = "v1alpha1",
    kind = "GameHubSession",
    plural = "gamehubsessions",
    singular = "gamehubsession"
)
public class GameHubSession extends AbstractExtension {

    private Spec spec = new Spec();

    public Spec getSpec() {
        return spec;
    }

    public void setSpec(Spec spec) {
        this.spec = spec != null ? spec : new Spec();
    }

    public static class Spec {
        private String date; // YYYY-MM-DD
        private String gameKey;
        private String gameName;
        private String platform;
        private String coverUrl;
        private Integer playtimeMinutes;
        private Integer sessionsCount;
        private Instant lastPlayedAt;

        public String getDate() { return date; }
        public void setDate(String date) { this.date = date; }

        public String getGameKey() { return gameKey; }
        public void setGameKey(String gameKey) { this.gameKey = gameKey; }

        public String getGameName() { return gameName; }
        public void setGameName(String gameName) { this.gameName = gameName; }

        public String getPlatform() { return platform; }
        public void setPlatform(String platform) { this.platform = platform; }

        public String getCoverUrl() { return coverUrl; }
        public void setCoverUrl(String coverUrl) { this.coverUrl = coverUrl; }

        public Integer getPlaytimeMinutes() { return playtimeMinutes; }
        public void setPlaytimeMinutes(Integer playtimeMinutes) { this.playtimeMinutes = playtimeMinutes; }

        public Integer getSessionsCount() { return sessionsCount; }
        public void setSessionsCount(Integer sessionsCount) { this.sessionsCount = sessionsCount; }

        public Instant getLastPlayedAt() { return lastPlayedAt; }
        public void setLastPlayedAt(Instant lastPlayedAt) { this.lastPlayedAt = lastPlayedAt; }
    }
}
