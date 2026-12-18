package com.coursehub.courses.config;

import com.coursehub.courses.dto.ApiError;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import tools.jackson.databind.json.JsonMapper;

@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JsonMapper jsonMapper,
            JwtAuthenticationConverter jwtAuthenticationConverter) throws Exception {
        var openApiDocs = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.GET, "/api/courses/v3/api-docs");
        var actuatorHealth = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.GET, "/actuator/health");
        var publicCategories = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.GET, "/api/courses/categories");
        var teacherCourses = PathPatternRequestMatcher.withDefaults()
                .matcher("/api/courses/teacher/**");

        return http
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(openApiDocs, actuatorHealth, publicCategories).permitAll()
                        .requestMatchers(teacherCourses).hasAnyRole("TEACHER", "ADMIN")
                        .anyRequest().authenticated())
                .csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, exception) -> unauthorized(response, jsonMapper))
                        .accessDeniedHandler((request, response, exception) -> writeError(response, jsonMapper,
                                new ApiError(403, "FORBIDDEN", "Access denied", Map.of()))))
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter))
                        .authenticationEntryPoint((request, response, exception) -> unauthorized(response, jsonMapper)))
                .build();
    }

    private void unauthorized(HttpServletResponse response, JsonMapper jsonMapper) throws IOException {
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        writeError(response, jsonMapper,
                new ApiError(401, "UNAUTHORIZED", "A valid Bearer token is required", Map.of()));
    }

    private void writeError(HttpServletResponse response, JsonMapper jsonMapper, ApiError error) throws IOException {
        response.setStatus(error.status());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        jsonMapper.writeValue(response.getOutputStream(), error);
    }
}