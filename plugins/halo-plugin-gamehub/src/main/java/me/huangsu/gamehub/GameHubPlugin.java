package me.huangsu.gamehub;

import me.huangsu.gamehub.extension.GameHubProfile;
import me.huangsu.gamehub.extension.GameHubSession;
import org.springframework.stereotype.Component;
import run.halo.app.extension.SchemeManager;
import run.halo.app.plugin.BasePlugin;
import run.halo.app.plugin.PluginContext;

@Component
public class GameHubPlugin extends BasePlugin {

    private final SchemeManager schemeManager;

    public GameHubPlugin(PluginContext pluginContext, SchemeManager schemeManager) {
        super(pluginContext);
        this.schemeManager = schemeManager;
    }

    @Override
    public void start() {
        schemeManager.register(GameHubProfile.class);
        schemeManager.register(GameHubSession.class);
    }

    @Override
    public void stop() {
        schemeManager.unregister(schemeManager.get(GameHubProfile.class));
        schemeManager.unregister(schemeManager.get(GameHubSession.class));
    }
}
