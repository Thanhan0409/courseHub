package com.coursehub.auth;

import com.coursehub.auth.config.JwtConfig;
import com.coursehub.auth.messaging.AuthEventPublisher;
import com.coursehub.auth.messaging.AuthRpcListener;
import com.coursehub.auth.messaging.AuthUserRpcRequest;
import com.coursehub.auth.messaging.AuthUserSnapshotReply;
import com.coursehub.auth.messaging.PromoteTeacherReply;
import com.coursehub.auth.messaging.UserRegisteredEvent;
import com.coursehub.auth.repository.AccountRepository;
import com.coursehub.auth.repository.RefreshTokenRepository;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.rabbitmq.listener.simple.auto-startup=false")
class AuthFlowTests {

    private final Set<String> createdEmails = ConcurrentHashMap.newKeySet();

    @Autowired
    private Environment environment;
    @Autowired
    private JsonMapper jsonMapper;
    @Autowired
    private AccountRepository repository;
    @Autowired
    private RefreshTokenRepository refreshTokenRepository;
    @Autowired
    private JwtDecoder jwtDecoder;
    @Autowired
    private JwtEncoder jwtEncoder;
    @Autowired
    private Clock clock;
    @Autowired
    private AuthRpcListener authRpcListener;
    @MockitoBean
    private AuthEventPublisher authEventPublisher;

    @AfterEach
    void cleanUpTestAccounts() {
        for (String email : createdEmails) {
            repository.findByEmail(email).ifPresent(repository::delete);
        }
        createdEmails.clear();
    }

    @Test
    void emailFirstFlowRegistersLogsInAndAuthenticatesBothTokens() throws Exception {
        String email = email();
        var firstStep = post("/check-email", Map.of("email", " " + email.toUpperCase(Locale.ROOT) + " "));
        assertEquals(200, firstStep.statusCode(), firstStep.body());
        assertEquals("REGISTER", json(firstStep).path("nextStep").asText());
        assertEquals(email, json(firstStep).path("email").asText());
        assertTrue(repository.findByEmail(email).isEmpty());

        var registration = post("/register", registration(email, "LearnSpring123!"));
        assertEquals(201, registration.statusCode(), registration.body());
        var registered = json(registration);
        assertAuthenticationResponse(registered);
        assertTrue(registration.headers().allValues("set-cookie").isEmpty());
        assertEquals("An", registered.path("account").path("firstName").asText());
        assertEquals("Nguy\u1ec5n", registered.path("account").path("lastName").asText());
        String signupToken = registered.path("accessToken").asText();
        var signupMe = getMe("Bearer " + signupToken);
        assertEquals(200, signupMe.statusCode(), signupMe.body());
        assertEquals(registered.path("account"), json(signupMe));

        var nextStep = post("/check-email", Map.of("email", email));
        assertEquals("LOGIN", json(nextStep).path("nextStep").asText());
        var login = post("/login", Map.of("email", " " + email.toUpperCase(Locale.ROOT) + " ",
                "password", "LearnSpring123!"));
        assertEquals(200, login.statusCode(), login.body());
        var loggedIn = json(login);
        assertAuthenticationResponse(loggedIn);
        assertEquals(registered.path("account"), loggedIn.path("account"));
        String loginToken = loggedIn.path("accessToken").asText();
        assertNotEquals(signupToken, loginToken);
        assertEquals(200, getMe("Bearer " + loginToken).statusCode());

        var eventCaptor = ArgumentCaptor.forClass(UserRegisteredEvent.class);
        verify(authEventPublisher, atLeastOnce()).publishUserRegistered(eventCaptor.capture());
        assertTrue(eventCaptor.getAllValues().stream().anyMatch(e -> email.equals(e.email())));

        var jwt = jwtDecoder.decode(loginToken);
        assertEquals(loggedIn.path("account").path("id").asText(), jwt.getSubject());
        assertEquals("STUDENT", jwt.getClaimAsString("role"));
        assertEquals("STUDENT", loggedIn.path("account").path("role").asText());
        assertEquals(JwtConfig.ISSUER, jwt.getClaimAsString("iss"));
        assertEquals(900, Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt()).toSeconds());
        assertNotNull(jwt.getId());
        assertFalse(jwt.getClaims().containsKey("password"));
        assertFalse(jwt.getClaims().containsKey("passwordHash"));
    }

    @Test
    void jwksEndpointExposesOnlyPublicKeyAndVerifiesIssuedJwt() throws Exception {
        try (var client = HttpClient.newHttpClient()) {
            var request = HttpRequest.newBuilder(uri("/.well-known/jwks.json"))
                    .timeout(Duration.ofSeconds(10)).GET().build();
            var response = client.send(request, HttpResponse.BodyHandlers.ofString());
            assertEquals(200, response.statusCode(), response.body());

            var keys = json(response).path("keys");
            assertTrue(keys.isArray());
            assertEquals(1, keys.size());

            var key = keys.get(0);
            assertEquals("RSA", key.path("kty").asText());
            assertEquals("sig", key.path("use").asText());
            assertEquals("RS256", key.path("alg").asText());
            assertFalse(key.path("kid").asText().isBlank());
            assertFalse(key.path("n").asText().isBlank());
            assertFalse(key.path("e").asText().isBlank());
            for (String privateField : List.of("d", "p", "q", "dp", "dq", "qi")) {
                assertTrue(key.path(privateField).isMissingNode(),
                        "JWKS must never expose private field: " + privateField);
            }

            var registration = post("/register", registration(email(), "LearnSpring123!"));
            assertEquals(201, registration.statusCode(), registration.body());
            var registered = json(registration);
            String accessToken = registered.path("accessToken").asText();

            var remoteDecoder = NimbusJwtDecoder.withJwkSetUri(uri("/.well-known/jwks.json").toString()).build();
            var decoded = remoteDecoder.decode(accessToken);
            assertEquals(registered.path("account").path("id").asText(), decoded.getSubject());
            assertEquals("STUDENT", decoded.getClaimAsString("role"));
            assertEquals(key.path("kid").asText(), decoded.getHeaders().get("kid"));
        }
    }

    @Test
    void refreshRotatesTokenStoresOnlyHashAndRejectsReuse() throws Exception {
        String email = email();
        var registration = post("/register", registration(email, "LearnSpring123!"));
        assertEquals(201, registration.statusCode(), registration.body());
        var registered = json(registration);
        String originalRefreshToken = registered.path("refreshToken").asText();
        Long userId = Long.parseLong(registered.path("account").path("id").asText());

        // Verify Oracle stores only SHA-256 hash, never raw token
        String expectedOriginalHash = sha256Base64Url(originalRefreshToken);
        var storedBefore = refreshTokenRepository.findByUserId(userId);
        assertEquals(1, storedBefore.size());
        assertNotEquals(originalRefreshToken, storedBefore.get(0).getTokenHash());
        assertEquals(expectedOriginalHash, storedBefore.get(0).getTokenHash());
        assertNull(storedBefore.get(0).getRevokedAt());

        // Rotate refresh token
        var refreshedResponse = post("/refresh", Map.of("refreshToken", originalRefreshToken));
        assertEquals(200, refreshedResponse.statusCode(), refreshedResponse.body());
        var refreshed = json(refreshedResponse);
        assertAuthenticationResponse(refreshed);
        String rotatedRefreshToken = refreshed.path("refreshToken").asText();
        assertNotEquals(originalRefreshToken, rotatedRefreshToken);
        assertEquals(registered.path("account"), refreshed.path("account"));
        assertEquals(200, getMe("Bearer " + refreshed.path("accessToken").asText()).statusCode());

        // Verify old token is revoked in Oracle and new hashed token is active
        var oldRow = refreshTokenRepository.findByTokenHash(expectedOriginalHash).orElseThrow();
        var newRow = refreshTokenRepository.findByTokenHash(sha256Base64Url(rotatedRefreshToken)).orElseThrow();
        assertNotNull(oldRow.getRevokedAt());
        assertNull(newRow.getRevokedAt());

        // Reusing old refresh token must fail
        var reused = post("/refresh", Map.of("refreshToken", originalRefreshToken));
        assertEquals(401, reused.statusCode(), reused.body());
        assertEquals("INVALID_REFRESH_TOKEN", json(reused).path("code").asText());
    }

    @Test
    void concurrentRefreshAllowsOnlyOneRotation() throws Exception {
        String email = email();
        var registration = post("/register", registration(email, "LearnSpring123!"));
        assertEquals(201, registration.statusCode(), registration.body());
        String refreshToken = json(registration).path("refreshToken").asText();

        var start = new CountDownLatch(1);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var first = executor.submit(() -> {
                assertTrue(start.await(5, TimeUnit.SECONDS));
                return post("/refresh", Map.of("refreshToken", refreshToken));
            });
            var second = executor.submit(() -> {
                assertTrue(start.await(5, TimeUnit.SECONDS));
                return post("/refresh", Map.of("refreshToken", refreshToken));
            });
            start.countDown();
            var responses = List.of(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS));
            assertEquals(List.of(200, 401), responses.stream().map(HttpResponse::statusCode).sorted().toList());
            var loser = responses.stream().filter(r -> r.statusCode() == 401).findFirst().orElseThrow();
            assertEquals("INVALID_REFRESH_TOKEN", json(loser).path("code").asText());
            var winner = responses.stream().filter(r -> r.statusCode() == 200).findFirst().orElseThrow();
            assertEquals(200, getMe("Bearer " + json(winner).path("accessToken").asText()).statusCode());
        }
    }

    @Test
    void logoutRevokesRefreshTokenAndIsIdempotent() throws Exception {
        String email = email();
        var registration = post("/register", registration(email, "LearnSpring123!"));
        assertEquals(201, registration.statusCode(), registration.body());
        String refreshToken = json(registration).path("refreshToken").asText();

        var firstLogout = post("/logout", Map.of("refreshToken", refreshToken));
        assertEquals(204, firstLogout.statusCode(), firstLogout.body());

        var stored = refreshTokenRepository.findByTokenHash(sha256Base64Url(refreshToken)).orElseThrow();
        assertNotNull(stored.getRevokedAt());

        // Retrying logout or revoking an unknown token must stay idempotent
        assertEquals(204, post("/logout", Map.of("refreshToken", refreshToken)).statusCode());
        assertEquals(204, post("/logout", Map.of("refreshToken", "non-existent-token")).statusCode());

        // Revoked refresh token cannot refresh anymore
        var afterLogout = post("/refresh", Map.of("refreshToken", refreshToken));
        assertEquals(401, afterLogout.statusCode(), afterLogout.body());
        assertEquals("INVALID_REFRESH_TOKEN", json(afterLogout).path("code").asText());
    }

    @Test
    void unknownRefreshTokenIsRejected() throws Exception {
        var response = post("/refresh", Map.of("refreshToken", "unknown-refresh-token"));
        assertEquals(401, response.statusCode(), response.body());
        assertEquals("INVALID_REFRESH_TOKEN", json(response).path("code").asText());
    }

    @Test
    void wrongPasswordAndUnknownEmailHaveTheSameErrorAndNeverCreateAnAccount() throws Exception {
        String email = email();
        assertEquals(201, post("/register", registration(email, "LearnSpring123!")).statusCode());
        String unknown = email();
        var wrong = post("/login", Map.of("email", email, "password", "WrongPassword!"));
        var absent = post("/login", Map.of("email", unknown, "password", "WrongPassword!"));
        assertEquals(401, wrong.statusCode(), wrong.body());
        assertEquals(401, absent.statusCode(), absent.body());
        assertEquals(json(wrong), json(absent));
        assertEquals("INVALID_CREDENTIALS", json(wrong).path("code").asText());
        assertTrue(repository.findByEmail(unknown).isEmpty());
        assertFalse(wrong.body().contains("accessToken"));
    }

    @Test
    void passwordWhitespaceIsPreserved() throws Exception {
        String email = email();
        assertEquals(201, post("/register", registration(email, " Password123! ")).statusCode());
        assertEquals(200, post("/login", Map.of("email", email, "password", " Password123! ")).statusCode());
        assertEquals(401, post("/login", Map.of("email", email, "password", "Password123!")).statusCode());
    }

    @Test
    void validatesLoginFieldsAndMalformedJson() throws Exception {
        for (var body : List.of(Map.of(), Map.of("email", "invalid", "password", "x"),
                Map.of("email", email(), "password", " "),
                Map.of("email", email(), "password", "\u0111".repeat(37)))) {
            var response = post("/login", body);
            assertEquals(400, response.statusCode(), response.body());
            assertEquals("VALIDATION_FAILED", json(response).path("code").asText());
        }
        try (var client = HttpClient.newHttpClient()) {
            var request = HttpRequest.newBuilder(uri("/login"))
                    .timeout(Duration.ofSeconds(10)).header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString("{broken")).build();
            var response = client.send(request, HttpResponse.BodyHandlers.ofString());
            assertEquals(400, response.statusCode(), response.body());
            assertEquals("INVALID_JSON", json(response).path("code").asText());
        }
    }

    @Test
    void missingMalformedAndBasicAuthenticationAreRejected() throws Exception {
        assertUnauthorized(getMe(null));
        assertUnauthorized(getMe("Bearer invalid-token"));
        String basic = Base64.getEncoder().encodeToString("user:password".getBytes(StandardCharsets.UTF_8));
        assertUnauthorized(getMe("Basic " + basic));
    }

    @Test
    void openApiSpecIsPublicAndDocumentsAuthEndpoints() throws Exception {
        try (var client = HttpClient.newHttpClient()) {
            var request = HttpRequest.newBuilder(uri("/v3/api-docs"))
                    .timeout(Duration.ofSeconds(10)).GET().build();
            var response = client.send(request, HttpResponse.BodyHandlers.ofString());
            assertEquals(200, response.statusCode(), response.body());
            assertEquals("/", json(response).path("servers").get(0).path("url").asText());
            assertTrue(response.body().contains("/api/auth/check-email"));
            assertTrue(response.body().contains("/api/auth/register"));
            assertTrue(response.body().contains("/api/auth/login"));
            assertTrue(response.body().contains("/api/auth/refresh"));
            assertTrue(response.body().contains("/api/auth/logout"));
            assertTrue(response.body().contains("/api/auth/me"));
        }
    }

    @Test
    void expiredTokenIsRejectedWithoutWaiting() throws Exception {
        var now = clock.instant();
        String token = sign(JwtClaimsSet.builder().issuer(JwtConfig.ISSUER).subject("1")
                .issuedAt(now.minusSeconds(1800)).expiresAt(now.minusSeconds(1)).build());
        assertUnauthorized(getMe("Bearer " + token));
    }

    @Test
    void wrongIssuerAndFutureNotBeforeAreRejected() throws Exception {
        var now = clock.instant();
        String issuerToken = sign(JwtClaimsSet.builder().issuer("another-issuer").subject("1")
                .issuedAt(now).expiresAt(now.plusSeconds(900)).build());
        assertUnauthorized(getMe("Bearer " + issuerToken));
        String futureToken = sign(JwtClaimsSet.builder().issuer(JwtConfig.ISSUER).subject("1")
                .issuedAt(now).notBefore(now.plusSeconds(300)).expiresAt(now.plusSeconds(900)).build());
        assertUnauthorized(getMe("Bearer " + futureToken));
    }

    @Test
    void tamperedSignatureIsRejected() throws Exception {
        var registration = post("/register", registration(email(), "LearnSpring123!"));
        assertEquals(201, registration.statusCode(), registration.body());
        String[] parts = json(registration).path("accessToken").asText().split("\\.");
        char replacement = parts[2].charAt(0) == 'A' ? 'B' : 'A';
        parts[2] = replacement + parts[2].substring(1);
        assertUnauthorized(getMe("Bearer " + String.join(".", parts)));
    }

    @Test
    void tokenMustReferToAnExistingAccount() throws Exception {
        var now = clock.instant();
        for (String subject : List.of("999999999999", "invalid-id", UUID.randomUUID().toString())) {
            String token = sign(JwtClaimsSet.builder().issuer(JwtConfig.ISSUER).subject(subject)
                    .issuedAt(now).expiresAt(now.plusSeconds(900)).build());
            var response = getMe("Bearer " + token);
            assertEquals(401, response.statusCode(), response.body());
            assertEquals("INVALID_CREDENTIALS", json(response).path("code").asText());
        }
        String tokenWithoutSubject = sign(JwtClaimsSet.builder().issuer(JwtConfig.ISSUER)
                .issuedAt(now).expiresAt(now.plusSeconds(900)).build());
        assertEquals(401, getMe("Bearer " + tokenWithoutSubject).statusCode());
    }

    @Test
    void concurrentRegistrationAfterEmailCheckCreatesOnlyOneAccount() throws Exception {
        String email = email();
        assertEquals("REGISTER", json(post("/check-email", Map.of("email", email))).path("nextStep").asText());
        var start = new CountDownLatch(1);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var first = executor.submit(() -> {
                assertTrue(start.await(5, TimeUnit.SECONDS));
                return post("/register", registration(email, "FirstPassword!"));
            });
            var second = executor.submit(() -> {
                assertTrue(start.await(5, TimeUnit.SECONDS));
                return post("/register", registration(email, "SecondPassword!"));
            });
            start.countDown();
            var responses = List.of(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS));
            assertEquals(List.of(201, 409), responses.stream().map(HttpResponse::statusCode).sorted().toList());
            var conflict = responses.stream().filter(response -> response.statusCode() == 409).findFirst().orElseThrow();
            assertEquals("EMAIL_ALREADY_EXISTS", json(conflict).path("code").asText());
            assertFalse(conflict.body().contains("accessToken"));
            var winner = responses.stream().filter(response -> response.statusCode() == 201).findFirst().orElseThrow();
            assertEquals(200, getMe("Bearer " + json(winner).path("accessToken").asText()).statusCode());
        }
    }

    @Test
    void seededAdminAccountCanLoginWithAdminRoleClaim() throws Exception {
        var login = post("/login", Map.of("email", "admin@coursehub.vn", "password", "Admin@123456"));
        assertEquals(200, login.statusCode(), login.body());
        var body = json(login);
        assertEquals("100000", body.path("account").path("id").asText());
        assertEquals("ADMIN", body.path("account").path("role").asText());
        var jwt = jwtDecoder.decode(body.path("accessToken").asText());
        assertEquals("ADMIN", jwt.getClaimAsString("role"));
        assertEquals("100000", jwt.getSubject());
    }

    @Test
    void rpcListenerReturnsUserSnapshotAndPromotesStudentToTeacher() throws Exception {
        String email = email();
        var reg = post("/register", registration(email, "LearnSpring123!"));
        assertEquals(201, reg.statusCode(), reg.body());
        var regJson = json(reg);
        Long userId = Long.parseLong(regJson.path("account").path("id").asText());
        String refreshToken = regJson.path("refreshToken").asText();

        Message reqMsg = MessageBuilder.withBody(
                jsonMapper.writeValueAsString(new AuthUserRpcRequest(userId)).getBytes(StandardCharsets.UTF_8)).build();

        Message snapshotReplyMsg = authRpcListener.handleGetUser(reqMsg);
        AuthUserSnapshotReply snapshot = jsonMapper.readValue(
                new String(snapshotReplyMsg.getBody(), StandardCharsets.UTF_8), AuthUserSnapshotReply.class);
        assertTrue(snapshot.found());
        assertEquals(userId, snapshot.userId());
        assertEquals(email, snapshot.email());
        assertEquals("STUDENT", snapshot.role());

        Message promoteReplyMsg = authRpcListener.handlePromoteTeacher(reqMsg);
        PromoteTeacherReply promoted = jsonMapper.readValue(
                new String(promoteReplyMsg.getBody(), StandardCharsets.UTF_8), PromoteTeacherReply.class);
        assertEquals(PromoteTeacherReply.OUTCOME_PROMOTED, promoted.outcome());
        assertEquals("TEACHER", promoted.role());

        // Second promotion is idempotently rejected as ALREADY_TEACHER
        Message secondPromoteMsg = authRpcListener.handlePromoteTeacher(reqMsg);
        PromoteTeacherReply already = jsonMapper.readValue(
                new String(secondPromoteMsg.getBody(), StandardCharsets.UTF_8), PromoteTeacherReply.class);
        assertEquals(PromoteTeacherReply.OUTCOME_ALREADY_TEACHER, already.outcome());

        // Subsequent refresh issues a new JWT reflecting the updated TEACHER role
        var refreshed = post("/refresh", Map.of("refreshToken", refreshToken));
        assertEquals(200, refreshed.statusCode(), refreshed.body());
        assertEquals("TEACHER", json(refreshed).path("account").path("role").asText());
        assertEquals("TEACHER", jwtDecoder.decode(json(refreshed).path("accessToken").asText()).getClaimAsString("role"));

        // Unknown userId returns USER_NOT_FOUND
        Message unknownReq = MessageBuilder.withBody(
                jsonMapper.writeValueAsString(new AuthUserRpcRequest(999_999_999L)).getBytes(StandardCharsets.UTF_8))
                .build();
        PromoteTeacherReply notFound = jsonMapper.readValue(
                new String(authRpcListener.handlePromoteTeacher(unknownReq).getBody(), StandardCharsets.UTF_8),
                PromoteTeacherReply.class);
        assertEquals(PromoteTeacherReply.OUTCOME_USER_NOT_FOUND, notFound.outcome());
    }

    private void assertAuthenticationResponse(JsonNode response) {
        assertFalse(response.path("accessToken").asText().isBlank());
        assertFalse(response.path("refreshToken").asText().isBlank());
        assertEquals("Bearer", response.path("tokenType").asText());
        assertEquals(900, response.path("expiresIn").asLong());
        assertEquals(604800, response.path("refreshTokenExpiresIn").asLong());
        assertEquals(5, response.path("account").size());
        assertFalse(response.path("account").path("role").asText().isBlank());
        assertFalse(response.toString().contains("password"));
    }

    private void assertUnauthorized(HttpResponse<String> response) {
        assertEquals(401, response.statusCode(), response.body());
        assertEquals("UNAUTHORIZED", json(response).path("code").asText());
        assertEquals("Bearer", response.headers().firstValue("www-authenticate").orElseThrow());
        assertTrue(response.headers().firstValue("content-type").orElseThrow().startsWith("application/json"));
        assertFalse(response.body().contains("accessToken"));
    }

    private String sign(JwtClaimsSet claims) {
        return jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(SignatureAlgorithm.RS256).build(), claims)).getTokenValue();
    }

    private String sha256Base64Url(String raw) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
    }

    private HttpResponse<String> post(String path, Map<?, ?> body) throws Exception {
        try (var client = HttpClient.newHttpClient()) {
            var request = HttpRequest.newBuilder(uri(path)).timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(jsonMapper.writeValueAsString(body))).build();
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }

    private HttpResponse<String> getMe(String authorization) throws Exception {
        try (var client = HttpClient.newHttpClient()) {
            var request = HttpRequest.newBuilder(uri("/me")).timeout(Duration.ofSeconds(10)).GET();
            if (authorization != null) {
                request.header("Authorization", authorization);
            }
            return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        }
    }

    private JsonNode json(HttpResponse<String> response) {
        return jsonMapper.readTree(response.body());
    }

    private Map<String, String> registration(String email, String password) {
        return Map.of("email", email, "firstName", " An ", "lastName", " Nguy\u1ec5n ", "password", password);
    }

    private String email() {
        String generated = UUID.randomUUID() + "@example.com";
        createdEmails.add(generated);
        return generated;
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + environment.getRequiredProperty("local.server.port") + "/api/auth" + path);
    }
}