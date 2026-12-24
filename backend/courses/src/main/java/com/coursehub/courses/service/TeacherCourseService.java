package com.coursehub.courses.service;

import com.coursehub.courses.dto.CategoryResponse;
import com.coursehub.courses.dto.CourseRequest;
import com.coursehub.courses.dto.CourseResponse;
import com.coursehub.courses.dto.CourseReviewResponse;
import com.coursehub.courses.dto.TeacherCoursePageResponse;
import com.coursehub.courses.dto.TeacherCourseSummaryResponse;
import com.coursehub.courses.dto.ThumbnailRequest;
import com.coursehub.courses.dto.ThumbnailResponse;
import com.coursehub.courses.exception.CourseNotFoundException;
import com.coursehub.courses.exception.InvalidCategoryException;
import com.coursehub.courses.exception.InvalidCourseStateException;
import com.coursehub.courses.model.Category;
import com.coursehub.courses.model.Chapter;
import com.coursehub.courses.model.Course;
import com.coursehub.courses.model.CourseCategory;
import com.coursehub.courses.model.CourseReview;
import com.coursehub.courses.model.CourseThumbnail;
import com.coursehub.courses.model.Lesson;
import com.coursehub.courses.model.LessonResource;
import com.coursehub.courses.repository.CategoryRepository;
import com.coursehub.courses.repository.ChapterRepository;
import com.coursehub.courses.repository.CourseCategoryRepository;
import com.coursehub.courses.repository.CourseRepository;
import com.coursehub.courses.repository.CourseReviewRepository;
import com.coursehub.courses.repository.CourseThumbnailRepository;
import com.coursehub.courses.repository.LessonRepository;
import com.coursehub.courses.repository.LessonResourceRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TeacherCourseService {

    public static final long MIN_LESSONS_FOR_REVIEW = 2L;

    private final CourseRepository courseRepository;
    private final CategoryRepository categoryRepository;
    private final CourseCategoryRepository courseCategoryRepository;
    private final CourseThumbnailRepository courseThumbnailRepository;
    private final CourseReviewRepository courseReviewRepository;
    private final ChapterRepository chapterRepository;
    private final LessonRepository lessonRepository;
    private final LessonResourceRepository lessonResourceRepository;
    private final CloudinaryMediaService cloudinaryMediaService;
    private final Clock clock;

    public TeacherCourseService(
            CourseRepository courseRepository,
            CategoryRepository categoryRepository,
            CourseCategoryRepository courseCategoryRepository,
            CourseThumbnailRepository courseThumbnailRepository,
            CourseReviewRepository courseReviewRepository,
            ChapterRepository chapterRepository,
            LessonRepository lessonRepository,
            LessonResourceRepository lessonResourceRepository,
            CloudinaryMediaService cloudinaryMediaService,
            Clock clock) {
        this.courseRepository = courseRepository;
        this.categoryRepository = categoryRepository;
        this.courseCategoryRepository = courseCategoryRepository;
        this.courseThumbnailRepository = courseThumbnailRepository;
        this.courseReviewRepository = courseReviewRepository;
        this.chapterRepository = chapterRepository;
        this.lessonRepository = lessonRepository;
        this.lessonResourceRepository = lessonResourceRepository;
        this.cloudinaryMediaService = cloudinaryMediaService;
        this.clock = clock;
    }

    @Transactional
    public CourseResponse createCourse(String subject, CourseRequest request) {
        Long teacherId = parseUserId(subject);
        List<Category> categories = resolveValidCategories(request.categoryIds());

        Instant now = clock.instant();
        Course saved = courseRepository.saveAndFlush(new Course(
                request.courseName(),
                request.description(),
                request.price(),
                teacherId,
                now));

        List<CourseCategory> links = categories.stream()
                .map(category -> new CourseCategory(saved.getId(), category.getId()))
                .toList();
        courseCategoryRepository.saveAll(links);

        CourseThumbnail thumbnail = saveOrDeleteThumbnail(saved.getId(), request.thumbnail());
        return toCourseResponse(saved, 0L, categories, thumbnail, null);
    }

    @Transactional(readOnly = true)
    public TeacherCoursePageResponse listMyCourses(
            String subject,
            String query,
            Course.Status status,
            String sortParam,
            int page,
            int size) {
        Long teacherId = parseUserId(subject);
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 50);

        Specification<Course> spec = (root, criteriaQuery, cb) -> cb.equal(root.get("teacherId"), teacherId);
        if (status != null) {
            spec = spec.and((root, criteriaQuery, cb) -> cb.equal(root.get("status"), status));
        }
        if (query != null && !query.isBlank()) {
            String pattern = "%" + query.trim().toLowerCase(Locale.ROOT) + "%";
            spec = spec.and((root, criteriaQuery, cb) -> cb.like(cb.lower(root.get("courseName")), pattern));
        }

        Page<Course> coursePage = courseRepository.findAll(
                spec, PageRequest.of(safePage, safeSize, resolveSort(sortParam)));
        List<CourseResponse> items = mapCoursesBatch(coursePage.getContent());
        TeacherCourseSummaryResponse summary = buildSummary(teacherId);

        return new TeacherCoursePageResponse(
                items,
                coursePage.getNumber(),
                coursePage.getSize(),
                coursePage.getTotalElements(),
                coursePage.getTotalPages(),
                summary);
    }

    @Transactional(readOnly = true)
    public CourseResponse getMyCourse(String subject, Long courseId) {
        Long teacherId = parseUserId(subject);
        Course course = loadOwnedCourse(courseId, teacherId);
        return loadSingleCourseResponse(course);
    }

    @Transactional
    public CourseResponse updateCourse(String subject, Long courseId, CourseRequest request) {
        Long teacherId = parseUserId(subject);
        Course course = loadOwnedCourse(courseId, teacherId);

        if (course.getStatus() == Course.Status.PENDING) {
            throw new InvalidCourseStateException("Cannot edit a course while it is pending review");
        }

        List<Category> categories = resolveValidCategories(request.categoryIds());
        course.updateDetails(request.courseName(), request.description(), request.price(), clock.instant());

        // BẮT BUỘC flush() lệnh DELETE trước khi INSERT lại để không đụng UX_COURSE_CATEGORY_PAIR trên Oracle!
        courseCategoryRepository.deleteByCourseId(courseId);
        courseCategoryRepository.flush();

        List<CourseCategory> newLinks = categories.stream()
                .map(category -> new CourseCategory(courseId, category.getId()))
                .toList();
        courseCategoryRepository.saveAll(newLinks);

        CourseThumbnail thumbnail = saveOrDeleteThumbnail(courseId, request.thumbnail());
        CourseReview latestReview = courseReviewRepository
                .findTopByCourseIdOrderBySubmittedAtDescIdDesc(courseId)
                .orElse(null);
        long lessonCount = lessonRepository.countByCourseId(courseId);

        return toCourseResponse(course, lessonCount, categories, thumbnail, latestReview);
    }

    @Transactional
    public void deleteCourse(String subject, Long courseId) {
        Long teacherId = parseUserId(subject);
        Course course = loadOwnedCourse(courseId, teacherId);

        if (course.getStatus() != Course.Status.DRAFT) {
            throw new InvalidCourseStateException("Only DRAFT courses can be deleted");
        }

        // Xóa bảng con (LessonResource -> Lesson -> Chapter -> Category/Review/Thumbnail) trước vì Oracle FK không bật ON DELETE CASCADE
        List<Chapter> chapters = chapterRepository.findByCourseIdOrderByDisplayOrderAscIdAsc(courseId);
        List<Long> chapterIds = chapters.stream().map(Chapter::getId).toList();
        List<LessonResource> removedResources = List.of();
        if (!chapterIds.isEmpty()) {
            List<Lesson> lessons = lessonRepository.findByChapterIdInOrderByDisplayOrderAscIdAsc(chapterIds);
            List<Long> lessonIds = lessons.stream().map(Lesson::getId).toList();
            if (!lessonIds.isEmpty()) {
                removedResources = lessonResourceRepository.findByLessonIdInOrderByIdAsc(lessonIds);
                lessonResourceRepository.deleteByLessonIdIn(lessonIds);
                lessonResourceRepository.flush();
                lessonRepository.deleteByChapterIdIn(chapterIds);
                lessonRepository.flush();
            }
            chapterRepository.deleteByCourseId(courseId);
            chapterRepository.flush();
        }

        courseCategoryRepository.deleteByCourseId(courseId);
        courseReviewRepository.deleteByCourseId(courseId);
        if (courseThumbnailRepository.existsById(courseId)) {
            courseThumbnailRepository.deleteById(courseId);
        }
        courseCategoryRepository.flush();
        courseRepository.delete(course);

        for (LessonResource resource : removedResources) {
            if (resource.getProvider() == LessonResource.Provider.CLOUDINARY
                    && resource.getProviderPublicId() != null
                    && !lessonResourceRepository.existsByProviderPublicId(resource.getProviderPublicId())) {
                cloudinaryMediaService.destroyResourceBestEffort(resource);
            }
        }
    }

    @Transactional
    public CourseResponse submitForReview(String subject, Long courseId) {
        Long teacherId = parseUserId(subject);
        Course course = loadOwnedCourse(courseId, teacherId);

        if (course.getStatus() != Course.Status.DRAFT && course.getStatus() != Course.Status.REJECTED) {
            throw new InvalidCourseStateException("Only DRAFT or REJECTED courses can be submitted for review");
        }
        if (course.getDescription() == null || course.getDescription().isBlank()) {
            throw new InvalidCourseStateException("Course description is required before submitting for review");
        }
        if (courseCategoryRepository.findByCourseId(courseId).isEmpty()) {
            throw new InvalidCourseStateException("Course must have at least one category before submitting for review");
        }
        long lessonCount = lessonRepository.countByCourseId(courseId);
        if (lessonCount < MIN_LESSONS_FOR_REVIEW) {
            throw new InvalidCourseStateException(
                    "Course must have at least " + MIN_LESSONS_FOR_REVIEW + " lessons before submitting for review");
        }

        Instant now = clock.instant();
        course.changeStatus(Course.Status.PENDING, now);
        courseReviewRepository.saveAndFlush(CourseReview.submitted(courseId, teacherId, now));

        return loadSingleCourseResponse(course);
    }

    @Transactional
    public CourseResponse hideCourse(String subject, Long courseId) {
        Long teacherId = parseUserId(subject);
        Course course = loadOwnedCourse(courseId, teacherId);

        if (course.getStatus() != Course.Status.PUBLISHED) {
            throw new InvalidCourseStateException("Only PUBLISHED courses can be hidden");
        }

        course.changeStatus(Course.Status.HIDDEN, clock.instant());
        return loadSingleCourseResponse(course);
    }

    @Transactional
    public CourseResponse unhideCourse(String subject, Long courseId) {
        Long teacherId = parseUserId(subject);
        Course course = loadOwnedCourse(courseId, teacherId);

        if (course.getStatus() != Course.Status.HIDDEN) {
            throw new InvalidCourseStateException("Only HIDDEN courses can be republished");
        }

        course.changeStatus(Course.Status.PUBLISHED, clock.instant());
        return loadSingleCourseResponse(course);
    }

    // --- Helper methods ---

    protected Course loadOwnedCourse(Long courseId, Long teacherId) {
        return courseRepository.findByIdAndTeacherId(courseId, teacherId)
                .orElseThrow(CourseNotFoundException::new);
    }

    protected Long parseUserId(String subject) {
        if (subject == null) {
            throw new CourseNotFoundException();
        }
        try {
            return Long.parseLong(subject);
        } catch (NumberFormatException exception) {
            throw new CourseNotFoundException();
        }
    }

    protected CourseResponse loadSingleCourseResponse(Course course) {
        List<Long> categoryIds = courseCategoryRepository.findByCourseId(course.getId()).stream()
                .map(CourseCategory::getCategoryId)
                .toList();
        List<Category> categories = categoryIds.isEmpty()
                ? List.of()
                : categoryRepository.findAllById(categoryIds);
        CourseThumbnail thumbnail = courseThumbnailRepository.findById(course.getId()).orElse(null);
        CourseReview latestReview = courseReviewRepository
                .findTopByCourseIdOrderBySubmittedAtDescIdDesc(course.getId())
                .orElse(null);
        long lessonCount = lessonRepository.countByCourseId(course.getId());
        return toCourseResponse(course, lessonCount, categories, thumbnail, latestReview);
    }

    private List<Category> resolveValidCategories(List<Long> rawCategoryIds) {
        Set<Long> uniqueIds = new LinkedHashSet<>(rawCategoryIds);
        List<Category> found = categoryRepository.findAllById(uniqueIds);
        if (found.size() != uniqueIds.size()) {
            throw new InvalidCategoryException("One or more categoryIds do not exist");
        }
        Map<Long, Category> byId = new LinkedHashMap<>();
        found.forEach(c -> byId.put(c.getId(), c));
        return uniqueIds.stream().map(byId::get).toList();
    }

    private CourseThumbnail saveOrDeleteThumbnail(Long courseId, ThumbnailRequest request) {
        if (request == null) {
            if (courseThumbnailRepository.existsById(courseId)) {
                courseThumbnailRepository.deleteById(courseId);
            }
            return null;
        }
        return courseThumbnailRepository.save(new CourseThumbnail(
                courseId,
                request.provider(),
                request.sourceUrl(),
                request.providerAssetId(),
                request.providerPublicId(),
                request.fileFormat(),
                request.fileSizeBytes()));
    }

    private Sort resolveSort(String sortParam) {
        if (sortParam == null) {
            return Sort.by(Sort.Direction.DESC, "updatedDate", "id");
        }
        return switch (sortParam.trim().toLowerCase(Locale.ROOT)) {
            case "updated_asc" -> Sort.by(Sort.Direction.ASC, "updatedDate", "id");
            case "name_asc" -> Sort.by(Sort.Direction.ASC, "courseName", "id");
            default -> Sort.by(Sort.Direction.DESC, "updatedDate", "id");
        };
    }

    private List<CourseResponse> mapCoursesBatch(List<Course> courses) {
        if (courses.isEmpty()) {
            return List.of();
        }
        List<Long> courseIds = courses.stream().map(Course::getId).toList();

        List<CourseCategory> allLinks = courseCategoryRepository.findByCourseIdIn(courseIds);
        Set<Long> allCategoryIds = new LinkedHashSet<>();
        Map<Long, List<Long>> categoryIdsByCourse = new HashMap<>();
        for (CourseCategory link : allLinks) {
            allCategoryIds.add(link.getCategoryId());
            categoryIdsByCourse.computeIfAbsent(link.getCourseId(), k -> new ArrayList<>())
                    .add(link.getCategoryId());
        }

        Map<Long, Category> categoriesById = new HashMap<>();
        if (!allCategoryIds.isEmpty()) {
            categoryRepository.findAllById(allCategoryIds)
                    .forEach(c -> categoriesById.put(c.getId(), c));
        }

        Map<Long, CourseThumbnail> thumbnailsByCourse = new HashMap<>();
        courseThumbnailRepository.findByCourseIdIn(courseIds)
                .forEach(t -> thumbnailsByCourse.put(t.getCourseId(), t));

        Map<Long, CourseReview> latestReviewsByCourse = new HashMap<>();
        for (CourseReview review : courseReviewRepository.findByCourseIdInOrderBySubmittedAtDescIdDesc(courseIds)) {
            latestReviewsByCourse.putIfAbsent(review.getCourseId(), review);
        }

        Map<Long, Long> lessonCountByCourse = new HashMap<>();
        for (LessonRepository.CourseLessonCount row : lessonRepository.countByCourseIdIn(courseIds)) {
            lessonCountByCourse.put(row.getCourseId(), row.getTotal());
        }

        return courses.stream().map(course -> {
            List<Category> courseCategories = categoryIdsByCourse.getOrDefault(course.getId(), List.of())
                    .stream()
                    .map(categoriesById::get)
                    .filter(c -> c != null)
                    .toList();
            return toCourseResponse(
                    course,
                    lessonCountByCourse.getOrDefault(course.getId(), 0L),
                    courseCategories,
                    thumbnailsByCourse.get(course.getId()),
                    latestReviewsByCourse.get(course.getId()));
        }).toList();
    }

    private TeacherCourseSummaryResponse buildSummary(Long teacherId) {
        long draft = 0, pending = 0, published = 0, rejected = 0, hidden = 0;
        for (CourseRepository.StatusCount row : courseRepository.countByStatusForTeacher(teacherId)) {
            switch (row.getStatus()) {
                case DRAFT -> draft = row.getTotal();
                case PENDING -> pending = row.getTotal();
                case PUBLISHED -> published = row.getTotal();
                case REJECTED -> rejected = row.getTotal();
                case HIDDEN -> hidden = row.getTotal();
            }
        }
        long total = draft + pending + published + rejected + hidden;
        return new TeacherCourseSummaryResponse(total, draft, pending, published, rejected, hidden);
    }

    private CourseResponse toCourseResponse(
            Course course,
            long lessonCount,
            List<Category> categories,
            CourseThumbnail thumbnail,
            CourseReview latestReview) {
        List<CategoryResponse> categoryDtos = categories.stream()
                .map(c -> new CategoryResponse(c.getId(), c.getName(), c.getDescription()))
                .toList();

        ThumbnailResponse thumbnailDto = thumbnail == null ? null : new ThumbnailResponse(
                thumbnail.getProvider().name(),
                thumbnail.getSourceUrl(),
                thumbnail.getProviderAssetId(),
                thumbnail.getProviderPublicId(),
                thumbnail.getFileFormat(),
                thumbnail.getFileSizeBytes());

        CourseReviewResponse reviewDto = latestReview == null ? null : new CourseReviewResponse(
                latestReview.getId(),
                latestReview.getReviewStatus().name(),
                latestReview.getReviewNote(),
                latestReview.getSubmittedAt(),
                latestReview.getReviewedAt());

        return new CourseResponse(
                course.getId(),
                course.getCourseName(),
                course.getDescription(),
                course.getPrice(),
                course.getStatus().name(),
                course.getTeacherId(),
                course.getCreatedDate(),
                course.getUpdatedDate(),
                lessonCount,
                categoryDtos,
                thumbnailDto,
                reviewDto);
    }
}