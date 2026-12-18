package com.coursehub.api_gateway.controller;

import io.swagger.v3.oas.annotations.Hidden;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

@Hidden
@RestController
public class AggregatedOpenApiController {

    private static final Logger log = LoggerFactory.getLogger(AggregatedOpenApiController.class);
    private static final Duration UPSTREAM_TIMEOUT = Duration.ofSeconds(3);

    private final JsonMapper jsonMapper;
    private final HttpClient httpClient;
    private final List<ServiceSpecTarget> targets;

    public AggregatedOpenApiController(
            JsonMapper jsonMapper,
            @Value("${AUTH_SERVICE_URL:http://localhost:${AUTH_PORT:8081}}") String authServiceUrl,
            @Value("${USERS_SERVICE_URL:http://localhost:${USERS_PORT:8082}}") String usersServiceUrl,
            @Value("${COURSES_SERVICE_URL:http://localhost:${COURSES_PORT:8083}}") String coursesServiceUrl) {
        this.jsonMapper = jsonMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(UPSTREAM_TIMEOUT)
                .build();
        this.targets = List.of(
                new ServiceSpecTarget("auth", trimTrailingSlash(authServiceUrl) + "/api/auth/v3/api-docs"),
                new ServiceSpecTarget("users", trimTrailingSlash(usersServiceUrl) + "/api/users/v3/api-docs"),
                new ServiceSpecTarget("courses", trimTrailingSlash(coursesServiceUrl) + "/api/courses/v3/api-docs"));
    }

    @GetMapping(value = "/api/v3/api-docs", produces = MediaType.APPLICATION_JSON_VALUE)
    public ObjectNode aggregatedApiDocs() {
        ObjectNode merged = jsonMapper.createObjectNode();
        merged.put("openapi", "3.1.0");

        ObjectNode info = merged.putObject("info");
        info.put("title", "CourseHub API");
        info.put("version", "v1");
        info.put("description", "Unified OpenAPI documentation for Auth, Users, and Courses services.");

        ArrayNode servers = merged.putArray("servers");
        servers.addObject().put("url", "/");

        ArrayNode mergedTags = merged.putArray("tags");
        Set<String> seenTagNames = new LinkedHashSet<>();

        ObjectNode mergedPaths = merged.putObject("paths");
        ObjectNode mergedComponents = merged.putObject("components");
        ObjectNode mergedSchemas = mergedComponents.putObject("schemas");
        ObjectNode mergedSecuritySchemes = mergedComponents.putObject("securitySchemes");

        for (ServiceSpecTarget target : targets) {
            JsonNode spec = fetchSpec(target);
            if (spec == null || !spec.isObject()) {
                continue;
            }

            JsonNode tags = spec.path("tags");
            if (tags.isArray()) {
                for (JsonNode tag : tags) {
                    String name = tag.path("name").asString("");
                    if (!name.isBlank() && seenTagNames.add(name)) {
                        mergedTags.add(tag);
                    }
                }
            }

            mergeObjectFields(spec.path("paths"), mergedPaths);

            JsonNode components = spec.path("components");
            if (components.isObject()) {
                mergeObjectFields(components.path("schemas"), mergedSchemas);
                mergeObjectFields(components.path("securitySchemes"), mergedSecuritySchemes);
            }
        }

        if (mergedTags.isEmpty()) {
            merged.remove("tags");
        }
        if (mergedSecuritySchemes.isEmpty()) {
            mergedComponents.remove("securitySchemes");
        }
        if (mergedSchemas.isEmpty()) {
            mergedComponents.remove("schemas");
        }
        if (mergedComponents.isEmpty()) {
            merged.remove("components");
        }

        return merged;
    }

    private JsonNode fetchSpec(ServiceSpecTarget target) {
        try {
            var request = HttpRequest.newBuilder(URI.create(target.specUrl()))
                    .timeout(UPSTREAM_TIMEOUT)
                    .header("Accept", MediaType.APPLICATION_JSON_VALUE)
                    .GET()
                    .build();
            var response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.warn("Skipping OpenAPI spec for '{}' ({} returned HTTP {})",
                        target.serviceName(), target.specUrl(), response.statusCode());
                return null;
            }
            return jsonMapper.readTree(response.body());
        } catch (Exception exception) {
            log.warn("Unable to fetch OpenAPI spec for '{}' from {}: {}",
                    target.serviceName(), target.specUrl(), exception.getMessage());
            return null;
        }
    }

    private void mergeObjectFields(JsonNode source, ObjectNode destination) {
        if (source == null || !source.isObject()) {
            return;
        }
        for (Map.Entry<String, JsonNode> entry : source.properties()) {
            destination.set(entry.getKey(), entry.getValue());
        }
    }

    private static String trimTrailingSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    private record ServiceSpecTarget(String serviceName, String specUrl) {
    }
}
