package com.strangequark.gatewayservice.routetests;

import org.junit.jupiter.api.AfterAll;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;
import reactor.netty.DisposableServer;
import reactor.netty.http.server.HttpServer;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = """
        SPRING_APPLICATION_JSON={"spring.cloud.gateway.server.webflux.routes":[{"id":"configured_host","order":-1,"uri":"${test.configured-upstream-url}","predicates":["Host=configured.test"]}]}
        """)
@AutoConfigureWebTestClient
@AutoConfigureObservability
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@ActiveProfiles("test")
public class GatewayRouteTest {
    private static final DisposableServer mockServer = HttpServer.create()
            .port(0)
            .handle((request, response) -> response
                    .header("X-Test-Route", request.uri())
                    .header("X-Test-Traceparent", request.requestHeaders().get("traceparent", "missing"))
                    .sendString(Mono.just(request.uri())))
            .bindNow();

    @Autowired
    private WebTestClient webTestClient;

    @DynamicPropertySource
    static void serviceUrls(DynamicPropertyRegistry registry) {
        registry.add("service.jenkins.url", GatewayRouteTest::getMockServerUrl);
        registry.add("service.auth.url", GatewayRouteTest::getMockServerUrl);
        registry.add("service.email.url", GatewayRouteTest::getMockServerUrl);
        registry.add("service.file.url", GatewayRouteTest::getMockServerUrl);
        registry.add("service.vault.url", GatewayRouteTest::getMockServerUrl);
        registry.add("service.telemetry.url", GatewayRouteTest::getMockServerUrl);
        registry.add("service.vpn.url", GatewayRouteTest::getMockServerUrl);
        registry.add("service.react.url", GatewayRouteTest::getMockServerUrl);
        registry.add("test.configured-upstream-url", GatewayRouteTest::getMockServerUrl);
    }

    @AfterAll
    static void shutdownMockServer() {
        mockServer.disposeNow();
    }

    @Test
    void testJenkinsRouteForwarding() {
        testRoute("/", "jenkins.test");
    }

    @Test
    void testEnvironmentConfiguredHostRoute() {
        String path = "/api/configured-host";
        testRoute(path, "configured.test");

        webTestClient.get().uri(path)
                .header(HttpHeaders.HOST, "other.test")
                .exchange()
                .expectStatus().isNotFound();
    }

    @Test
    void testAuthRouteForwarding() {
        testRoute("/api/auth/health", null);
    }

    @Test
    void testEmailRouteForwarding() {
        testRoute("/api/email/health", null);
    }

    @Test
    void testFileRouteForwarding() {
        testRoute("/api/file/health", null);
    }

    @Test
    void testVaultRouteForwarding() {
        testRoute("/api/vault/health", null);
    }

    @Test
    void testTelemetryRouteForwarding() {
        testRoute("/api/telemetry/health", null);
    }

    @Test
    void testVpnRouteForwarding() {
        testRoute("/api/vpn/health", null);
    }

    @Test
    void testReactRouteForwarding() {
        testRoute("/", null);
    }

    @Test
    void testTraceContinuesThroughGateway() {
        String traceId = "4bf92f3577b34da6a3ce929d0e0e4736";
        webTestClient.get().uri("/api/auth/health")
                .header("traceparent", "00-" + traceId + "-00f067aa0ba902b7-01")
                .header(HttpHeaders.ORIGIN, "http://localhost:6080")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals("X-Trace-ID", traceId)
                .expectHeader().value("X-Test-Traceparent",
                        value -> org.junit.jupiter.api.Assertions.assertTrue(value.startsWith("00-" + traceId + "-")))
                .expectHeader().value(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS,
                        value -> org.junit.jupiter.api.Assertions.assertTrue(value.contains("X-Trace-ID")));
    }

    private static String getMockServerUrl() {
        return "http://localhost:" + mockServer.port();
    }

    private void testRoute(String path, String host) {
        WebTestClient.RequestHeadersSpec<?> request = webTestClient.get()
                .uri(path);

        if(host != null)
            request.header(HttpHeaders.HOST, host);

        request.exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals("X-Powered-By", "Gateway Service")
                .expectHeader().valueEquals("X-Test-Route", path)
                .expectBody(String.class).isEqualTo(path);
    }
}
