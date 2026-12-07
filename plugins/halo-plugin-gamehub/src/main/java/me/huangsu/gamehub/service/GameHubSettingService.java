package me.huangsu.gamehub.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import run.halo.app.plugin.ReactiveSettingFetcher;

@Service
public class GameHubSettingService {

    private final ReactiveSettingFetcher settingFetcher;

    public GameHubSettingService(ReactiveSettingFetcher settingFetcher) {
        this.settingFetcher = settingFetcher;
    }

    public Mono<BasicSettings> getBasic() {
        return settingFetcher.fetch("basic", BasicSettings.class)
            .defaultIfEmpty(new BasicSettings());
    }

    public Mono<ArenaSettings> getArena() {
        return settingFetcher.fetch("arena", ArenaSettings.class)
            .defaultIfEmpty(new ArenaSettings());
    }

    public Mono<LolSettings> getLol() {
        return settingFetcher.fetch("lol", LolSettings.class)
            .defaultIfEmpty(new LolSettings());
    }

    public Mono<MajsoulSettings> getMajsoul() {
        return settingFetcher.fetch("majsoul", MajsoulSettings.class)
            .defaultIfEmpty(new MajsoulSettings());
    }

    public Mono<CustomSettings> getCustom() {
        return settingFetcher.fetch("custom", CustomSettings.class)
            .defaultIfEmpty(new CustomSettings());
    }

    public Mono<AllSettings> getAll() {
        return Mono.zip(getBasic(), getArena(), getLol(), getMajsoul(), getCustom())
            .map(t -> new AllSettings(t.getT1(), t.getT2(), t.getT3(), t.getT4(), t.getT5()));
    }

    public record AllSettings(
        BasicSettings basic,
        ArenaSettings arena,
        LolSettings lol,
        MajsoulSettings majsoul,
        CustomSettings custom
    ) {}

    public static class BasicSettings {
        private Boolean enable_gamehub = true;
        private Boolean enable_standalone_page = true;
        private String ingest_token = "";
        private Boolean merge_steam_heatmap = true;
        private String section_title = "非 Steam 战绩档案";
        private String section_subtitle = "暗区突围端游 · 英雄联盟国服 · 雀魂麻将与更多平台实时动态";

        public Boolean getEnable_gamehub() { return enable_gamehub == null || enable_gamehub; }
        public void setEnable_gamehub(Boolean v) { this.enable_gamehub = v; }

        public Boolean getEnable_standalone_page() { return enable_standalone_page == null || enable_standalone_page; }
        public void setEnable_standalone_page(Boolean v) { this.enable_standalone_page = v; }

        public String getIngest_token() { return ingest_token == null ? "" : ingest_token.trim(); }
        public void setIngest_token(String v) { this.ingest_token = v; }

        public Boolean getMerge_steam_heatmap() { return merge_steam_heatmap == null || merge_steam_heatmap; }
        public void setMerge_steam_heatmap(Boolean v) { this.merge_steam_heatmap = v; }

        public String getSection_title() {
            return (section_title == null || section_title.isBlank()) ? "非 Steam 战绩档案" : section_title;
        }
        public void setSection_title(String v) { this.section_title = v; }

        public String getSection_subtitle() {
            return (section_subtitle == null || section_subtitle.isBlank())
                ? "暗区突围端游 · 英雄联盟国服 · 雀魂麻将与更多平台实时动态"
                : section_subtitle;
        }
        public void setSection_subtitle(String v) { this.section_subtitle = v; }
    }

    public static class ArenaSettings {
        private Boolean enabled = true;
        private String display_name = "暗区突围：无限";
        private String platform = "WeGame 端游";
        private String cover_url = "https://shared.fastly.steamstatic.com/store_item_assets/steam/apps/2073620/header.jpg";
        private String player_name = "";
        private String season = "";
        private String rank_text = "";
        private String extraction_rate = "";
        private String total_assets = "";
        private String kd_ratio = "";
        private String favorite_map = "";

        public Boolean getEnabled() { return enabled == null || enabled; }
        public void setEnabled(Boolean v) { this.enabled = v; }

        public String getDisplay_name() { return blankFallback(display_name, "暗区突围：无限"); }
        public void setDisplay_name(String v) { this.display_name = v; }

        public String getPlatform() { return blankFallback(platform, "WeGame 端游"); }
        public void setPlatform(String v) { this.platform = v; }

        public String getCover_url() {
            return blankFallback(cover_url, "https://shared.fastly.steamstatic.com/store_item_assets/steam/apps/2073620/header.jpg");
        }
        public void setCover_url(String v) { this.cover_url = v; }

        public String getPlayer_name() { return safe(player_name); }
        public void setPlayer_name(String v) { this.player_name = v; }

        public String getSeason() { return safe(season); }
        public void setSeason(String v) { this.season = v; }

        public String getRank_text() { return safe(rank_text); }
        public void setRank_text(String v) { this.rank_text = v; }

        public String getExtraction_rate() { return safe(extraction_rate); }
        public void setExtraction_rate(String v) { this.extraction_rate = v; }

        public String getTotal_assets() { return safe(total_assets); }
        public void setTotal_assets(String v) { this.total_assets = v; }

        public String getKd_ratio() { return safe(kd_ratio); }
        public void setKd_ratio(String v) { this.kd_ratio = v; }

        public String getFavorite_map() { return safe(favorite_map); }
        public void setFavorite_map(String v) { this.favorite_map = v; }
    }

    public static class LolSettings {
        private Boolean enabled = true;
        private String display_name = "英雄联盟";
        private String platform = "国服 · LCU";
        private String server_name = "国服";
        private String cover_url = "/themes/halo-theme-hydro-minim/assets/images/games/lol-cover.svg";
        private String player_name = "";
        private String rank_text = "";

        public Boolean getEnabled() { return enabled == null || enabled; }
        public void setEnabled(Boolean v) { this.enabled = v; }

        public String getDisplay_name() { return blankFallback(display_name, "英雄联盟"); }
        public void setDisplay_name(String v) { this.display_name = v; }

        public String getPlatform() { return blankFallback(platform, "国服 · LCU"); }
        public void setPlatform(String v) { this.platform = v; }

        public String getServer_name() { return blankFallback(server_name, "国服"); }
        public void setServer_name(String v) { this.server_name = v; }

        public String getCover_url() {
            return blankFallback(cover_url, "/themes/halo-theme-hydro-minim/assets/images/games/lol-cover.svg");
        }
        public void setCover_url(String v) { this.cover_url = v; }

        public String getPlayer_name() { return safe(player_name); }
        public void setPlayer_name(String v) { this.player_name = v; }

        public String getRank_text() { return safe(rank_text); }
        public void setRank_text(String v) { this.rank_text = v; }
    }

    public static class MajsoulSettings {
        private Boolean enabled = true;
        private String display_name = "雀魂麻将";
        private String platform = "雀魂 · 全段位";
        private String cover_url = "https://shared.fastly.steamstatic.com/store_item_assets/steam/apps/1329410/header_schinese.jpg";
        private Boolean enable_koromo_sync = false;
        private String koromo_nickname = "";
        private String koromo_mode = "pl4";
        private String player_name = "";
        private String rank_4p = "";
        private String rank_3p = "";

        public Boolean getEnabled() { return enabled == null || enabled; }
        public void setEnabled(Boolean v) { this.enabled = v; }

        public String getDisplay_name() { return blankFallback(display_name, "雀魂麻将"); }
        public void setDisplay_name(String v) { this.display_name = v; }

        public String getPlatform() { return blankFallback(platform, "雀魂 · 全段位"); }
        public void setPlatform(String v) { this.platform = v; }

        public String getCover_url() {
            return blankFallback(cover_url, "https://shared.fastly.steamstatic.com/store_item_assets/steam/apps/1329410/header_schinese.jpg");
        }
        public void setCover_url(String v) { this.cover_url = v; }

        public Boolean getEnable_koromo_sync() { return Boolean.TRUE.equals(enable_koromo_sync); }
        public void setEnable_koromo_sync(Boolean v) { this.enable_koromo_sync = v; }

        public String getKoromo_nickname() { return safe(koromo_nickname); }
        public void setKoromo_nickname(String v) { this.koromo_nickname = v; }

        public String getKoromo_mode() { return "pl3".equalsIgnoreCase(koromo_mode) ? "pl3" : "pl4"; }
        public void setKoromo_mode(String v) { this.koromo_mode = v; }

        public String getPlayer_name() { return safe(player_name); }
        public void setPlayer_name(String v) { this.player_name = v; }

        public String getRank_4p() { return safe(rank_4p); }
        public void setRank_4p(String v) { this.rank_4p = v; }

        public String getRank_3p() { return safe(rank_3p); }
        public void setRank_3p(String v) { this.rank_3p = v; }
    }

    public static class CustomSettings {
        private List<CustomGameItem> games = new ArrayList<>();

        public List<CustomGameItem> getGames() {
            return games == null ? Collections.emptyList() : games;
        }
        public void setGames(List<CustomGameItem> games) { this.games = games; }
    }

    public static class CustomGameItem {
        private String game_key;
        private String name;
        private String platform;
        private String cover_url;
        private String rank_text;
        private String status_text;
        private Double total_hours;
        private String note;
        private String url;

        public String getGame_key() { return safe(game_key); }
        public void setGame_key(String v) { this.game_key = v; }

        public String getName() { return safe(name); }
        public void setName(String v) { this.name = v; }

        public String getPlatform() { return blankFallback(platform, "PC"); }
        public void setPlatform(String v) { this.platform = v; }

        public String getCover_url() { return safe(cover_url); }
        public void setCover_url(String v) { this.cover_url = v; }

        public String getRank_text() { return safe(rank_text); }
        public void setRank_text(String v) { this.rank_text = v; }

        public String getStatus_text() { return blankFallback(status_text, "游玩中"); }
        public void setStatus_text(String v) { this.status_text = v; }

        public Double getTotal_hours() { return total_hours == null ? 0.0 : total_hours; }
        public void setTotal_hours(Double v) { this.total_hours = v; }

        public String getNote() { return safe(note); }
        public void setNote(String v) { this.note = v; }

        public String getUrl() { return safe(url); }
        public void setUrl(String v) { this.url = v; }
    }

    private static String safe(String s) {
        return s == null ? "" : s.trim();
    }

    private static String blankFallback(String s, String def) {
        return (s == null || s.isBlank()) ? def : s.trim();
    }
}
