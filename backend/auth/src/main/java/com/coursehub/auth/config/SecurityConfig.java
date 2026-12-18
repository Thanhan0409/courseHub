package com.coursehub.auth.config;

import com.coursehub.auth.dto.ApiError;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import tools.jackson.databind.json.JsonMapper;

@Configuration
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JsonMapper jsonMapper) throws Exception {
        var registration = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.POST, "/api/auth/register");
        var checkEmail = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.POST, "/api/auth/check-email");
        var login = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.POST, "/api/auth/login");
        var refresh = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.POST, "/api/auth/refresh");
        var logout = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.POST, "/api/auth/logout");
        var openApiDocs = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.GET, "/api/auth/v3/api-docs");
        var jwks = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.GET, "/api/auth/.well-known/jwks.json");
        return http
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(registration, checkEmail, login, refresh, logout, openApiDocs, jwks)
                        .permitAll()
                        .anyRequest().authenticated())
                // Bearer tokens are sent explicitly in a header; cookies do not authenticate requests.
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
                        .jwt(jwt -> {})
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
