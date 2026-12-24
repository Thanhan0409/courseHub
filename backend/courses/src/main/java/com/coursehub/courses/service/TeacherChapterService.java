package com.coursehub.courses.service;

import com.coursehub.courses.dto.ChapterRequest;
import com.coursehub.courses.dto.ChapterResponse;
import com.coursehub.courses.dto.CourseChaptersResponse;
import com.coursehub.courses.dto.CourseChaptersStatsResponse;
import com.coursehub.courses.dto.LessonResourceResponse;
import com.coursehub.courses.dto.LessonResponse;
import com.coursehub.courses.dto.ReorderChaptersRequest;
import com.coursehub.courses.exception.ChapterNotFoundException;
import com.coursehub.courses.exception.CourseNotFoundException;
import com.coursehub.courses.exception.InvalidCourseStateException;
import com.coursehub.courses.exception.InvalidLessonResourceException;
import com.coursehub.courses.model.Chapter;
import com.coursehub.courses.model.Course;
import com.coursehub.courses.model.Lesson;
import com.coursehub.courses.model.LessonResource;
import com.coursehub.courses.repository.ChapterRepository;
import com.coursehub.courses.repository.CourseRepository;
import com.coursehub.courses.repository.LessonRepository;
import com.coursehub.courses.repository.LessonResourceRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TeacherChapterService {

    private final CourseRepository courseRepository;
    private final ChapterRepository chapterRepository;
    private final LessonRepository lessonRepository;
    private final LessonResourceRepository lessonResourceRepository;
    private final CloudinaryMediaService cloudinaryMediaService;
    private final Clock clock;

    public TeacherChapterService(
            CourseRepository courseRepository,
            ChapterRepository chapterRepository,
            LessonRepository lessonRepository,
            LessonResourceRepository lessonResourceRepository,
            CloudinaryMediaService cloudinaryMediaService,
            Clock clock) {
        this.courseRepository = courseRepository;
        this.chapterRepository = chapterRepository;
        this.lessonRepository = lessonRepository;
        this.lessonResourceRepository = lessonResourceRepository;
        this.cloudinaryMediaService = cloudinaryMediaService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public CourseChaptersResponse getCourseChapters(String subject, Long courseId) {
        Long teacherId = parseUserId(subject);
        loadOwnedCourse(courseId, teacherId);

        // Batch loading (at most 3 queries total) to avoid N+1 query overhead.
        List<Chapter> chapters = chapterRepository.findByCourseIdOrderByDisplayOrderAscIdAsc(courseId);
        if (chapters.isEmpty()) {
            return new CourseChaptersResponse(
                    courseId,
                    new CourseChaptersStatsResponse(0, 0, 0, 0, 0),
                    List.of());
        }

        List<Long> chapterIds = chapters.stream().map(Chapter::getId).toList();
        List<Lesson> allLessons = lessonRepository.findByChapterIdInOrderByDisplayOrderAscIdAsc(chapterIds);

        List<Long> lessonIds = allLessons.stream().map(Lesson::getId).toList();
        List<LessonResource> allResources = lessonIds.isEmpty()
                ? List.of()
                : lessonResourceRepository.findByLessonIdInOrderByIdAsc(lessonIds);

        Map<Long, List<LessonResourceResponse>> resourcesByLesson = new HashMap<>();
        int videoCount = 0;
        int documentCount = 0;
        for (LessonResource resource : allResources) {
            if (resource.getMediaKind() == LessonResource.MediaKind.VIDEO) {
                videoCount += 1;
            } else if (resource.getMediaKind() == LessonResource.MediaKind.DOCUMENT) {
                documentCount += 1;
            }
            resourcesByLesson
                    .computeIfAbsent(resource.getLessonId(), k -> new ArrayList<>())
                    .add(toResourceResponse(resource));
        }

        Map<Long, List<LessonResponse>> lessonsByChapter = new HashMap<>();
        int previewCount = 0;
        for (Lesson lesson : allLessons) {
            if (lesson.isPreview()) {
                previewCount += 1;
            }
            lessonsByChapter
                    .computeIfAbsent(lesson.getChapterId(), k -> new ArrayList<>())
                    .add(toLessonResponse(lesson, resourcesByLesson.getOrDefault(lesson.getId(), List.of())));
        }

        List<ChapterResponse> chapterResponses = chapters.stream()
                .map(chapter -> new ChapterResponse(
                        chapter.getId(),
                        chapter.getCourseId(),
                        chapter.getChapterName(),
                        chapter.getDisplayOrder(),
                        lessonsByChapter.getOrDefault(chapter.getId(), List.of()),
                        chapter.getCreatedAt(),
                        chapter.getUpdatedAt()))
                .toList();

        CourseChaptersStatsResponse stats = new CourseChaptersStatsResponse(
                chapters.size(),
                allLessons.size(),
                videoCount,
                documentCount,
                previewCount);

        return new CourseChaptersResponse(courseId, stats, chapterResponses);
    }

    @Transactional
    public ChapterResponse createChapter(String subject, Long courseId, ChapterRequest request) {
        Long teacherId = parseUserId(subject);
        Course course = loadEditableOwnedCourse(courseId, teacherId);

        int nextOrder = chapterRepository.countByCourseId(course.getId());
        Instant now = clock.instant();
        Chapter saved = chapterRepository.saveAndFlush(new Chapter(
                course.getId(),
                request.chapterName(),
                nextOrder,
                now));

        return new ChapterResponse(
                saved.getId(),
                saved.getCourseId(),
                saved.getChapterName(),
                saved.getDisplayOrder(),
                List.of(),
                saved.getCreatedAt(),
                saved.getUpdatedAt());
    }

    @Transactional
    public ChapterResponse updateChapter(
            String subject,
            Long courseId,
            Long chapterId,
            ChapterRequest request) {
        Long teacherId = parseUserId(subject);
        loadEditableOwnedCourse(courseId, teacherId);

        Chapter chapter = chapterRepository.findByIdAndCourseId(chapterId, courseId)
                .orElseThrow(ChapterNotFoundException::new);

        chapter.rename(request.chapterName(), clock.instant());
        Chapter saved = chapterRepository.saveAndFlush(chapter);

        List<Lesson> lessons = lessonRepository.findByChapterIdOrderByDisplayOrderAscIdAsc(saved.getId());
        List<Long> lessonIds = lessons.stream().map(Lesson::getId).toList();
        Map<Long, List<LessonResourceResponse>> resourcesByLesson = new HashMap<>();
        if (!lessonIds.isEmpty()) {
            for (LessonResource resource : lessonResourceRepository.findByLessonIdInOrderByIdAsc(lessonIds)) {
                resourcesByLesson
                        .computeIfAbsent(resource.getLessonId(), k -> new ArrayList<>())
                        .add(toResourceResponse(resource));
            }
        }

        List<LessonResponse> lessonResponses = lessons.stream()
                .map(lesson -> toLessonResponse(lesson, resourcesByLesson.getOrDefault(lesson.getId(), List.of())))
                .toList();

        return new ChapterResponse(
                saved.getId(),
                saved.getCourseId(),
                saved.getChapterName(),
                saved.getDisplayOrder(),
                lessonResponses,
                saved.getCreatedAt(),
                saved.getUpdatedAt());
    }

    @Transactional
    public void deleteChapter(String subject, Long courseId, Long chapterId) {
        Long teacherId = parseUserId(subject);
        loadEditableOwnedCourse(courseId, teacherId);

        Chapter chapter = chapterRepository.findByIdAndCourseId(chapterId, courseId)
                .orElseThrow(ChapterNotFoundException::new);

        List<Lesson> lessons = lessonRepository.findByChapterIdOrderByDisplayOrderAscIdAsc(chapter.getId());
        List<Long> lessonIds = lessons.stream().map(Lesson::getId).toList();
        List<LessonResource> removedResources = lessonIds.isEmpty()
                ? List.of()
                : lessonResourceRepository.findByLessonIdInOrderByIdAsc(lessonIds);

        // Delete child rows before parent rows because Oracle FKs do not use ON DELETE CASCADE.
        if (!lessonIds.isEmpty()) {
            lessonResourceRepository.deleteByLessonIdIn(lessonIds);
            lessonResourceRepository.flush();
            lessonRepository.deleteByChapterId(chapter.getId());
            lessonRepository.flush();
        }
        chapterRepository.delete(chapter);
        chapterRepository.flush();

        // Normalize remaining chapter display orders to 0..n-1.
        Instant now = clock.instant();
        List<Chapter> remaining = chapterRepository.findByCourseIdOrderByDisplayOrderAscIdAsc(courseId);
        for (int index = 0; index < remaining.size(); index += 1) {
            Chapter item = remaining.get(index);
            if (item.getDisplayOrder() != index) {
                item.moveToOrder(index, now);
            }
        }
        chapterRepository.saveAllAndFlush(remaining);

        // Clean up Cloudinary assets that are no longer referenced by any other lesson.
        for (LessonResource resource : removedResources) {
            if (resource.getProvider() == LessonResource.Provider.CLOUDINARY
                    && resource.getProviderPublicId() != null
                    && !lessonResourceRepository.existsByProviderPublicId(resource.getProviderPublicId())) {
                cloudinaryMediaService.destroyResourceBestEffort(resource);
            }
        }
    }

    @Transactional
    public CourseChaptersResponse reorderChapters(
            String subject,
            Long courseId,
            ReorderChaptersRequest request) {
        Long teacherId = parseUserId(subject);
        loadEditableOwnedCourse(courseId, teacherId);

        List<Chapter> existing = chapterRepository.findByCourseIdOrderByDisplayOrderAscIdAsc(courseId);
        List<Long> orderedIds = request.orderedChapterIds();

        Set<Long> uniqueRequested = new HashSet<>(orderedIds);
        if (uniqueRequested.size() != orderedIds.size() || orderedIds.size() != existing.size()) {
            throw new InvalidLessonResourceException(
                    "orderedChapterIds must contain every chapter of the course exactly once");
        }

        Map<Long, Chapter> byId = new HashMap<>();
        for (Chapter chapter : existing) {
            byId.put(chapter.getId(), chapter);
        }

        Instant now = clock.instant();
        for (int index = 0; index < orderedIds.size(); index += 1) {
            Long id = orderedIds.get(index);
            Chapter chapter = byId.get(id);
            if (chapter == null) {
                throw new InvalidLessonResourceException("Chapter id " + id + " does not belong to this course");
            }
            if (chapter.getDisplayOrder() != index) {
                chapter.moveToOrder(index, now);
            }
        }
        chapterRepository.saveAllAndFlush(existing);

        return getCourseChapters(subject, courseId);
    }

    // --- Shared Helpers ---

    private Course loadOwnedCourse(Long courseId, Long teacherId) {
        return courseRepository.findByIdAndTeacherId(courseId, teacherId)
                .orElseThrow(CourseNotFoundException::new);
    }

    private Course loadEditableOwnedCourse(Long courseId, Long teacherId) {
        Course course = loadOwnedCourse(courseId, teacherId);
        if (course.getStatus() == Course.Status.PENDING) {
            throw new InvalidCourseStateException("Cannot modify chapters while course is pending review");
        }
        return course;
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

    static LessonResponse toLessonResponse(Lesson lesson, List<LessonResourceResponse> resources) {
        return new LessonResponse(
                lesson.getId(),
                lesson.getChapterId(),
                lesson.getLessonName(),
                lesson.getDisplayOrder(),
                lesson.getDescription(),
                lesson.isPreview(),
                resources,
                lesson.getCreatedAt(),
                lesson.getUpdatedAt());
    }

    static LessonResourceResponse toResourceResponse(LessonResource resource) {
        return new LessonResourceResponse(
                resource.getId(),
                resource.getLessonId(),
                resource.getMediaKind().name(),
                resource.getProvider().name(),
                resource.getProviderAssetId(),
                resource.getProviderPublicId(),
                resource.getSourceUrl(),
                resource.getFileName(),
                resource.getFileFormat(),
                resource.getFileSizeBytes());
    }
}
