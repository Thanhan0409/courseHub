import type {
  CategoryResponseDto,
  CourseRequestDto,
  CourseResponseDto,
  CourseReviewResponseDto,
  CourseSortDto,
  CourseStatusDto,
  TeacherCoursePageDto,
  TeacherCourseSummaryDto,
  ThumbnailResponseDto,
} from '../dtos/course.dto'
import type {
  Course,
  CourseAccent,
  CourseCategory,
  CourseFormInput,
  CourseReview,
  CourseSort,
  CourseStatus,
  CourseStatusFilter,
  CourseSummary,
  CourseThumbnail,
  TeacherCoursePage,
} from '../models/course'

const ACCENTS: readonly CourseAccent[] = ['art', 'code', 'brand', 'time', 'photo', 'content']

const STATUS_TO_LABEL: Record<CourseStatusDto, CourseStatus> = {
  DRAFT: 'Bản nháp',
  PENDING: 'Chờ duyệt',
  PUBLISHED: 'Đã xuất bản',
  REJECTED: 'Bị từ chối',
  HIDDEN: 'Đã ẩn',
}

const LABEL_TO_STATUS: Record<CourseStatus, CourseStatusDto> = {
  'Bản nháp': 'DRAFT',
  'Chờ duyệt': 'PENDING',
  'Đã xuất bản': 'PUBLISHED',
  'Bị từ chối': 'REJECTED',
  'Đã ẩn': 'HIDDEN',
}

const SORT_TO_DTO: Record<CourseSort, CourseSortDto> = {
  'Mới cập nhật': 'updated_desc',
  'Cũ nhất': 'updated_asc',
  'Tên A–Z': 'name_asc',
}

export function toCourseStatus(code: CourseStatusDto): CourseStatus {
  return STATUS_TO_LABEL[code]
}

export function toCourseStatusDto(filter: CourseStatusFilter): CourseStatusDto | undefined {
  if (filter === 'Tất cả trạng thái') return undefined
  return LABEL_TO_STATUS[filter]
}

export function toCourseSortDto(sort: CourseSort): CourseSortDto {
  return SORT_TO_DTO[sort]
}

export function toCategory(dto: CategoryResponseDto): CourseCategory {
  return {
    id: dto.id,
    name: dto.name,
    description: dto.description,
  }
}

function toThumbnail(dto: ThumbnailResponseDto | null): CourseThumbnail | null {
  if (!dto) return null
  return {
    provider: dto.provider,
    sourceUrl: dto.sourceUrl,
    providerAssetId: dto.providerAssetId,
    providerPublicId: dto.providerPublicId,
    fileFormat: dto.fileFormat,
    fileSizeBytes: dto.fileSizeBytes,
  }
}

function toReview(dto: CourseReviewResponseDto | null): CourseReview | null {
  if (!dto) return null
  return {
    id: dto.id,
    reviewStatus: dto.reviewStatus,
    reviewNote: dto.reviewNote,
    submittedAt: dto.submittedAt,
    reviewedAt: dto.reviewedAt,
  }
}

export function toCourse(dto: CourseResponseDto): Course {
  const categories = (dto.categories ?? []).map(toCategory)
  const latestReview = toReview(dto.latestReview)
  const accent = ACCENTS[Math.abs(dto.id) % ACCENTS.length] ?? 'brand'

  return {
    id: dto.id,
    title: dto.courseName,
    description: dto.description ?? '',
    category: categories.length ? categories.map(item => item.name).join(', ') : 'Chưa phân loại',
    categories,
    categoryIds: categories.map(item => item.id),
    price: dto.price,
    students: 0,
    status: toCourseStatus(dto.status),
    statusCode: dto.status,
    teacherId: dto.teacherId,
    createdAt: dto.createdDate,
    updatedAt: dto.updatedDate,
    lessonCount: Number.isFinite(dto.lessonCount) ? dto.lessonCount : 0,
    accent,
    thumbnail: toThumbnail(dto.thumbnail),
    latestReview,
    review: latestReview?.reviewNote ?? undefined,
  }
}

export function toCourseSummary(dto: TeacherCourseSummaryDto): CourseSummary {
  return {
    total: dto.total,
    draft: dto.draft,
    pending: dto.pending,
    published: dto.published,
    rejected: dto.rejected,
    hidden: dto.hidden,
  }
}

export function toTeacherCoursePage(dto: TeacherCoursePageDto): TeacherCoursePage {
  return {
    items: (dto.items ?? []).map(toCourse),
    page: dto.page + 1,
    size: dto.size,
    totalItems: dto.totalItems,
    totalPages: Math.max(1, dto.totalPages),
    summary: toCourseSummary(dto.summary),
  }
}

export function toCourseRequestDto(input: CourseFormInput): CourseRequestDto {
  const trimmedDescription = input.description.trim()
  const trimmedThumbnailUrl = input.thumbnailUrl.trim()

  return {
    courseName: input.title.trim(),
    description: trimmedDescription || null,
    price: Math.max(0, Math.round(Number(input.price) || 0)),
    categoryIds: [...new Set(input.categoryIds)],
    thumbnail: trimmedThumbnailUrl
      ? {
          provider: 'EXTERNAL',
          sourceUrl: trimmedThumbnailUrl,
        }
      : null,
  }
}
