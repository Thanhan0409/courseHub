import type {
  ChapterRequestDto,
  ChapterResponseDto,
  CloudinaryUploadSignatureResponseDto,
  CourseChaptersResponseDto,
  CourseChaptersStatsDto,
  LessonRequestDto,
  LessonResourceRequestDto,
  LessonResourceResponseDto,
  LessonResponseDto,
} from '../dtos/chapter.dto'
import type {
  Chapter,
  ChapterFormInput,
  CloudinaryUploadSignature,
  CourseChaptersData,
  CourseChapterStats,
  Lesson,
  LessonFormInput,
  LessonResource,
  LessonResourceInput,
} from '../models/chapter'

export function toLessonResource(dto: LessonResourceResponseDto): LessonResource {
  return {
    id: dto.id,
    lessonId: dto.lessonId,
    mediaKind: dto.mediaKind,
    provider: dto.provider,
    providerAssetId: dto.providerAssetId ?? null,
    providerPublicId: dto.providerPublicId ?? null,
    sourceUrl: dto.sourceUrl,
    fileName: dto.fileName,
    fileFormat: dto.fileFormat ?? null,
    fileSizeBytes: dto.fileSizeBytes ?? null,
  }
}

export function toLesson(dto: LessonResponseDto): Lesson {
  return {
    id: dto.id,
    chapterId: dto.chapterId,
    lessonName: dto.lessonName,
    displayOrder: dto.displayOrder,
    description: dto.description ?? '',
    isPreview: Boolean(dto.isPreview),
    resources: (dto.resources ?? []).map(toLessonResource),
    createdAt: dto.createdAt,
    updatedAt: dto.updatedAt,
  }
}

export function toChapter(dto: ChapterResponseDto): Chapter {
  return {
    id: dto.id,
    courseId: dto.courseId,
    chapterName: dto.chapterName,
    displayOrder: dto.displayOrder,
    lessons: (dto.lessons ?? []).map(toLesson),
    createdAt: dto.createdAt,
    updatedAt: dto.updatedAt,
  }
}

export function toCourseChapterStats(dto: CourseChaptersStatsDto): CourseChapterStats {
  return {
    chapterCount: dto.chapterCount,
    lessonCount: dto.lessonCount,
    videoCount: dto.videoCount,
    documentCount: dto.documentCount,
    previewCount: dto.previewCount,
  }
}

export function toCourseChaptersData(dto: CourseChaptersResponseDto): CourseChaptersData {
  return {
    courseId: dto.courseId,
    stats: toCourseChapterStats(dto.stats),
    chapters: (dto.chapters ?? []).map(toChapter),
  }
}

export function toChapterRequestDto(input: ChapterFormInput): ChapterRequestDto {
  return {
    chapterName: input.chapterName.trim(),
  }
}

export function toLessonResourceRequestDto(input: LessonResourceInput): LessonResourceRequestDto {
  return {
    mediaKind: input.mediaKind,
    provider: input.provider,
    providerAssetId: input.providerAssetId?.trim() || null,
    providerPublicId: input.providerPublicId?.trim() || null,
    sourceUrl: input.sourceUrl.trim(),
    fileName: input.fileName.trim(),
    fileFormat: input.fileFormat?.trim() || null,
    fileSizeBytes: input.fileSizeBytes ?? null,
  }
}

export function toLessonRequestDto(input: LessonFormInput, includeChapterId = false): LessonRequestDto {
  const trimmedDescription = input.description.trim()
  const resources: LessonResourceRequestDto[] = []

  if (input.videoResource) {
    resources.push(toLessonResourceRequestDto(input.videoResource))
  }
  for (const doc of input.documentResources) {
    resources.push(toLessonResourceRequestDto(doc))
  }

  return {
    ...(includeChapterId ? { chapterId: input.chapterId } : {}),
    lessonName: input.lessonName.trim(),
    description: trimmedDescription || null,
    isPreview: Boolean(input.isPreview),
    resources,
  }
}

export function toCloudinaryUploadSignature(
  dto: CloudinaryUploadSignatureResponseDto,
): CloudinaryUploadSignature {
  return {
    cloudName: dto.cloudName,
    apiKey: dto.apiKey,
    timestamp: dto.timestamp,
    folder: dto.folder,
    resourceType: dto.resourceType,
    signature: dto.signature,
    uploadUrl: dto.uploadUrl,
    maxFileSizeBytes: dto.maxFileSizeBytes,
  }
}
