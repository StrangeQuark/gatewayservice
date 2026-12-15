package com.strangequark.gatewayservice.config;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.config.GatewayProperties;
import org.springframework.context.annotation.Configuration;

import java.util.Set;
import java.util.TreeSet;

@Configuration
public class HostsConfig {
    @Value("${main.host}")
    private String mainHost;

    @Value("${jenkins.host}")
    private String jenkinsHost;

    private final GatewayProperties gatewayProperties;
    private final Set<String> redirectHosts = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

    public HostsConfig(GatewayProperties gatewayProperties) {
        this.gatewayProperties = gatewayProperties;
    }

    @PostConstruct
    public void configureRedirectHosts() {
        redirectHosts.add(mainHost);
        redirectHosts.add(jenkinsHost);
        gatewayProperties.getRoutes().stream()
                .flatMap(route -> route.getPredicates().stream())
                .filter(predicate -> "Host".equals(predicate.getName()))
                .flatMap(predicate -> predicate.getArgs().values().stream())
                .forEach(redirectHosts::add);
    }

    public String getMainHost() {
        return mainHost;
    }

    public String getJenkinsHost() {
        return jenkinsHost;
    }

    public boolean isRedirectHost(String hostname) {
        return redirectHosts.contains(hostname);
    }
}
