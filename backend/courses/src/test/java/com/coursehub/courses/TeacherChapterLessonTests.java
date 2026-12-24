package com.coursehub.courses;

import com.coursehub.courses.repository.CategoryRepository;
import com.coursehub.courses.service.CloudinaryMediaService;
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

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "coursehub.cloudinary.cloud-name=demo-cloud",
            "coursehub.cloudinary.api-key=demo-api-key",
            "coursehub.cloudinary.api-secret=demo-api-secret",
            "coursehub.cloudinary.base-folder=coursehub"
        })
@Import(TeacherChapterLessonTests.TestJwtConfig.class)
class TeacherChapterLessonTests {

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
    private JwtEncoder jwtEncoder;
    @Autowired
    private Clock clock;

    @TestConfiguration
    static class TestJwtConfig {

        @Bean
        KeyPair chapterLessonTestKeyPair() throws NoSuchAlgorithmException {
            var generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        }

        @Bean
        JwtEncoder chapterLessonTestJwtEncoder(KeyPair chapterLessonTestKeyPair) {
            var key = new RSAKey.Builder((RSAPublicKey) chapterLessonTestKeyPair.getPublic())
                    .privateKey((RSAPrivateKey) chapterLessonTestKeyPair.getPrivate())
                    .keyID("chapter-lesson-test-kid")
                    .build();
            return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(key)));
        }

        @Bean
        @Primary
        JwtDecoder chapterLessonTestJwtDecoder(KeyPair chapterLessonTestKeyPair) {
            return NimbusJwtDecoder.withPublicKey((RSAPublicKey) chapterLessonTestKeyPair.getPublic()).build();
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
    void chapterAndLessonCrudDuplicateReorderAndDraftCourseCascadeDelete() throws Exception {
        Long teacherId = insertTestUser("TEACHER");
        String token = bearerToken(teacherId, "TEACHER");
        long courseId = createCourse(token, "Giải tích 12 Toàn diện", "Khóa luyện thi THPT Quốc gia.");

        // 1. Khóa học mới chưa có chương nào
        var emptyTree = send("GET", "/teacher/" + courseId + "/chapters", token, null);
        assertEquals(200, emptyTree.statusCode(), emptyTree.body());
        assertEquals(0, json(emptyTree).path("stats").path("chapterCount").asInt());
        assertEquals(0, json(emptyTree).path("chapters").size());

        // 2. Tạo 2 chương, đổi tên chương 2, sắp xếp [ch2, ch1]
        var ch1Res = send("POST", "/teacher/" + courseId + "/chapters", token, Map.of("chapterName", "Chương 1: Đạo hàm"));
        assertEquals(201, ch1Res.statusCode(), ch1Res.body());
        long ch1Id = json(ch1Res).path("id").asLong();
        assertEquals(0, json(ch1Res).path("displayOrder").asInt());

        var ch2Res = send("POST", "/teacher/" + courseId + "/chapters", token, Map.of("chapterName", "Chương 2: Tạm"));
        assertEquals(201, ch2Res.statusCode(), ch2Res.body());
        long ch2Id = json(ch2Res).path("id").asLong();
        assertEquals(1, json(ch2Res).path("displayOrder").asInt());

        var renamedCh2 = send("PUT", "/teacher/" + courseId + "/chapters/" + ch2Id, token,
                Map.of("chapterName", "Chương 2: Nguyên hàm & Tích phân"));
        assertEquals(200, renamedCh2.statusCode(), renamedCh2.body());
        assertEquals("Chương 2: Nguyên hàm & Tích phân", json(renamedCh2).path("chapterName").asText());

        // Reorder sai (thiếu ID) -> 400
        var badReorder = send("PUT", "/teacher/" + courseId + "/chapters/reorder", token,
                Map.of("orderedChapterIds", List.of(ch2Id)));
        assertEquals(400, badReorder.statusCode(), badReorder.body());
        assertEquals("INVALID_LESSON_RESOURCE", json(badReorder).path("code").asText());

        // Reorder hợp lệ -> [ch2, ch1]
        var reordered = send("PUT", "/teacher/" + courseId + "/chapters/reorder", token,
                Map.of("orderedChapterIds", List.of(ch2Id, ch1Id)));
        assertEquals(200, reordered.statusCode(), reordered.body());
        assertEquals(ch2Id, json(reordered).path("chapters").get(0).path("id").asLong());
        assertEquals(0, json(reordered).path("chapters").get(0).path("displayOrder").asInt());
        assertEquals(ch1Id, json(reordered).path("chapters").get(1).path("id").asLong());
        assertEquals(1, json(reordered).path("chapters").get(1).path("displayOrder").asInt());

        // 3. Tạo bài học 1 kèm Video YouTube + Tài liệu External + isPreview = true
        var l1Payload = Map.of(
                "lessonName", "Bài 1: Khảo sát sự biến thiên",
                "description", "Nắm vững quy trình 4 bước khảo sát hàm số.\n- Tìm tập xác định\n- Xét dấu đạo hàm",
                "isPreview", true,
                "resources", List.of(
                        Map.of(
                                "mediaKind", "VIDEO",
                                "provider", "YOUTUBE",
                                "sourceUrl", "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
                                "fileName", "Video bài giảng 1"),
                        Map.of(
                                "mediaKind", "DOCUMENT",
                                "provider", "EXTERNAL",
                                "sourceUrl", "https://cdn.coursehub.vn/docs/bai-1.pdf",
                                "fileName", "Slide bài giảng 1.pdf",
                                "fileFormat", "pdf",
                                "fileSizeBytes", 450000)));
        var l1Res = send("POST", "/teacher/" + courseId + "/chapters/" + ch1Id + "/lessons", token, l1Payload);
        assertEquals(201, l1Res.statusCode(), l1Res.body());
        long l1Id = json(l1Res).path("id").asLong();
        assertTrue(json(l1Res).path("isPreview").asBoolean());
        assertEquals(2, json(l1Res).path("resources").size());

        // 4. Nhân bản bài học 1 -> tạo bài ngay sau bài 1 kèm tài nguyên clone
        var dupRes = send("POST", "/teacher/" + courseId + "/lessons/" + l1Id + "/duplicate", token, null);
        assertEquals(201, dupRes.statusCode(), dupRes.body());
        long l2Id = json(dupRes).path("id").asLong();
        assertTrue(json(dupRes).path("lessonName").asText().endsWith("(Bản sao)"));
        assertEquals(1, json(dupRes).path("displayOrder").asInt());
        assertEquals(2, json(dupRes).path("resources").size());

        // 5. Cập nhật bài học 2 (sửa tên, bỏ preview, giữ 1 tài liệu)
        var updateL2 = send("PUT", "/teacher/" + courseId + "/lessons/" + l2Id, token, Map.of(
                "chapterId", ch1Id,
                "lessonName", "Bài 2: Vẽ đồ thị hàm số",
                "description", "Luyện tập vẽ đồ thị bậc 3 và bậc 4.",
                "isPreview", false,
                "resources", List.of(Map.of(
                        "mediaKind", "DOCUMENT",
                        "provider", "EXTERNAL",
                        "sourceUrl", "https://cdn.coursehub.vn/docs/bai-2.pdf",
                        "fileName", "Bài tập vẽ đồ thị.pdf"))));
        assertEquals(200, updateL2.statusCode(), updateL2.body());
        assertEquals("Bài 2: Vẽ đồ thị hàm số", json(updateL2).path("lessonName").asText());
        assertFalse(json(updateL2).path("isPreview").asBoolean());
        assertEquals(1, json(updateL2).path("resources").size());

        // 6. Kéo thả bài học 2 sang chương 2 (cross-chapter reorder)
        var moveCross = send("PUT", "/teacher/" + courseId + "/lessons/" + l2Id + "/reorder", token,
                Map.of("targetChapterId", ch2Id, "targetIndex", 0));
        assertEquals(200, moveCross.statusCode(), moveCross.body());
        assertEquals(ch2Id, json(moveCross).path("chapterId").asLong());
        assertEquals(0, json(moveCross).path("displayOrder").asInt());

        // 7. Kiểm tra cây chương + thống kê + lessonCount trên GET /teacher/{courseId}
        var treeRes = send("GET", "/teacher/" + courseId + "/chapters", token, null);
        assertEquals(200, treeRes.statusCode(), treeRes.body());
        var stats = json(treeRes).path("stats");
        assertEquals(2, stats.path("chapterCount").asInt());
        assertEquals(2, stats.path("lessonCount").asInt());
        assertEquals(1, stats.path("videoCount").asInt());
        assertEquals(2, stats.path("documentCount").asInt());
        assertEquals(1, stats.path("previewCount").asInt());

        var courseDetail = send("GET", "/teacher/" + courseId, token, null);
        assertEquals(200, courseDetail.statusCode(), courseDetail.body());
        assertEquals(2L, json(courseDetail).path("lessonCount").asLong());

        // 8. Xóa bài học 2 -> chỉ còn 1 bài ở ch1
        assertEquals(204, send("DELETE", "/teacher/" + courseId + "/lessons/" + l2Id, token, null).statusCode());
        assertEquals(404, send("GET", "/teacher/" + courseId + "/lessons/" + l2Id, token, null).statusCode());

        // 9. Xóa khóa học DRAFT còn chứa chapter + lesson + resource -> 204 sạch sẽ không lỗi FK Oracle
        var deleteCourse = send("DELETE", "/teacher/" + courseId, token, null);
        assertEquals(204, deleteCourse.statusCode(), deleteCourse.body());
        assertEquals(404, send("GET", "/teacher/" + courseId, token, null).statusCode());
    }

    @Test
    void enforcesResourceValidationOwnershipAndPendingLock() throws Exception {
        Long teacherA = insertTestUser("TEACHER");
        Long teacherB = insertTestUser("TEACHER");
        String tokenA = bearerToken(teacherA, "TEACHER");
        String tokenB = bearerToken(teacherB, "TEACHER");

        long courseId = createCourse(tokenA, "Vật lý 12", "Dao động cơ và sóng cơ.");
        var chRes = send("POST", "/teacher/" + courseId + "/chapters", tokenA, Map.of("chapterName", "Chương 1"));
        assertEquals(201, chRes.statusCode(), chRes.body());
        long chId = json(chRes).path("id").asLong();

        // 1. Chặn 2 VIDEO trong cùng 1 bài học
        var twoVideos = send("POST", "/teacher/" + courseId + "/chapters/" + chId + "/lessons", tokenA, Map.of(
                "lessonName", "Bài lỗi 2 video",
                "isPreview", false,
                "resources", List.of(
                        Map.of("mediaKind", "VIDEO", "provider", "YOUTUBE",
                                "sourceUrl", "https://youtu.be/abc12345678", "fileName", "V1"),
                        Map.of("mediaKind", "VIDEO", "provider", "EXTERNAL",
                                "sourceUrl", "https://cdn.example.com/v2.mp4", "fileName", "V2"))));
        assertEquals(400, twoVideos.statusCode(), twoVideos.body());
        assertEquals("INVALID_LESSON_RESOURCE", json(twoVideos).path("code").asText());

        // 2. Chặn YOUTUBE cho DOCUMENT
        var youtubeDoc = send("POST", "/teacher/" + courseId + "/chapters/" + chId + "/lessons", tokenA, Map.of(
                "lessonName", "Bài lỗi doc youtube",
                "isPreview", false,
                "resources", List.of(Map.of(
                        "mediaKind", "DOCUMENT", "provider", "YOUTUBE",
                        "sourceUrl", "https://youtu.be/abc12345678", "fileName", "Doc"))));
        assertEquals(400, youtubeDoc.statusCode(), youtubeDoc.body());

        // 3. Chặn URL không hợp lệ
        var badUrl = send("POST", "/teacher/" + courseId + "/chapters/" + chId + "/lessons", tokenA, Map.of(
                "lessonName", "Bài lỗi URL",
                "isPreview", false,
                "resources", List.of(Map.of(
                        "mediaKind", "DOCUMENT", "provider", "EXTERNAL",
                        "sourceUrl", "javascript:alert(1)", "fileName", "Doc"))));
        assertEquals(400, badUrl.statusCode(), badUrl.body());

        // 4. Tạo 2 bài học hợp lệ
        var l1 = send("POST", "/teacher/" + courseId + "/chapters/" + chId + "/lessons", tokenA,
                Map.of("lessonName", "Bài 1", "isPreview", true));
        assertEquals(201, l1.statusCode(), l1.body());
        long l1Id = json(l1).path("id").asLong();

        assertEquals(201, send("POST", "/teacher/" + courseId + "/chapters/" + chId + "/lessons", tokenA,
                Map.of("lessonName", "Bài 2", "isPreview", false)).statusCode());

        // 5. Chống IDOR: Teacher B không được xem / sửa / ký Cloudinary trên khóa học của Teacher A
        assertEquals(404, send("GET", "/teacher/" + courseId + "/chapters", tokenB, null).statusCode());
        assertEquals(404, send("GET", "/teacher/" + courseId + "/lessons/" + l1Id, tokenB, null).statusCode());
        assertEquals(404, send("POST", "/teacher/" + courseId + "/media/upload-signature", tokenB,
                Map.of("purpose", "LESSON_VIDEO")).statusCode());

        // 6. Gửi duyệt khóa học -> PENDING -> vẫn cho xem (GET), nhưng khóa toàn bộ thao tác ghi (409)
        var submitted = send("POST", "/teacher/" + courseId + "/submit", tokenA, null);
        assertEquals(200, submitted.statusCode(), submitted.body());
        assertEquals("PENDING", json(submitted).path("status").asText());

        assertEquals(200, send("GET", "/teacher/" + courseId + "/chapters", tokenA, null).statusCode());
        assertEquals(200, send("GET", "/teacher/" + courseId + "/lessons/" + l1Id, tokenA, null).statusCode());
        assertEquals(409, send("POST", "/teacher/" + courseId + "/chapters", tokenA,
                Map.of("chapterName", "Chương bị chặn")).statusCode());
        assertEquals(409, send("DELETE", "/teacher/" + courseId + "/lessons/" + l1Id, tokenA, null).statusCode());
        assertEquals(409, send("POST", "/teacher/" + courseId + "/media/upload-signature", tokenA,
                Map.of("purpose", "LESSON_VIDEO")).statusCode());
    }

    @Test
    void generatesValidCloudinaryUploadSignatures() throws Exception {
        Long teacherId = insertTestUser("TEACHER");
        String token = bearerToken(teacherId, "TEACHER");
        long courseId = createCourse(token, "Spring Boot Pro", "Mô tả chi tiết khóa học.");

        var videoSig = send("POST", "/teacher/" + courseId + "/media/upload-signature", token,
                Map.of("purpose", "LESSON_VIDEO"));
        assertEquals(200, videoSig.statusCode(), videoSig.body());
        var body = json(videoSig);
        assertEquals("demo-cloud", body.path("cloudName").asText());
        assertEquals("demo-api-key", body.path("apiKey").asText());
        assertEquals("video", body.path("resourceType").asText());
        assertEquals("coursehub/courses/" + courseId + "/videos", body.path("folder").asText());
        assertEquals("https://api.cloudinary.com/v1_1/demo-cloud/video/upload", body.path("uploadUrl").asText());
        assertEquals(500L * 1024 * 1024, body.path("maxFileSizeBytes").asLong());

        String expectedSignature = CloudinaryMediaService.signParameters(
                Map.of("folder", body.path("folder").asText(), "timestamp", String.valueOf(body.path("timestamp").asLong())),
                "demo-api-secret");
        assertEquals(expectedSignature, body.path("signature").asText());

        var docSig = send("POST", "/teacher/" + courseId + "/media/upload-signature", token,
                Map.of("purpose", "LESSON_DOCUMENT"));
        assertEquals(200, docSig.statusCode(), docSig.body());
        assertEquals("raw", json(docSig).path("resourceType").asText());
        assertEquals("coursehub/courses/" + courseId + "/documents", json(docSig).path("folder").asText());

        var thumbSig = send("POST", "/teacher/" + courseId + "/media/upload-signature", token,
                Map.of("purpose", "COURSE_THUMBNAIL"));
        assertEquals(200, thumbSig.statusCode(), thumbSig.body());
        assertEquals("image", json(thumbSig).path("resourceType").asText());
        assertEquals("coursehub/courses/" + courseId + "/thumbnails", json(thumbSig).path("folder").asText());
    }

    private long createCourse(String token, String name, String description) throws Exception {
        Long catId = categoryRepository.findAllByOrderByIdAsc().get(0).getId();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("courseName", name);
        payload.put("description", description);
        payload.put("price", 199000L);
        payload.put("categoryIds", List.of(catId));
        var created = send("POST", "/teacher", token, payload);
        assertEquals(201, created.statusCode(), created.body());
        return json(created).path("id").asLong();
    }

    private Long insertTestUser(String role) {
        String email = "chapter-test-" + UUID.randomUUID() + "@example.com";
        jdbcTemplate.update(
                "INSERT INTO USER_ACCOUNT (FIRST_NAME, LAST_NAME, EMAIL, PASSWORD_HASH, ROLE, STATUS) "
                        + "VALUES ('Chapter', 'Tester', ?, 'dummy-hash', ?, 'ACTIVE')",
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
