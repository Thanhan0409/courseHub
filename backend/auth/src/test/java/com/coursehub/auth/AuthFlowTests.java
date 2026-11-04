package com.coursehub.auth;

import com.coursehub.auth.config.JwtConfig;
import com.coursehub.auth.repository.AccountRepository;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AuthFlowTests {

    @Autowired
    private Environment environment;
    @Autowired
    private JsonMapper jsonMapper;
    @Autowired
    private AccountRepository repository;
    @Autowired
    private JwtDecoder jwtDecoder;
    @Autowired
    private JwtEncoder jwtEncoder;
    @Autowired
    private Clock clock;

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

        var jwt = jwtDecoder.decode(loginToken);
        assertEquals(loggedIn.path("account").path("id").asText(), jwt.getSubject());
        assertEquals(JwtConfig.ISSUER, jwt.getClaimAsString("iss"));
        assertEquals(900, Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt()).toSeconds());
        assertNotNull(jwt.getId());
        assertFalse(jwt.getClaims().containsKey("password"));
        assertFalse(jwt.getClaims().containsKey("passwordHash"));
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
        String basic = Base64.getEncoder().encodeToString("user:password".getBytes(java.nio.charset.StandardCharsets.UTF_8));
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
            assertTrue(response.body().contains("/api/auth/me"));
        }
    }

    @Test
    void expiredTokenIsRejectedWithoutWaiting() throws Exception {
        var now = clock.instant();
        String token = sign(JwtClaimsSet.builder().issuer(JwtConfig.ISSUER).subject(UUID.randomUUID().toString())
                .issuedAt(now.minusSeconds(1800)).expiresAt(now.minusSeconds(1)).build());
        assertUnauthorized(getMe("Bearer " + token));
    }

    @Test
    void wrongIssuerAndFutureNotBeforeAreRejected() throws Exception {
        var now = clock.instant();
        String issuerToken = sign(JwtClaimsSet.builder().issuer("another-issuer").subject(UUID.randomUUID().toString())
                .issuedAt(now).expiresAt(now.plusSeconds(900)).build());
        assertUnauthorized(getMe("Bearer " + issuerToken));
        String futureToken = sign(JwtClaimsSet.builder().issuer(JwtConfig.ISSUER).subject(UUID.randomUUID().toString())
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
        for (String subject : List.of(UUID.randomUUID().toString(), "invalid-id")) {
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

    private void assertAuthenticationResponse(JsonNode response) {
        assertFalse(response.path("accessToken").asText().isBlank());
        assertEquals("Bearer", response.path("tokenType").asText());
        assertEquals(900, response.path("expiresIn").asLong());
        assertEquals(4, response.path("account").size());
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
        return UUID.randomUUID() + "@example.com";
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + environment.getRequiredProperty("local.server.port") + "/api/auth" + path);
    }
}
