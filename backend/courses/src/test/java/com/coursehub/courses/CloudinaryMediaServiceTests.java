package com.coursehub.courses;

import com.coursehub.courses.config.CloudinaryProperties;
import com.coursehub.courses.dto.CloudinaryUploadSignatureRequest;
import com.coursehub.courses.exception.CloudinaryNotConfiguredException;
import com.coursehub.courses.model.Course;
import com.coursehub.courses.repository.CourseRepository;
import com.coursehub.courses.service.CloudinaryMediaService;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CloudinaryMediaServiceTests {

    @Test
    void computesExpectedCloudinarySha1Signature() {
        // Cloudinary official spec: sorted key=value joined by '&' + api_secret -> SHA-1 hex
        String signature = CloudinaryMediaService.signParameters(
                Map.of("timestamp", "1315060510", "public_id", "sample_image", "eager", "w_400,h_300,c_pad|w_260,h_200,c_crop"),
                "abcd");
        assertEquals("bfd09f95f331f558cbd1320e67aa8d488770583e", signature);
    }

    @Test
    void throwsServiceUnavailableWhenCloudinaryCredentialsAreMissing() {
        CloudinaryProperties emptyProps = new CloudinaryProperties();
        CourseRepository courseRepository = mock(CourseRepository.class);
        Course ownedCourse = new Course("Test", "Desc", 0L, 42L, Instant.parse("2026-12-24T00:00:00Z"));
        when(courseRepository.findByIdAndTeacherId(10L, 42L)).thenReturn(Optional.of(ownedCourse));

        CloudinaryMediaService service = new CloudinaryMediaService(
                emptyProps,
                courseRepository,
                Clock.fixed(Instant.parse("2026-12-24T00:00:00Z"), ZoneOffset.UTC));

        assertThrows(
                CloudinaryNotConfiguredException.class,
                () -> service.generateUploadSignature("42", 10L, CloudinaryUploadSignatureRequest.UploadPurpose.LESSON_VIDEO));
    }
}
