package com.coursehub.courses;

import com.coursehub.courses.repository.CategoryRepository;
import com.coursehub.courses.repository.CourseReviewRepository;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TeacherCourseTests.TestJwtConfig.class)
class TeacherCourseTests {

    private final Set<Long> createdUserIds = ConcurrentHashMap.newKeySet();

    @Autowired
    private Environment environment;
    @Autowired
    private JsonMapper jsonMapper;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private CategoryRepository categoryRepository;
    @Autowired
    private CourseReviewRepository courseReviewRepository;
    @Autowired
    private JwtEncoder jwtEncoder;
    @Autowired
    private Clock clock;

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
                    .keyID("courses-test-kid")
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
    void cleanUpTestData() {
        for (Long userId : createdUserIds) {
            List<Long> courseIds = jdbcTemplate.queryForList(
                    "SELECT COURSE_ID FROM COURSE WHERE TEACHER_ID = ?", Long.class, userId);
            for (Long courseId : courseIds) {
                jdbcTemplate.update(
                        "DELETE FROM LESSON_RESOURCE WHERE LESSON_ID IN ("
                                + "SELECT l.LESSON_ID FROM LESSON l JOIN CHAPTER c ON l.CHAPTER_ID = c.CHAPTER_ID WHERE c.COURSE_ID = ?)",
                        courseId);
                jdbcTemplate.update(
                        "DELETE FROM LESSON WHERE CHAPTER_ID IN (SELECT CHAPTER_ID FROM CHAPTER WHERE COURSE_ID = ?)",
                        courseId);
                jdbcTemplate.update("DELETE FROM CHAPTER WHERE COURSE_ID = ?", courseId);
                jdbcTemplate.update("DELETE FROM COURSE_CATEGORY WHERE COURSE_ID = ?", courseId);
                jdbcTemplate.update("DELETE FROM COURSE_REVIEW WHERE COURSE_ID = ?", courseId);
                jdbcTemplate.update("DELETE FROM COURSE_THUMBNAIL WHERE COURSE_ID = ?", courseId);
                jdbcTemplate.update("DELETE FROM COURSE WHERE COURSE_ID = ?", courseId);
            }
            jdbcTemplate.update("DELETE FROM USER_ACCOUNT WHERE USER_ID = ?", userId);
        }
        createdUserIds.clear();
    }

    @Test
    void categoriesEndpointIsPublicAndReturnsSeededCategories() throws Exception {
        var response = send("GET", "/categories", null, null);
        assertEquals(200, response.statusCode(), response.body());
        var categories = json(response);
        assertTrue(categories.isArray());
        assertTrue(categories.size() >= 18, "Expected at least 18 seeded categories, got: " + categories.size());
        assertTrue(response.body().contains("Toán học"));
        assertTrue(response.body().contains("Lập trình & Phát triển phần mềm"));
    }

    @Test
    void blocksUnauthenticatedAndStudentAccessToTeacherEndpoints() throws Exception {
        var unauth = send("GET", "/teacher", null, null);
        assertEquals(401, unauth.statusCode(), unauth.body());
        assertEquals("UNAUTHORIZED", json(unauth).path("code").asText());

        Long studentId = insertTestUser("STUDENT");
        var forbidden = send("GET", "/teacher", bearerToken(studentId, "STUDENT"), null);
        assertEquals(403, forbidden.statusCode(), forbidden.body());
        assertEquals("FORBIDDEN", json(forbidden).path("code").asText());
    }

    @Test
    void teacherCrudSearchFilterSortPaginationAndOwnershipIsolation() throws Exception {
        Long teacherA = insertTestUser("TEACHER");
        Long teacherB = insertTestUser("TEACHER");
        String tokenA = bearerToken(teacherA, "TEACHER");
        String tokenB = bearerToken(teacherB, "TEACHER");

        var categories = categoryRepository.findAllByOrderByIdAsc();
        assertTrue(categories.size() >= 3);
        Long cat1 = categories.get(0).getId();
        Long cat2 = categories.get(1).getId();
        Long cat3 = categories.get(2).getId();

        // 1. Tạo khóa học 1 (có trùng categoryId để test khử trùng + có thumbnail)
        var create1 = send("POST", "/teacher", tokenA, Map.of(
                "courseName", "  Spring Boot Từ Cơ Bản Đến Thực Chiến  ",
                "description", "Xây dựng hệ thống microservices với Spring Boot 4 và Oracle.",
                "price", 499000,
                "categoryIds", List.of(cat1, cat2, cat1),
                "thumbnail", Map.of(
                        "provider", "EXTERNAL",
                        "sourceUrl", "https://cdn.coursehub.vn/thumbs/spring-boot.png",
                        "fileFormat", "png",
                        "fileSizeBytes", 120000)));
        assertEquals(201, create1.statusCode(), create1.body());
        var course1 = json(create1);
        long course1Id = course1.path("id").asLong();
        assertEquals("DRAFT", course1.path("status").asText());
        assertEquals("Spring Boot Từ Cơ Bản Đến Thực Chiến", course1.path("courseName").asText());
        assertEquals(2, course1.path("categories").size());
        assertEquals("EXTERNAL", course1.path("thumbnail").path("provider").asText());

        // 2. Tạo khóa học 2 (miễn phí, không thumbnail)
        var create2 = send("POST", "/teacher", tokenA, coursePayload(
                "Đại Số Lớp 12 Toàn Tập", "Ôn thi THPT Quốc gia", 0L, List.of(cat1), null));
        assertEquals(201, create2.statusCode(), create2.body());
        long course2Id = json(create2).path("id").asLong();

        // 3. Danh sách + lọc + tìm kiếm + sắp xếp + phân trang + summary
        var listAll = send("GET", "/teacher?sort=name_asc&page=0&size=10", tokenA, null);
        assertEquals(200, listAll.statusCode(), listAll.body());
        var pageBody = json(listAll);
        assertEquals(2, pageBody.path("items").size());
        assertEquals(2, pageBody.path("summary").path("total").asLong());
        assertEquals(2, pageBody.path("summary").path("draft").asLong());

        var search = send("GET", "/teacher?q=spring&status=DRAFT", tokenA, null);
        assertEquals(200, search.statusCode(), search.body());
        assertEquals(1, json(search).path("items").size());
        assertEquals(course1Id, json(search).path("items").get(0).path("id").asLong());

        // 4. Cập nhật khóa học 1 (thay danh mục có giao nhau cat2 để test flush() + xóa thumbnail)
        var updated = send("PUT", "/teacher/" + course1Id, tokenA, coursePayload(
                "Spring Boot Microservices Pro",
                "Mô tả mới chi tiết hơn.",
                599000L,
                List.of(cat2, cat3),
                null));
        assertEquals(200, updated.statusCode(), updated.body());
        var updatedBody = json(updated);
        assertEquals("Spring Boot Microservices Pro", updatedBody.path("courseName").asText());
        assertEquals(599000L, updatedBody.path("price").asLong());
        assertEquals(2, updatedBody.path("categories").size());
        assertTrue(updatedBody.path("thumbnail").isNull());

        // 5. Chống IDOR: Giáo viên B không thể xem / sửa / xóa / gửi duyệt khóa học của Giáo viên A
        assertEquals(404, send("GET", "/teacher/" + course1Id, tokenB, null).statusCode());
        assertEquals(404, send("PUT", "/teacher/" + course1Id, tokenB, coursePayload(
                "Hacked", "Hacked", 0L, List.of(cat1), null)).statusCode());
        assertEquals(404, send("DELETE", "/teacher/" + course1Id, tokenB, null).statusCode());
        assertEquals(404, send("POST", "/teacher/" + course1Id + "/submit", tokenB, null).statusCode());

        // 6. Xóa khóa học DRAFT 2 thành công
        var deleted = send("DELETE", "/teacher/" + course2Id, tokenA, null);
        assertEquals(204, deleted.statusCode(), deleted.body());
        assertEquals(404, send("GET", "/teacher/" + course2Id, tokenA, null).statusCode());
    }

    @Test
    void validatesCourseInputAndRejectsUnknownCategory() throws Exception {
        Long teacherId = insertTestUser("TEACHER");
        String token = bearerToken(teacherId, "TEACHER");

        var invalidFields = send("POST", "/teacher", token, Map.of(
                "courseName", "   ",
                "price", -100,
                "categoryIds", List.of()));
        assertEquals(400, invalidFields.statusCode(), invalidFields.body());
        assertEquals("VALIDATION_FAILED", json(invalidFields).path("code").asText());

        var unknownCategory = send("POST", "/teacher", token, coursePayload(
                "Khóa học hợp lệ", "Mô tả", 0L, List.of(999999999L), null));
        assertEquals(400, unknownCategory.statusCode(), unknownCategory.body());
        assertEquals("INVALID_CATEGORY", json(unknownCategory).path("code").asText());
    }

    @Test
    void courseLifecycleSubmitRejectResubmitPublishHideUnhide() throws Exception {
        Long teacherId = insertTestUser("TEACHER");
        String token = bearerToken(teacherId, "TEACHER");
        Long catId = categoryRepository.findAllByOrderByIdAsc().get(0).getId();

        // 1. Tạo bản nháp chưa có description -> submit phải bị chặn 409
        var created = send("POST", "/teacher", token, coursePayload(
                "Luyện Thi Hóa Học 12", "", 299000L, List.of(catId), null));
        assertEquals(201, created.statusCode(), created.body());
        long courseId = json(created).path("id").asLong();

        var submitWithoutDesc = send("POST", "/teacher/" + courseId + "/submit", token, null);
        assertEquals(409, submitWithoutDesc.statusCode(), submitWithoutDesc.body());
        assertEquals("INVALID_COURSE_STATE", json(submitWithoutDesc).path("code").asText());

        // 2. Bổ sung description nhưng chưa đủ 2 bài học -> vẫn phải bị chặn 409
        assertEquals(200, send("PUT", "/teacher/" + courseId, token, coursePayload(
                "Luyện Thi Hóa Học 12", "Đầy đủ vô cơ và hữu cơ.", 299000L, List.of(catId), null)).statusCode());
        var submitWithZeroLessons = send("POST", "/teacher/" + courseId + "/submit", token, null);
        assertEquals(409, submitWithZeroLessons.statusCode(), submitWithZeroLessons.body());
        assertEquals("INVALID_COURSE_STATE", json(submitWithZeroLessons).path("code").asText());

        // Tạo 1 chương + 1 bài học -> vẫn chưa đủ 2 bài học -> bị chặn 409
        var chRes = send("POST", "/teacher/" + courseId + "/chapters", token, Map.of("chapterName", "Chương 1: Đại cương"));
        assertEquals(201, chRes.statusCode(), chRes.body());
        long chapterId = json(chRes).path("id").asLong();

        assertEquals(201, send("POST", "/teacher/" + courseId + "/chapters/" + chapterId + "/lessons", token,
                Map.of("lessonName", "Bài 1: Mở đầu", "description", "Giới thiệu", "isPreview", true)).statusCode());
        assertEquals(409, send("POST", "/teacher/" + courseId + "/submit", token, null).statusCode());

        // Tạo bài học thứ 2 -> đủ 2 bài học -> submit thành công PENDING + có COURSE_REVIEW
        assertEquals(201, send("POST", "/teacher/" + courseId + "/chapters/" + chapterId + "/lessons", token,
                Map.of("lessonName", "Bài 2: Bài tập trọng tâm", "description", "Luyện tập", "isPreview", false)).statusCode());

        var submitted = send("POST", "/teacher/" + courseId + "/submit", token, null);
        assertEquals(200, submitted.statusCode(), submitted.body());
        var submittedBody = json(submitted);
        assertEquals("PENDING", submittedBody.path("status").asText());
        assertEquals(2L, submittedBody.path("lessonCount").asLong());
        assertEquals("PENDING", submittedBody.path("latestReview").path("reviewStatus").asText());

        // 3. Đang PENDING: không cho sửa, xóa, gửi lại hay ẩn
        assertEquals(409, send("PUT", "/teacher/" + courseId, token, coursePayload(
                "Sửa khi đang duyệt", "Mô tả", 100000L, List.of(catId), null)).statusCode());
        assertEquals(409, send("DELETE", "/teacher/" + courseId, token, null).statusCode());
        assertEquals(409, send("POST", "/teacher/" + courseId + "/submit", token, null).statusCode());
        assertEquals(409, send("POST", "/teacher/" + courseId + "/hide", token, null).statusCode());

        // 4. Giả lập Admin từ chối -> xem được reviewNote, sửa và gửi duyệt lại
        jdbcTemplate.update("UPDATE COURSE SET STATUS = 'REJECTED' WHERE COURSE_ID = ?", courseId);
        jdbcTemplate.update(
                "UPDATE COURSE_REVIEW SET REVIEW_STATUS = 'REJECTED', REVIEW_NOTE = 'Cần bổ sung mục tiêu học tập.' WHERE COURSE_ID = ?",
                courseId);

        var rejectedDetail = send("GET", "/teacher/" + courseId, token, null);
        assertEquals(200, rejectedDetail.statusCode(), rejectedDetail.body());
        assertEquals("REJECTED", json(rejectedDetail).path("status").asText());
        assertEquals("Cần bổ sung mục tiêu học tập.",
                json(rejectedDetail).path("latestReview").path("reviewNote").asText());

        assertEquals(200, send("PUT", "/teacher/" + courseId, token, coursePayload(
                "Luyện Thi Hóa Học 12", "Đã bổ sung mục tiêu học tập chi tiết.", 299000L, List.of(catId), null))
                .statusCode());
        var resubmitted = send("POST", "/teacher/" + courseId + "/submit", token, null);
        assertEquals(200, resubmitted.statusCode(), resubmitted.body());
        assertEquals("PENDING", json(resubmitted).path("status").asText());
        assertEquals(2, courseReviewRepository.findByCourseIdInOrderBySubmittedAtDescIdDesc(List.of(courseId)).size());

        // 5. Giả lập Admin duyệt PUBLISHED -> test hide -> unhide -> chặn delete
        jdbcTemplate.update("UPDATE COURSE SET STATUS = 'PUBLISHED' WHERE COURSE_ID = ?", courseId);

        var hidden = send("POST", "/teacher/" + courseId + "/hide", token, null);
        assertEquals(200, hidden.statusCode(), hidden.body());
        assertEquals("HIDDEN", json(hidden).path("status").asText());
        assertEquals(409, send("POST", "/teacher/" + courseId + "/hide", token, null).statusCode());

        var unhidden = send("POST", "/teacher/" + courseId + "/unhide", token, null);
        assertEquals(200, unhidden.statusCode(), unhidden.body());
        assertEquals("PUBLISHED", json(unhidden).path("status").asText());
        assertEquals(409, send("DELETE", "/teacher/" + courseId, token, null).statusCode());
    }

    private Long insertTestUser(String role) {
        String email = "course-test-" + UUID.randomUUID() + "@example.com";
        jdbcTemplate.update(
                "INSERT INTO USER_ACCOUNT (FIRST_NAME, LAST_NAME, EMAIL, PASSWORD_HASH, ROLE, STATUS) "
                        + "VALUES ('Course', 'Tester', ?, 'dummy-hash', ?, 'ACTIVE')",
                email, role);
        Long userId = jdbcTemplate.queryForObject(
                "SELECT USER_ID FROM USER_ACCOUNT WHERE EMAIL = ?", Long.class, email);
        assertNotNull(userId);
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

    private Map<String, Object> coursePayload(
            String name, String description, Long price, List<Long> categoryIds, Map<String, Object> thumbnail) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("courseName", name);
        map.put("description", description);
        map.put("price", price);
        map.put("categoryIds", categoryIds);
        if (thumbnail != null) {
            map.put("thumbnail", thumbnail);
        }
        return map;
    }

    private HttpResponse<String> send(String method, String path, String authorization, Object body) throws Exception {
        try (var client = HttpClient.newHttpClient()) {
            var builder = HttpRequest.newBuilder(uri(path)).timeout(Duration.ofSeconds(10));
            if (authorization != null) {
                builder.header("Authorization", authorization);
            }
            if (body != null) {
                builder.header("Content-Type", "application/json");
                builder.method(method, HttpRequest.BodyPublishers.ofString(jsonMapper.writeValueAsString(body)));
            } else {
                builder.method(method, HttpRequest.BodyPublishers.noBody());
            }
            return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        }
    }

    private JsonNode json(HttpResponse<String> response) {
        return jsonMapper.readTree(response.body());
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + environment.getRequiredProperty("local.server.port")
                + "/api/courses" + path);
    }
}
