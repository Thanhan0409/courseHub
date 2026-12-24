package com.coursehub.courses.service;

import com.coursehub.courses.dto.LessonRequest;
import com.coursehub.courses.dto.LessonResourceRequest;
import com.coursehub.courses.dto.LessonResourceResponse;
import com.coursehub.courses.dto.LessonResponse;
import com.coursehub.courses.dto.ReorderLessonRequest;
import com.coursehub.courses.exception.ChapterNotFoundException;
import com.coursehub.courses.exception.CourseNotFoundException;
import com.coursehub.courses.exception.InvalidCourseStateException;
import com.coursehub.courses.exception.InvalidLessonResourceException;
import com.coursehub.courses.exception.LessonNotFoundException;
import com.coursehub.courses.model.Chapter;
import com.coursehub.courses.model.Course;
import com.coursehub.courses.model.Lesson;
import com.coursehub.courses.model.LessonResource;
import com.coursehub.courses.repository.ChapterRepository;
import com.coursehub.courses.repository.CourseRepository;
import com.coursehub.courses.repository.LessonRepository;
import com.coursehub.courses.repository.LessonResourceRepository;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TeacherLessonService {

    private static final String DUPLICATE_SUFFIX = " (Bản sao)";
    private static final int MAX_LESSON_NAME_LENGTH = 200;

    private final CourseRepository courseRepository;
    private final ChapterRepository chapterRepository;
    private final LessonRepository lessonRepository;
    private final LessonResourceRepository lessonResourceRepository;
    private final CloudinaryMediaService cloudinaryMediaService;
    private final Clock clock;

    public TeacherLessonService(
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
    public LessonResponse getLesson(String subject, Long courseId, Long lessonId) {
        Long teacherId = parseUserId(subject);
        loadOwnedCourse(courseId, teacherId);

        Lesson lesson = loadLessonInCourse(courseId, lessonId);
        List<LessonResource> resources = lessonResourceRepository.findByLessonIdOrderByIdAsc(lesson.getId());
        return toResponse(lesson, resources);
    }

    @Transactional
    public LessonResponse createLesson(
            String subject,
            Long courseId,
            Long chapterId,
            LessonRequest request) {
        Long teacherId = parseUserId(subject);
        loadEditableOwnedCourse(courseId, teacherId);

        Chapter chapter = chapterRepository.findByIdAndCourseId(chapterId, courseId)
                .orElseThrow(ChapterNotFoundException::new);

        validateResources(request.resources());

        int nextOrder = lessonRepository.countByChapterId(chapter.getId());
        Instant now = clock.instant();
        Lesson saved = lessonRepository.saveAndFlush(new Lesson(
                chapter.getId(),
                request.lessonName(),
                nextOrder,
                request.description(),
                request.isPreview(),
                now));

        List<LessonResource> savedResources = saveResources(saved.getId(), request.resources());
        return toResponse(saved, savedResources);
    }

    @Transactional
    public LessonResponse updateLesson(
            String subject,
            Long courseId,
            Long lessonId,
            LessonRequest request) {
        Long teacherId = parseUserId(subject);
        loadEditableOwnedCourse(courseId, teacherId);

        Lesson lesson = loadLessonInCourse(courseId, lessonId);
        Long previousChapterId = lesson.getChapterId();
        Long targetChapterId = request.chapterId() != null ? request.chapterId() : previousChapterId;

        if (!targetChapterId.equals(previousChapterId)) {
            chapterRepository.findByIdAndCourseId(targetChapterId, courseId)
                    .orElseThrow(ChapterNotFoundException::new);
        }

        validateResources(request.resources());

        Instant now = clock.instant();
        lesson.updateDetails(
                targetChapterId,
                request.lessonName(),
                request.description(),
                request.isPreview(),
                now);

        if (!targetChapterId.equals(previousChapterId)) {
            int nextOrderInTarget = lessonRepository.countByChapterId(targetChapterId);
            lesson.moveTo(targetChapterId, nextOrderInTarget, now);
        }
        Lesson saved = lessonRepository.saveAndFlush(lesson);

        if (!targetChapterId.equals(previousChapterId)) {
            normalizeChapterLessonOrders(previousChapterId, now);
        }

        List<LessonResource> existingResources = lessonResourceRepository.findByLessonIdOrderByIdAsc(saved.getId());
        Set<String> newPublicIds = new HashSet<>();
        for (LessonResourceRequest item : request.resources()) {
            if (item.provider() == LessonResource.Provider.CLOUDINARY && item.providerPublicId() != null) {
                newPublicIds.add(item.providerPublicId());
            }
        }

        lessonResourceRepository.deleteByLessonId(saved.getId());
        lessonResourceRepository.flush();
        List<LessonResource> savedResources = saveResources(saved.getId(), request.resources());

        // Best-effort cleanup of replaced Cloudinary assets if no longer referenced.
        for (LessonResource old : existingResources) {
            if (old.getProvider() == LessonResource.Provider.CLOUDINARY
                    && old.getProviderPublicId() != null
                    && !newPublicIds.contains(old.getProviderPublicId())
                    && !lessonResourceRepository.existsByProviderPublicId(old.getProviderPublicId())) {
                cloudinaryMediaService.destroyResourceBestEffort(old);
            }
        }

        return toResponse(saved, savedResources);
    }

    @Transactional
    public LessonResponse duplicateLesson(String subject, Long courseId, Long lessonId) {
        Long teacherId = parseUserId(subject);
        loadEditableOwnedCourse(courseId, teacherId);

        Lesson source = loadLessonInCourse(courseId, lessonId);
        List<Lesson> siblings = lessonRepository.findByChapterIdOrderByDisplayOrderAscIdAsc(source.getChapterId());
        int sourceIdx = -1;
        for (int i = 0; i < siblings.size(); i += 1) {
            if (siblings.get(i).getId().equals(source.getId())) {
                sourceIdx = i;
                break;
            }
        }

        int insertIndex = sourceIdx >= 0 ? sourceIdx + 1 : siblings.size();
        String baseName = source.getLessonName();
        int maxBase = MAX_LESSON_NAME_LENGTH - DUPLICATE_SUFFIX.length();
        String clonedName = (baseName.length() > maxBase ? baseName.substring(0, maxBase) : baseName)
                + DUPLICATE_SUFFIX;

        Instant now = clock.instant();
        Lesson cloned = lessonRepository.saveAndFlush(new Lesson(
                source.getChapterId(),
                clonedName,
                insertIndex,
                source.getDescription(),
                source.isPreview(),
                now));

        // Rebuild contiguous displayOrder with cloned inserted immediately after source.
        List<Lesson> reordered = new ArrayList<>(siblings);
        reordered.add(Math.min(insertIndex, reordered.size()), cloned);
        for (int i = 0; i < reordered.size(); i += 1) {
            Lesson item = reordered.get(i);
            if (item.getDisplayOrder() != i) {
                item.moveTo(source.getChapterId(), i, now);
            }
        }
        lessonRepository.saveAllAndFlush(reordered);

        List<LessonResource> sourceResources = lessonResourceRepository.findByLessonIdOrderByIdAsc(source.getId());
        List<LessonResource> clonedResources = sourceResources.stream()
                .map(res -> new LessonResource(
                        cloned.getId(),
                        res.getMediaKind(),
                        res.getProvider(),
                        res.getProviderAssetId(),
                        res.getProviderPublicId(),
                        res.getSourceUrl(),
                        res.getFileName(),
                        res.getFileFormat(),
                        res.getFileSizeBytes()))
                .toList();
        List<LessonResource> savedResources = clonedResources.isEmpty()
                ? List.of()
                : lessonResourceRepository.saveAllAndFlush(clonedResources);

        return toResponse(cloned, savedResources);
    }

    @Transactional
    public void deleteLesson(String subject, Long courseId, Long lessonId) {
        Long teacherId = parseUserId(subject);
        loadEditableOwnedCourse(courseId, teacherId);

        Lesson lesson = loadLessonInCourse(courseId, lessonId);
        Long chapterId = lesson.getChapterId();
        List<LessonResource> removedResources = lessonResourceRepository.findByLessonIdOrderByIdAsc(lesson.getId());

        lessonResourceRepository.deleteByLessonId(lesson.getId());
        lessonResourceRepository.flush();
        lessonRepository.delete(lesson);
        lessonRepository.flush();

        normalizeChapterLessonOrders(chapterId, clock.instant());

        for (LessonResource resource : removedResources) {
            if (resource.getProvider() == LessonResource.Provider.CLOUDINARY
                    && resource.getProviderPublicId() != null
                    && !lessonResourceRepository.existsByProviderPublicId(resource.getProviderPublicId())) {
                cloudinaryMediaService.destroyResourceBestEffort(resource);
            }
        }
    }

    @Transactional
    public LessonResponse reorderLesson(
            String subject,
            Long courseId,
            Long lessonId,
            ReorderLessonRequest request) {
        Long teacherId = parseUserId(subject);
        loadEditableOwnedCourse(courseId, teacherId);

        Lesson moving = loadLessonInCourse(courseId, lessonId);
        Long sourceChapterId = moving.getChapterId();
        Long targetChapterId = request.targetChapterId();
        chapterRepository.findByIdAndCourseId(targetChapterId, courseId)
                .orElseThrow(ChapterNotFoundException::new);

        Instant now = clock.instant();

        if (sourceChapterId.equals(targetChapterId)) {
            List<Lesson> lessons = new ArrayList<>(
                    lessonRepository.findByChapterIdOrderByDisplayOrderAscIdAsc(sourceChapterId));
            int currentIdx = findIndexById(lessons, moving.getId());
            if (currentIdx >= 0) {
                Lesson removed = lessons.remove(currentIdx);
                int clampedIndex = Math.max(0, Math.min(request.targetIndex(), lessons.size()));
                lessons.add(clampedIndex, removed);
                for (int i = 0; i < lessons.size(); i += 1) {
                    Lesson item = lessons.get(i);
                    if (item.getDisplayOrder() != i) {
                        item.moveTo(sourceChapterId, i, now);
                    }
                }
                lessonRepository.saveAllAndFlush(lessons);
            }
        } else {
            List<Lesson> sourceLessons = new ArrayList<>(
                    lessonRepository.findByChapterIdOrderByDisplayOrderAscIdAsc(sourceChapterId));
            int currentIdx = findIndexById(sourceLessons, moving.getId());
            if (currentIdx >= 0) {
                sourceLessons.remove(currentIdx);
            }
            for (int i = 0; i < sourceLessons.size(); i += 1) {
                Lesson item = sourceLessons.get(i);
                if (item.getDisplayOrder() != i) {
                    item.moveTo(sourceChapterId, i, now);
                }
            }

            List<Lesson> targetLessons = new ArrayList<>(
                    lessonRepository.findByChapterIdOrderByDisplayOrderAscIdAsc(targetChapterId));
            int clampedIndex = Math.max(0, Math.min(request.targetIndex(), targetLessons.size()));
            targetLessons.add(clampedIndex, moving);
            for (int i = 0; i < targetLessons.size(); i += 1) {
                Lesson item = targetLessons.get(i);
                if (!targetChapterId.equals(item.getChapterId()) || item.getDisplayOrder() != i) {
                    item.moveTo(targetChapterId, i, now);
                }
            }

            lessonRepository.saveAllAndFlush(sourceLessons);
            lessonRepository.saveAllAndFlush(targetLessons);
        }

        List<LessonResource> resources = lessonResourceRepository.findByLessonIdOrderByIdAsc(moving.getId());
        return toResponse(moving, resources);
    }

    // --- Helpers ---

    private void validateResources(List<LessonResourceRequest> resources) {
        int videoCount = 0;
        for (LessonResourceRequest item : resources) {
            if (item.mediaKind() == LessonResource.MediaKind.VIDEO) {
                videoCount += 1;
                if (videoCount > 1) {
                    throw new InvalidLessonResourceException("Each lesson can have at most one VIDEO resource");
                }
            } else if (item.provider() == LessonResource.Provider.YOUTUBE) {
                throw new InvalidLessonResourceException("YOUTUBE provider is only valid for VIDEO resources");
            }
            validateHttpUrl(item.sourceUrl());
        }
    }

    private void validateHttpUrl(String rawUrl) {
        try {
            URI uri = URI.create(rawUrl);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            if ((!"http".equals(scheme) && !"https".equals(scheme)) || uri.getHost() == null) {
                throw new InvalidLessonResourceException("Resource sourceUrl must be a valid http(s) URL");
            }
        } catch (IllegalArgumentException ex) {
            throw new InvalidLessonResourceException("Resource sourceUrl must be a valid http(s) URL");
        }
    }

    private List<LessonResource> saveResources(Long lessonId, List<LessonResourceRequest> requests) {
        if (requests.isEmpty()) {
            return List.of();
        }
        List<LessonResource> entities = requests.stream()
                .map(req -> new LessonResource(
                        lessonId,
                        req.mediaKind(),
                        req.provider(),
                        req.providerAssetId(),
                        req.providerPublicId(),
                        req.sourceUrl(),
                        req.fileName(),
                        req.fileFormat(),
                        req.fileSizeBytes()))
                .toList();
        return lessonResourceRepository.saveAllAndFlush(entities);
    }

    private void normalizeChapterLessonOrders(Long chapterId, Instant now) {
        List<Lesson> remaining = lessonRepository.findByChapterIdOrderByDisplayOrderAscIdAsc(chapterId);
        for (int i = 0; i < remaining.size(); i += 1) {
            Lesson item = remaining.get(i);
            if (item.getDisplayOrder() != i) {
                item.moveTo(chapterId, i, now);
            }
        }
        lessonRepository.saveAllAndFlush(remaining);
    }

    private int findIndexById(List<Lesson> lessons, Long lessonId) {
        for (int i = 0; i < lessons.size(); i += 1) {
            if (lessons.get(i).getId().equals(lessonId)) {
                return i;
            }
        }
        return -1;
    }

    private Lesson loadLessonInCourse(Long courseId, Long lessonId) {
        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(LessonNotFoundException::new);
        boolean belongsToCourse = chapterRepository.findByIdAndCourseId(lesson.getChapterId(), courseId).isPresent();
        if (!belongsToCourse) {
            throw new LessonNotFoundException();
        }
        return lesson;
    }

    private Course loadOwnedCourse(Long courseId, Long teacherId) {
        return courseRepository.findByIdAndTeacherId(courseId, teacherId)
                .orElseThrow(CourseNotFoundException::new);
    }

    private Course loadEditableOwnedCourse(Long courseId, Long teacherId) {
        Course course = loadOwnedCourse(courseId, teacherId);
        if (course.getStatus() == Course.Status.PENDING) {
            throw new InvalidCourseStateException("Cannot modify lessons while course is pending review");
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

    private LessonResponse toResponse(Lesson lesson, List<LessonResource> resources) {
        List<LessonResourceResponse> resourceDtos = resources.stream()
                .map(TeacherChapterService::toResourceResponse)
                .toList();
        return TeacherChapterService.toLessonResponse(lesson, resourceDtos);
    }
}
