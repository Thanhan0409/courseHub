package com.coursehub.courses.service;

import com.coursehub.courses.config.CloudinaryProperties;
import com.coursehub.courses.dto.CloudinaryUploadSignatureRequest;
import com.coursehub.courses.dto.CloudinaryUploadSignatureResponse;
import com.coursehub.courses.exception.CloudinaryNotConfiguredException;
import com.coursehub.courses.exception.CourseNotFoundException;
import com.coursehub.courses.exception.InvalidCourseStateException;
import com.coursehub.courses.model.Course;
import com.coursehub.courses.model.LessonResource;
import com.coursehub.courses.repository.CourseRepository;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

@Service
public class CloudinaryMediaService {

    private static final Logger log = LoggerFactory.getLogger(CloudinaryMediaService.class);
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(5);
    private static final long MAX_VIDEO_BYTES = 500L * 1024 * 1024;
    private static final long MAX_DOCUMENT_BYTES = 50L * 1024 * 1024;
    private static final long MAX_THUMBNAIL_BYTES = 10L * 1024 * 1024;

    private final CloudinaryProperties properties;
    private final CourseRepository courseRepository;
    private final Clock clock;
    private final RestClient restClient;

    public CloudinaryMediaService(
            CloudinaryProperties properties,
            CourseRepository courseRepository,
            Clock clock) {
        this.properties = properties;
        this.courseRepository = courseRepository;
        this.clock = clock;

        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(CONNECT_TIMEOUT)
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(READ_TIMEOUT);
        this.restClient = RestClient.builder()
                .requestFactory(requestFactory)
                .build();
    }

    @Transactional(readOnly = true)
    public CloudinaryUploadSignatureResponse generateUploadSignature(
            String subject,
            Long courseId,
            CloudinaryUploadSignatureRequest.UploadPurpose purpose) {
        Long teacherId = parseUserId(subject);
        Course course = courseRepository.findByIdAndTeacherId(courseId, teacherId)
                .orElseThrow(CourseNotFoundException::new);

        if (course.getStatus() == Course.Status.PENDING) {
            throw new InvalidCourseStateException("Cannot upload media while course is pending review");
        }

        if (!properties.isConfigured()) {
            throw new CloudinaryNotConfiguredException(
                    "Cloudinary is not configured. Set CLOUDINARY_CLOUD_NAME, CLOUDINARY_API_KEY, and CLOUDINARY_API_SECRET in backend/.env");
        }

        String resourceType;
        String subFolder;
        long maxBytes;
        switch (purpose) {
            case LESSON_VIDEO -> {
                resourceType = "video";
                subFolder = "videos";
                maxBytes = MAX_VIDEO_BYTES;
            }
            case LESSON_DOCUMENT -> {
                resourceType = "raw";
                subFolder = "documents";
                maxBytes = MAX_DOCUMENT_BYTES;
            }
            case COURSE_THUMBNAIL -> {
                resourceType = "image";
                subFolder = "thumbnails";
                maxBytes = MAX_THUMBNAIL_BYTES;
            }
            default -> throw new IllegalArgumentException("Unsupported upload purpose: " + purpose);
        }

        long timestamp = clock.instant().getEpochSecond();
        String folder = properties.getBaseFolder() + "/courses/" + courseId + "/" + subFolder;

        Map<String, String> paramsToSign = new TreeMap<>();
        paramsToSign.put("folder", folder);
        paramsToSign.put("timestamp", String.valueOf(timestamp));
        String signature = signParameters(paramsToSign, properties.getApiSecret());

        String uploadUrl = "https://api.cloudinary.com/v1_1/"
                + properties.getCloudName()
                + "/"
                + resourceType
                + "/upload";

        return new CloudinaryUploadSignatureResponse(
                properties.getCloudName(),
                properties.getApiKey(),
                timestamp,
                folder,
                resourceType,
                signature,
                uploadUrl,
                maxBytes);
    }

    public void destroyResourceBestEffort(LessonResource resource) {
        if (resource == null
                || resource.getProvider() != LessonResource.Provider.CLOUDINARY
                || resource.getProviderPublicId() == null
                || resource.getProviderPublicId().isBlank()
                || !properties.isConfigured()) {
            return;
        }

        String publicId = resource.getProviderPublicId();
        String resourceType = resource.getMediaKind() == LessonResource.MediaKind.VIDEO ? "video" : "raw";

        Runnable destroyTask = () -> executeDestroyBestEffort(publicId, resourceType);
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    destroyTask.run();
                }
            });
        } else {
            destroyTask.run();
        }
    }

    private void executeDestroyBestEffort(String publicId, String resourceType) {
        long timestamp = clock.instant().getEpochSecond();

        Map<String, String> paramsToSign = new TreeMap<>();
        paramsToSign.put("public_id", publicId);
        paramsToSign.put("timestamp", String.valueOf(timestamp));
        String signature = signParameters(paramsToSign, properties.getApiSecret());

        String destroyUrl = "https://api.cloudinary.com/v1_1/"
                + properties.getCloudName()
                + "/"
                + resourceType
                + "/destroy";

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("public_id", publicId);
        form.add("timestamp", String.valueOf(timestamp));
        form.add("api_key", properties.getApiKey());
        form.add("signature", signature);

        try {
            restClient.post()
                    .uri(destroyUrl)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception ex) {
            log.warn("Best-effort Cloudinary destroy failed for public_id={}: {}", publicId, ex.getMessage());
        }
    }

    public static String signParameters(Map<String, String> parameters, String apiSecret) {
        TreeMap<String, String> sorted = new TreeMap<>(parameters);
        String canonical = sorted.entrySet().stream()
                .filter(entry -> entry.getValue() != null && !entry.getValue().isBlank())
                .map(entry -> entry.getKey() + "=" + entry.getValue())
                .collect(Collectors.joining("&"));
        String payload = canonical + apiSecret;
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-1");
            byte[] hash = digest.digest(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-1 algorithm unavailable", ex);
        }
    }

    private Long parseUserId(String subject) {
        if (subject == null) {
            throw new CourseNotFoundException();
        }
        try {
            return Long.parseLong(subject);
        } catch (NumberFormatException ex) {
            throw new CourseNotFoundException();
        }
    }
}
