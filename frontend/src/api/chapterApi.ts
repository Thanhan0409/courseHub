import type {
  ChapterRequestDto,
  ChapterResponseDto,
  CloudinaryUploadSignatureRequestDto,
  CloudinaryUploadSignatureResponseDto,
  CourseChaptersResponseDto,
  LessonRequestDto,
  LessonResponseDto,
  ReorderChaptersRequestDto,
  ReorderLessonRequestDto,
} from '../dtos/chapter.dto'
import { requestJson } from './httpClient'

export const chapterApi = {
  getCourseChapters(courseId: number, accessToken: string) {
    return requestJson<CourseChaptersResponseDto>(`/api/courses/teacher/${courseId}/chapters`, {
      method: 'GET',
      accessToken,
    })
  },

  createChapter(courseId: number, request: ChapterRequestDto, accessToken: string) {
    return requestJson<ChapterResponseDto>(`/api/courses/teacher/${courseId}/chapters`, {
      method: 'POST',
      body: request,
      accessToken,
    })
  },

  updateChapter(
    courseId: number,
    chapterId: number,
    request: ChapterRequestDto,
    accessToken: string,
  ) {
    return requestJson<ChapterResponseDto>(
      `/api/courses/teacher/${courseId}/chapters/${chapterId}`,
      {
        method: 'PUT',
        body: request,
        accessToken,
      },
    )
  },

  deleteChapter(courseId: number, chapterId: number, accessToken: string) {
    return requestJson<void>(`/api/courses/teacher/${courseId}/chapters/${chapterId}`, {
      method: 'DELETE',
      accessToken,
    })
  },

  reorderChapters(courseId: number, request: ReorderChaptersRequestDto, accessToken: string) {
    return requestJson<CourseChaptersResponseDto>(
      `/api/courses/teacher/${courseId}/chapters/reorder`,
      {
        method: 'PUT',
        body: request,
        accessToken,
      },
    )
  },

  getLesson(courseId: number, lessonId: number, accessToken: string) {
    return requestJson<LessonResponseDto>(`/api/courses/teacher/${courseId}/lessons/${lessonId}`, {
      method: 'GET',
      accessToken,
    })
  },

  createLesson(
    courseId: number,
    chapterId: number,
    request: LessonRequestDto,
    accessToken: string,
  ) {
    return requestJson<LessonResponseDto>(
      `/api/courses/teacher/${courseId}/chapters/${chapterId}/lessons`,
      {
        method: 'POST',
        body: request,
        accessToken,
      },
    )
  },

  updateLesson(
    courseId: number,
    lessonId: number,
    request: LessonRequestDto,
    accessToken: string,
  ) {
    return requestJson<LessonResponseDto>(`/api/courses/teacher/${courseId}/lessons/${lessonId}`, {
      method: 'PUT',
      body: request,
      accessToken,
    })
  },

  duplicateLesson(courseId: number, lessonId: number, accessToken: string) {
    return requestJson<LessonResponseDto>(
      `/api/courses/teacher/${courseId}/lessons/${lessonId}/duplicate`,
      {
        method: 'POST',
        accessToken,
      },
    )
  },

  deleteLesson(courseId: number, lessonId: number, accessToken: string) {
    return requestJson<void>(`/api/courses/teacher/${courseId}/lessons/${lessonId}`, {
      method: 'DELETE',
      accessToken,
    })
  },

  reorderLesson(
    courseId: number,
    lessonId: number,
    request: ReorderLessonRequestDto,
    accessToken: string,
  ) {
    return requestJson<LessonResponseDto>(
      `/api/courses/teacher/${courseId}/lessons/${lessonId}/reorder`,
      {
        method: 'PUT',
        body: request,
        accessToken,
      },
    )
  },

  createUploadSignature(
    courseId: number,
    request: CloudinaryUploadSignatureRequestDto,
    accessToken: string,
  ) {
    return requestJson<CloudinaryUploadSignatureResponseDto>(
      `/api/courses/teacher/${courseId}/media/upload-signature`,
      {
        method: 'POST',
        body: request,
        accessToken,
      },
    )
  },
}
