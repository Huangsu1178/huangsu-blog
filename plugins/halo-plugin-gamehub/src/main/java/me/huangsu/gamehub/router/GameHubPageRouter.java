package me.huangsu.gamehub.router;

import me.huangsu.gamehub.service.GameHubDistributionService;
import me.huangsu.gamehub.service.GameHubSettingService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.server.RequestPredicates;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerResponse;

@Configuration
public class GameHubPageRouter {

    @Bean
    public RouterFunction<ServerResponse> gameHubStandaloneRoute(
        GameHubSettingService settingService,
        GameHubDistributionService distributionService
    ) {
        return RouterFunctions.route(RequestPredicates.GET("/gamehub"), request ->
            settingService.getBasic().flatMap(basic -> {
                if (!basic.getEnable_gamehub() || !basic.getEnable_standalone_page()) {
                    return ServerResponse.notFound().build();
                }
                var site = distributionService.resolveSite(request.exchange().getRequest());
                String html = distributionService.renderStandalonePageHtml(site);
                return ServerResponse.ok()
                    .contentType(MediaType.parseMediaType("text/html;charset=UTF-8"))
                    .bodyValue(html);
            })
        );
    }
}
