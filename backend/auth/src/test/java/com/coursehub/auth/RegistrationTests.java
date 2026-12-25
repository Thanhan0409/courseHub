package com.coursehub.auth;

import com.coursehub.auth.messaging.AuthEventPublisher;
import com.coursehub.auth.model.UserAccount;
import com.coursehub.auth.repository.AccountRepository;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.rabbitmq.listener.simple.auto-startup=false")
class RegistrationTests {

    private final Set<String> createdEmails = ConcurrentHashMap.newKeySet();

    @Autowired
    private Environment environment;

    @Autowired
    private AccountRepository repository;

    @Autowired
    private PasswordEncoder passwordEncoder;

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
    void registersWithoutAuthenticationOrCsrfAndStoresOnlyPasswordHash() throws Exception {
        String email = email();
        var response = register("{\"email\":\"  " + email.toUpperCase(java.util.Locale.ROOT)
                + "  \",\"firstName\":\"  An  \",\"lastName\":\"  Nguyen  \",\"password\":\"LearnSpring123!\"}");

        assertEquals(201, response.statusCode(), response.body());
        AccountAssertions.verify(repository, passwordEncoder, email, response.body());
        var account = repository.findByEmail(email).orElseThrow();
        assertEquals("An", account.getFirstName());
        assertEquals("Nguyen", account.getLastName());
        assertEquals(UserAccount.Role.STUDENT, account.getRole());
        assertEquals(UserAccount.Status.ACTIVE, account.getStatus());
    }

    @Test
    void rejectsDuplicateEmailAfterNormalization() throws Exception {
        String email = email();
        assertEquals(201, register(body(email, "LearnSpring123!")).statusCode());
        var original = repository.findByEmail(email).orElseThrow();

        var response = register(body(" " + email.toUpperCase(java.util.Locale.ROOT) + " ", "Different123!"));

        assertEquals(409, response.statusCode(), response.body());
        assertTrue(response.body().contains("EMAIL_ALREADY_EXISTS"));
        var reloaded = repository.findByEmail(email).orElseThrow();
        assertEquals(original.getId(), reloaded.getId());
        assertEquals(original.getPasswordHash(), reloaded.getPasswordHash());
    }

    @Test
    void rejectsInvalidEmailAndShortPassword() throws Exception {
        var response = register(body("not-an-email", "short"));
        assertEquals(400, response.statusCode(), response.body());
        assertTrue(response.body().contains("VALIDATION_FAILED"));
        assertTrue(response.body().contains("\"email\""));
        assertTrue(response.body().contains("\"password\""));
        assertTrue(repository.findByEmail("not-an-email").isEmpty());
    }

    @Test
    void rejectsMissingAndBlankFields() throws Exception {
        assertEquals(400, register("{}").statusCode());
        assertEquals(400, register(body("   ", "        ")).statusCode());
    }

    @Test
    void rejectsPasswordExceedingBcryptByteLimit() throws Exception {
        String email = email();
        var response = register(body(email, "đ".repeat(37)));
        assertEquals(400, response.statusCode(), response.body());
        assertTrue(response.body().contains("\"password\""));
        assertTrue(repository.findByEmail(email).isEmpty());
    }

    @Test
    void acceptsPasswordAtBcryptByteLimit() throws Exception {
        String email = email();
        String password = "Đ!".repeat(24);
        var response = register(body(email, password));
        assertEquals(201, response.statusCode(), response.body());
        assertTrue(passwordEncoder.matches(password, repository.findByEmail(email).orElseThrow().getPasswordHash()));
    }

    @Test
    void rejectsMalformedJson() throws Exception {
        var response = register("{broken");
        assertEquals(400, response.statusCode(), response.body());
        assertTrue(response.body().contains("INVALID_JSON"));
    }

    @Test
    void checksEmailWithoutCreatingAnAccountAndFindsExistingEmail() throws Exception {
        String email = email();
        String request = "{\"email\":\" " + email.toUpperCase(java.util.Locale.ROOT) + " \"}";
        var before = post("/api/auth/check-email", request);
        assertEquals(200, before.statusCode(), before.body());
        assertTrue(before.body().contains("REGISTER"));
        assertTrue(before.body().contains(email));
        assertTrue(repository.findByEmail(email).isEmpty());

        assertEquals(201, register(body(email, "LearnSpring123!")).statusCode());
        var after = post("/api/auth/check-email", request);
        assertEquals(200, after.statusCode(), after.body());
        assertTrue(after.body().contains("LOGIN"));
        assertFalse(after.body().contains("password"));
    }

    @Test
    void validatesCheckEmailAndNames() throws Exception {
        assertEquals(400, post("/api/auth/check-email", "{}").statusCode());
        assertEquals(400, post("/api/auth/check-email", "{\"email\":\"invalid\"}").statusCode());
        assertEquals(400, post("/api/auth/check-email", "{broken").statusCode());
        String email = email();
        String valid = body(email, "LearnSpring123!");
        assertEquals(400, register(valid.replace("\"An\"", "\"   \"")).statusCode());
        assertEquals(400, register(valid.replace("\"Nguyen\"", "\"" + "a".repeat(101) + "\"")).statusCode());
        assertEquals(400, register("{\"email\":\"" + email + "\",\"password\":\"LearnSpring123!\"}").statusCode());
        assertTrue(repository.findByEmail(email).isEmpty());
    }

    @Test
    void keepsOtherEndpointsProtected() throws Exception {
        try (var client = HttpClient.newHttpClient()) {
            var request = HttpRequest.newBuilder(uri("/actuator/health"))
                    .timeout(Duration.ofSeconds(10)).GET().build();
            assertEquals(401, client.send(request, HttpResponse.BodyHandlers.ofString()).statusCode());
        }
    }

    private String email() {
        String generated = UUID.randomUUID() + "@example.com";
        createdEmails.add(generated);
        return generated;
    }

    private HttpResponse<String> register(String json) throws Exception {
        return post("/api/auth/register", json);
    }

    private HttpResponse<String> post(String path, String json) throws Exception {
        try (var client = HttpClient.newHttpClient()) {
            var request = HttpRequest.newBuilder(uri(path))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json)).build();
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + environment.getRequiredProperty("local.server.port") + path);
    }

    private String body(String email, String password) {
        return "{\"email\":\"" + email + "\",\"firstName\":\"An\",\"lastName\":\"Nguyen\",\"password\":\""
                + password + "\"}";
    }

    private static class AccountAssertions {
        static void verify(AccountRepository repository, PasswordEncoder encoder, String email, String response) {
            var account = repository.findByEmail(email).orElseThrow();
            assertTrue(response.contains(account.getId().toString()));
            assertTrue(response.contains(email));
            assertFalse(response.contains("password"));
            assertFalse(response.contains("LearnSpring123!"));
            assertFalse(response.contains(account.getPasswordHash()));
            assertNotEquals("LearnSpring123!", account.getPasswordHash());
            assertTrue(encoder.matches("LearnSpring123!", account.getPasswordHash()));
        }
    }
}