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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
                    String requestPath = exchange.getRequestURI().getPath();
                    boolean openApiRequest = requestPath.endsWith("/v3/api-docs");
                    String responseBody = openApiRequest
                            ? "{\"openapi\":\"3.1.0\",\"info\":{\"title\":\"" + service
                                    + "\",\"version\":\"test\"},\"tags\":[{\"name\":\"" + service
                                    + "\"}],\"paths\":{\"/api/" + service + "/ping\":{\"get\":{\"tags\":[\"" + service
                                    + "\"],\"responses\":{\"200\":{\"description\":\"OK\"}}}}},\"components\":{\"schemas\":{\""
                                    + service + "Dto\":{\"type\":\"object\"}},\"securitySchemes\":{\"bearerAuth\":{\"type\":\"http\",\"scheme\":\"bearer\",\"bearerFormat\":\"JWT\"}}}}"
                            : exchange.getRequestMethod() + "|" + exchange.getRequestURI() + "|" + body;
                    if (openApiRequest) {
                        exchange.getResponseHeaders().set("Content-Type", "application/json");
                    }
                    byte[] response = responseBody.getBytes(StandardCharsets.UTF_8);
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

    @Test
    void allowsCorsPreflightFromFrontendAndRejectsOtherOrigins() throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            var allowed = client.send(HttpRequest.newBuilder(gatewayUri("/api/auth/check-email"))
                            .timeout(Duration.ofSeconds(10))
                            .header("Origin", "http://localhost:5173")
                            .header("Access-Control-Request-Method", "POST")
                            .header("Access-Control-Request-Headers", "authorization,content-type")
                            .method("OPTIONS", HttpRequest.BodyPublishers.noBody()).build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(200, allowed.statusCode(), allowed.body());
            assertEquals("http://localhost:5173",
                    allowed.headers().firstValue("Access-Control-Allow-Origin").orElseThrow());
            assertTrue(allowed.headers().firstValue("Access-Control-Allow-Methods").orElseThrow().contains("POST"));
            String allowedHeaders = allowed.headers().firstValue("Access-Control-Allow-Headers").orElseThrow()
                    .toLowerCase();
            assertTrue(allowedHeaders.contains("authorization"));
            assertTrue(allowedHeaders.contains("content-type"));

            var rejected = client.send(HttpRequest.newBuilder(gatewayUri("/api/auth/check-email"))
                            .timeout(Duration.ofSeconds(10))
                            .header("Origin", "http://localhost:5174")
                            .header("Access-Control-Request-Method", "POST")
                            .method("OPTIONS", HttpRequest.BodyPublishers.noBody()).build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(403, rejected.statusCode(), rejected.body());
            assertFalse(rejected.headers().firstValue("Access-Control-Allow-Origin").isPresent());
        }
    }

    @Test
    void exposesSharedSwaggerUiAndProxiesServiceOpenApiSpecs() throws Exception {
        try (HttpClient client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).build()) {
            var ui = client.send(HttpRequest.newBuilder(gatewayUri("/api/docs"))
                            .timeout(Duration.ofSeconds(10)).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(200, ui.statusCode(), ui.body());
            assertTrue(ui.body().toLowerCase().contains("swagger-ui"));

            var swaggerConfig = client.send(HttpRequest.newBuilder(gatewayUri("/v3/api-docs/swagger-config"))
                            .timeout(Duration.ofSeconds(10)).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(200, swaggerConfig.statusCode(), swaggerConfig.body());
            assertTrue(swaggerConfig.body().contains("\"/api/v3/api-docs\""), swaggerConfig.body());
            assertTrue(swaggerConfig.body().contains("\"persistAuthorization\":true"), swaggerConfig.body());
            assertFalse(swaggerConfig.body().contains("\"urls\":["), swaggerConfig.body());

            var unified = client.send(HttpRequest.newBuilder(gatewayUri("/api/v3/api-docs"))
                            .timeout(Duration.ofSeconds(10)).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(200, unified.statusCode(), unified.body());
            assertTrue(unified.body().contains("\"openapi\":\"3.1.0\""), unified.body());
            assertTrue(unified.body().contains("\"/api/auth/ping\""), unified.body());
            assertTrue(unified.body().contains("\"/api/users/ping\""), unified.body());
            assertTrue(unified.body().contains("\"/api/courses/ping\""), unified.body());
            assertTrue(unified.body().contains("\"authDto\""), unified.body());
            assertTrue(unified.body().contains("\"usersDto\""), unified.body());
            assertTrue(unified.body().contains("\"coursesDto\""), unified.body());
            assertTrue(unified.body().contains("\"bearerAuth\""), unified.body());

            for (String service : UPSTREAMS.keySet()) {
                String path = "/api/" + service + "/v3/api-docs";
                var spec = client.send(HttpRequest.newBuilder(gatewayUri(path))
                                .timeout(Duration.ofSeconds(10)).GET().build(),
                        HttpResponse.BodyHandlers.ofString());
                assertEquals(200, spec.statusCode(), spec.body());
                assertEquals(service, spec.headers().firstValue("X-Upstream").orElseThrow());
                assertTrue(spec.body().contains("\"openapi\":\"3.1.0\""));
            }
        }
    }

    private URI gatewayUri(String path) {
        return URI.create("http://localhost:" + environment.getRequiredProperty("local.server.port") + path);
    }
}
