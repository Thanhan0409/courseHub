package com.coursehub.users;

import com.coursehub.users.exception.AuthServiceUnavailableException;
import com.coursehub.users.messaging.AuthRpcClient;
import com.coursehub.users.messaging.AuthUserSnapshotReply;
import com.coursehub.users.messaging.PromoteTeacherReply;
import com.coursehub.users.messaging.UserRegisteredEvent;
import com.coursehub.users.messaging.UserRegisteredEventListener;
import com.coursehub.users.model.TeacherRegistration;
import com.coursehub.users.model.UserProfile;
import com.coursehub.users.repository.TeacherRegistrationRepository;
import com.coursehub.users.repository.UserProfileRepository;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.rabbitmq.listener.simple.auto-startup=false")
@Import(TeacherRegistrationTests.TestJwtConfig.class)
class TeacherRegistrationTests {

    private final Set<Long> createdUserIds = ConcurrentHashMap.newKeySet();

    @Autowired
    private Environment environment;
    @Autowired
    private JsonMapper jsonMapper;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private UserProfileRepository userProfileRepository;
    @Autowired
    private TeacherRegistrationRepository registrationRepository;
    @Autowired
    private UserRegisteredEventListener userRegisteredEventListener;
    @Autowired
    private JwtEncoder jwtEncoder;
    @Autowired
    private Clock clock;

    @MockitoBean
    private AuthRpcClient authRpcClient;

    @TestConfiguration
    static class TestJwtConfig {

        @Bean
        KeyPair testKeyPair() throws NoSuchAlgorithmException {
            var generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        }

        @Bean
        JwtEncoder testJwtEncoder(KeyPair testKeyPair) {
            var key = new RSAKey.Builder((RSAPublicKey) testKeyPair.getPublic())
                    .privateKey((RSAPrivateKey) testKeyPair.getPrivate())
                    .keyID("test-kid")
                    .build();
            return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(key)));
        }

        @Bean
        @Primary
        JwtDecoder testJwtDecoder(KeyPair testKeyPair) {
            return NimbusJwtDecoder.withPublicKey((RSAPublicKey) testKeyPair.getPublic()).build();
        }
    }

    @AfterEach
    void cleanUpTestUsers() {
        for (Long userId : createdUserIds) {
            jdbcTemplate.update("DELETE FROM USER_PROFILE WHERE USER_ID = ?", userId);
        }
        createdUserIds.clear();
    }

    @Test
    void rejectsUnauthenticatedRequests() throws Exception {
        var response = get("/me", null);
        assertEquals(401, response.statusCode(), response.body());
        assertEquals("UNAUTHORIZED", json(response).path("code").asText());
    }

    @Test
    void seededAdminProfileExistsInUsersSchema() throws Exception {
        var res = get("/me", bearerToken(100000L, "ADMIN"));
        assertEquals(200, res.statusCode(), res.body());
        var body = json(res);
        assertEquals("100000", body.path("id").asText());
        assertEquals("admin@coursehub.vn", body.path("email").asText());
        assertEquals("ADMIN", body.path("role").asText());
    }

    @Test
    void studentCanRegisterAsTeacherForFreeViaRabbitRpcAndCannotRegisterTwice() throws Exception {
        Long userId = insertTestUser("STUDENT", "ACTIVE");
        String token = bearerToken(userId, "STUDENT");
        when(authRpcClient.promoteToTeacher(userId))
                .thenReturn(new PromoteTeacherReply(PromoteTeacherReply.OUTCOME_PROMOTED, "TEACHER"));

        // 1. Check 0 VND config & eligible = true
        var configRes = get("/me/teacher-registration/config", token);
        assertEquals(200, configRes.statusCode(), configRes.body());
        assertEquals(0L, json(configRes).path("feeAmount").asLong());
        assertFalse(json(configRes).path("paymentRequired").asBoolean());
        assertTrue(json(configRes).path("eligible").asBoolean());

        // 2. Register as teacher
        var registerRes = post("/me/teacher-registration", token, Map.of(
                "expertise", "  Lập trình Java & Spring Boot  ",
                "motivation", "  Chia sẻ kinh nghiệm xây dựng backend thực tế.  "));
        assertEquals(201, registerRes.statusCode(), registerRes.body());
        var body = json(registerRes);
        assertEquals("COMPLETED", body.path("status").asText());
        assertEquals("FREE_WAIVED", body.path("paymentStatus").asText());
        assertEquals(0L, body.path("feeAmount").asLong());
        assertEquals("TEACHER", body.path("newRole").asText());
        assertEquals("Lập trình Java & Spring Boot", body.path("expertise").asText());

        verify(authRpcClient).promoteToTeacher(userId);

        // 3. Verify CH_USERS schema updated USER_PROFILE & stored TEACHER_REGISTRATION
        UserProfile updated = userProfileRepository.findById(userId).orElseThrow();
        assertEquals(UserProfile.Role.TEACHER, updated.getRole());
        assertNotNull(updated.getUpdatedAt());

        List<TeacherRegistration> history = registrationRepository.findByUserIdOrderByCreatedAtDesc(userId);
        assertEquals(1, history.size());
        assertEquals(TeacherRegistration.PaymentStatus.FREE_WAIVED, history.get(0).getPaymentStatus());
        assertEquals(TeacherRegistration.Status.COMPLETED, history.get(0).getStatus());

        // 4. Duplicate registration rejected with 409 ALREADY_A_TEACHER
        var duplicateRes = post("/me/teacher-registration", token, Map.of(
                "expertise", "Toán học",
                "motivation", "Thử đăng ký lần 2"));
        assertEquals(409, duplicateRes.statusCode(), duplicateRes.body());
        assertEquals("ALREADY_A_TEACHER", json(duplicateRes).path("code").asText());
    }

    @Test
    void consumesUserRegisteredEventIdempotentlyAndSupportsLazyRpcBackfill() throws Exception {
        // 1. Async event delivery creates USER_PROFILE idempotently
        Long eventUserId = nextSyntheticUserId();
        String eventEmail = "event-" + UUID.randomUUID() + "@example.com";
        var event = new UserRegisteredEvent(
                eventUserId, eventEmail, "Minh", "Trần", "STUDENT", "ACTIVE", clock.instant());
        Message message = MessageBuilder.withBody(
                jsonMapper.writeValueAsString(event).getBytes(StandardCharsets.UTF_8)).build();

        userRegisteredEventListener.onUserRegistered(message);
        userRegisteredEventListener.onUserRegistered(message); // idempotent replay

        UserProfile synced = userProfileRepository.findById(eventUserId).orElseThrow();
        assertEquals(eventEmail, synced.getEmail());
        assertEquals("Minh", synced.getFirstName());
        assertEquals(UserProfile.Role.STUDENT, synced.getRole());

        // 2. Lazy RPC backfill when USER_PROFILE does not exist yet in CH_USERS
        Long rpcUserId = nextSyntheticUserId();
        String rpcEmail = "rpc-" + UUID.randomUUID() + "@example.com";
        when(authRpcClient.fetchUserSnapshot(rpcUserId)).thenReturn(Optional.of(
                new AuthUserSnapshotReply(true, rpcUserId, rpcEmail, "Lan", "Lê", "STUDENT", "ACTIVE", clock.instant())));

        var meRes = get("/me", bearerToken(rpcUserId, "STUDENT"));
        assertEquals(200, meRes.statusCode(), meRes.body());
        assertEquals(rpcEmail, json(meRes).path("email").asText());
        assertTrue(userProfileRepository.findById(rpcUserId).isPresent());
    }

    @Test
    void rollsBackWhenAuthRpcIsUnavailable() throws Exception {
        Long userId = insertTestUser("STUDENT", "ACTIVE");
        when(authRpcClient.promoteToTeacher(userId))
                .thenThrow(new AuthServiceUnavailableException("Broker down"));

        var res = post("/me/teacher-registration", bearerToken(userId, "STUDENT"), Map.of(
                "expertise", "Vật lý",
                "motivation", "Dạy ôn thi đại học"));
        assertEquals(503, res.statusCode(), res.body());
        assertEquals("AUTH_SERVICE_UNAVAILABLE", json(res).path("code").asText());
        assertEquals(UserProfile.Role.STUDENT, userProfileRepository.findById(userId).orElseThrow().getRole());
        assertTrue(registrationRepository.findByUserIdOrderByCreatedAtDesc(userId).isEmpty());
    }

    @Test
    void validatesBlankFields() throws Exception {
        Long userId = insertTestUser("STUDENT", "ACTIVE");
        var res = post("/me/teacher-registration", bearerToken(userId, "STUDENT"), Map.of(
                "expertise", "   ",
                "motivation", ""));
        assertEquals(400, res.statusCode(), res.body());
        assertEquals("VALIDATION_FAILED", json(res).path("code").asText());
    }

    @Test
    void rejectsBannedUser() throws Exception {
        Long userId = insertTestUser("STUDENT", "BANNED");
        var res = post("/me/teacher-registration", bearerToken(userId, "STUDENT"), Map.of(
                "expertise", "Toán học",
                "motivation", "Muốn dạy toán"));
        assertEquals(403, res.statusCode(), res.body());
        assertEquals("ACCOUNT_BANNED", json(res).path("code").asText());
    }

    private Long insertTestUser(String role, String status) {
        Long userId = nextSyntheticUserId();
        String email = "test-" + UUID.randomUUID() + "@example.com";
        jdbcTemplate.update(
                "INSERT INTO USER_PROFILE (USER_ID, EMAIL, FIRST_NAME, LAST_NAME, ROLE, STATUS) "
                        + "VALUES (?, ?, 'Test', 'User', ?, ?)",
                userId, email, role, status);
        return userId;
    }

    private Long nextSyntheticUserId() {
        Long userId = ThreadLocalRandom.current().nextLong(200_000L, 900_000_000L);
        createdUserIds.add(userId);
        return userId;
    }

    private String bearerToken(Long userId, String role) {
        var now = clock.instant();
        var claims = JwtClaimsSet.builder()
                .issuer("coursehub-auth")
                .subject(userId.toString())
                .claim("role", role)
                .issuedAt(now)
                .expiresAt(now.plusSeconds(900))
                .build();
        return "Bearer " + jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(SignatureAlgorithm.RS256).build(), claims)).getTokenValue();
    }

    private HttpResponse<String> get(String path, String authorization) throws Exception {
        try (var client = HttpClient.newHttpClient()) {
            var request = HttpRequest.newBuilder(uri(path)).timeout(Duration.ofSeconds(10)).GET();
            if (authorization != null) {
                request.header("Authorization", authorization);
            }
            return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        }
    }

    private HttpResponse<String> post(String path, String authorization, Map<?, ?> body) throws Exception {
        try (var client = HttpClient.newHttpClient()) {
            var request = HttpRequest.newBuilder(uri(path))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json")
                    .header("Authorization", authorization)
                    .POST(HttpRequest.BodyPublishers.ofString(jsonMapper.writeValueAsString(body)))
                    .build();
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }

    private JsonNode json(HttpResponse<String> response) {
        return jsonMapper.readTree(response.body());
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + environment.getRequiredProperty("local.server.port")
                + "/api/users" + path);
    }
}
