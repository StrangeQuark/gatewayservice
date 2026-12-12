package com.strangequark.gatewayservice.config;

import io.netty.handler.codec.http.HttpHeaderNames;
import io.netty.handler.codec.http.HttpResponseStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import reactor.netty.DisposableServer;
import reactor.netty.http.server.HttpServer;

import java.util.Locale;

@Configuration
@ConditionalOnProperty(name = "server.ssl.enabled", havingValue = "true")
public class HttpRedirectConfig {
    @Bean(destroyMethod = "disposeNow")
    DisposableServer httpRedirectServer(HostsConfig hostsConfig,
                                        @Value("${http.redirect.port}") int httpRedirectPort) {
        return HttpServer.create()
                .host("0.0.0.0")
                .port(httpRedirectPort)
                .handle((request, response) -> {
                    String uri = request.uri();
                    if (!uri.startsWith("/")) {
                        return response.status(HttpResponseStatus.BAD_REQUEST).send();
                    }

                    String host = request.requestHeaders().get(HttpHeaderNames.HOST);
                    String hostname = host == null ? "" : host.split(":", 2)[0].toLowerCase(Locale.ROOT);
                    String target = hostsConfig.getHosts().values().contains(hostname)
                            ? hostname : hostsConfig.getHosts().get("main");

                    return response.status(HttpResponseStatus.PERMANENT_REDIRECT)
                            .header(HttpHeaderNames.LOCATION, "https://" + target + uri)
                            .send();
                })
                .bindNow();
    }
}
