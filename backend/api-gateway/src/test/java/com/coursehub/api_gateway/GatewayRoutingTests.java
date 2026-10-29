package com.coursehub.api_gateway;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GatewayRoutingTests {

    private static final Map<String, HttpServer> UPSTREAMS = new LinkedHashMap<>();
    private static final AtomicInteger UPSTREAM_CALLS = new AtomicInteger();

    static {
        for (String service : new String[] {"auth", "users", "courses"}) {
            try {
                HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
                server.createContext("/", exchange -> {
                    UPSTREAM_CALLS.incrementAndGet();
                    String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                    byte[] response = (exchange.getRequestMethod() + "|" + exchange.getRequestURI()
                            + "|" + body).getBytes(StandardCharsets.UTF_8);
                    exchange.getResponseHeaders().set("X-Upstream", service);
                    exchange.sendResponseHeaders(200, response.length);
                    try (var output = exchange.getResponseBody()) {
                        output.write(response);
                    } finally {
                        exchange.close();
                    }
                });
                server.start();
                UPSTREAMS.put(service, server);
            } catch (IOException exception) {
                UPSTREAMS.values().forEach(server -> server.stop(0));
                throw new ExceptionInInitializerError(exception);
            }
        }
    }

    @DynamicPropertySource
    static void upstreamProperties(DynamicPropertyRegistry registry) {
        // A complete URL must override the port-based default for Auth.
        registry.add("AUTH_PORT", () -> "1");
        registry.add("AUTH_SERVICE_URL", () -> "http://localhost:" + UPSTREAMS.get("auth").getAddress().getPort());
        // The other routes must resolve their nested port placeholders.
        registry.add("USERS_PORT", () -> UPSTREAMS.get("users").getAddress().getPort());
        registry.add("COURSES_PORT", () -> UPSTREAMS.get("courses").getAddress().getPort());
    }

    @Autowired
    private Environment environment;

    @AfterAll
    static void stopUpstreams() {
        UPSTREAMS.values().forEach(server -> server.stop(0));
    }

    @Test
    void forwardsEachRouteWithOriginalPathQueryMethodAndBody() throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            for (String service : UPSTREAMS.keySet()) {
                String path = "/api/" + service + "/probe/123?search=hello%20world&page=2";
                for (String method : new String[] {"GET", "POST"}) {
                    String body = method.equals("POST") ? "{\"message\":\"routing probe\"}" : "";
                    HttpRequest request = HttpRequest.newBuilder(gatewayUri(path))
                            .timeout(Duration.ofSeconds(10))
                            .header("Content-Type", "application/json")
                            .method(method, HttpRequest.BodyPublishers.ofString(body))
                            .build();
                    HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
                    assertEquals(200, response.statusCode());
                    assertEquals(service, response.headers().firstValue("X-Upstream").orElseThrow());
                    assertEquals(method + "|" + path + "|" + body, response.body());
                }
            }
        }
    }

    @Test
    void doesNotForwardUnmatchedPathsOrGatewayHealth() throws Exception {
        int callsBefore = UPSTREAM_CALLS.get();
        try (HttpClient client = HttpClient.newHttpClient()) {
            for (String path : new String[] {"/api/unknown/probe", "/api/users-other/probe"}) {
                var response = client.send(HttpRequest.newBuilder(gatewayUri(path))
                                .timeout(Duration.ofSeconds(10)).GET().build(),
                        HttpResponse.BodyHandlers.ofString());
                assertEquals(404, response.statusCode());
            }
            var health = client.send(HttpRequest.newBuilder(gatewayUri("/actuator/health"))
                            .timeout(Duration.ofSeconds(10)).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(200, health.statusCode());
        }
        assertEquals(callsBefore, UPSTREAM_CALLS.get());
    }

    private URI gatewayUri(String path) {
        return URI.create("http://localhost:" + environment.getRequiredProperty("local.server.port") + path);
    }
}
