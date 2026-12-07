package me.huangsu.gamehub.extension;

import java.time.Instant;
import run.halo.app.extension.AbstractExtension;
import run.halo.app.extension.GVK;

@GVK(
    group = "gamehub.huangsu.me",
    version = "v1alpha1",
    kind = "GameHubProfile",
    plural = "gamehubprofiles",
    singular = "gamehubprofile"
)
public class GameHubProfile extends AbstractExtension {

    private Spec spec = new Spec();

    public Spec getSpec() {
        return spec;
    }

    public void setSpec(Spec spec) {
        this.spec = spec != null ? spec : new Spec();
    }

    public static class Spec {
        private String gameKey;
        private String gameName;
        private String platform;
        private String coverUrl;
        private String playerName;
        private String avatarUrl;
        private String serverName;
        private String season;
        private String rankText;
        private String rankSubText;
        private String statusText;
        private Integer totalPlaytimeMinutes;
        private Instant lastSyncedAt;
        private String syncSource;
        private String metricsJson;

        public String getGameKey() { return gameKey; }
        public void setGameKey(String gameKey) { this.gameKey = gameKey; }

        public String getGameName() { return gameName; }
        public void setGameName(String gameName) { this.gameName = gameName; }

        public String getPlatform() { return platform; }
        public void setPlatform(String platform) { this.platform = platform; }

        public String getCoverUrl() { return coverUrl; }
        public void setCoverUrl(String coverUrl) { this.coverUrl = coverUrl; }

        public String getPlayerName() { return playerName; }
        public void setPlayerName(String playerName) { this.playerName = playerName; }

        public String getAvatarUrl() { return avatarUrl; }
        public void setAvatarUrl(String avatarUrl) { this.avatarUrl = avatarUrl; }

        public String getServerName() { return serverName; }
        public void setServerName(String serverName) { this.serverName = serverName; }

        public String getSeason() { return season; }
        public void setSeason(String season) { this.season = season; }

        public String getRankText() { return rankText; }
        public void setRankText(String rankText) { this.rankText = rankText; }

        public String getRankSubText() { return rankSubText; }
        public void setRankSubText(String rankSubText) { this.rankSubText = rankSubText; }

        public String getStatusText() { return statusText; }
        public void setStatusText(String statusText) { this.statusText = statusText; }

        public Integer getTotalPlaytimeMinutes() { return totalPlaytimeMinutes; }
        public void setTotalPlaytimeMinutes(Integer totalPlaytimeMinutes) { this.totalPlaytimeMinutes = totalPlaytimeMinutes; }

        public Instant getLastSyncedAt() { return lastSyncedAt; }
        public void setLastSyncedAt(Instant lastSyncedAt) { this.lastSyncedAt = lastSyncedAt; }

        public String getSyncSource() { return syncSource; }
        public void setSyncSource(String syncSource) { this.syncSource = syncSource; }

        public String getMetricsJson() { return metricsJson; }
        public void setMetricsJson(String metricsJson) { this.metricsJson = metricsJson; }
    }
}
