import { chapterApi } from '../api/chapterApi'
import {
  toChapter,
  toChapterRequestDto,
  toCloudinaryUploadSignature,
  toCourseChaptersData,
  toLesson,
  toLessonRequestDto,
} from '../mappers/chapterMapper'
import type {
  Chapter,
  ChapterFormInput,
  CloudinaryUploadPurpose,
  CloudinaryUploadSignature,
  CourseChaptersData,
  Lesson,
  LessonFormInput,
} from '../models/chapter'

export const chapterService = {
  async getCourseChapters(courseId: number, accessToken: string): Promise<CourseChaptersData> {
    const response = await chapterApi.getCourseChapters(courseId, accessToken)
    return toCourseChaptersData(response)
  },

  async createChapter(
    courseId: number,
    input: ChapterFormInput,
    accessToken: string,
  ): Promise<Chapter> {
    const response = await chapterApi.createChapter(
      courseId,
      toChapterRequestDto(input),
      accessToken,
    )
    return toChapter(response)
  },

  async updateChapter(
    courseId: number,
    chapterId: number,
    input: ChapterFormInput,
    accessToken: string,
  ): Promise<Chapter> {
    const response = await chapterApi.updateChapter(
      courseId,
      chapterId,
      toChapterRequestDto(input),
      accessToken,
    )
    return toChapter(response)
  },

  async deleteChapter(courseId: number, chapterId: number, accessToken: string): Promise<void> {
    await chapterApi.deleteChapter(courseId, chapterId, accessToken)
  },

  async reorderChapters(
    courseId: number,
    orderedChapterIds: number[],
    accessToken: string,
  ): Promise<CourseChaptersData> {
    const response = await chapterApi.reorderChapters(
      courseId,
      { orderedChapterIds },
      accessToken,
    )
    return toCourseChaptersData(response)
  },

  async getLesson(courseId: number, lessonId: number, accessToken: string): Promise<Lesson> {
    const response = await chapterApi.getLesson(courseId, lessonId, accessToken)
    return toLesson(response)
  },

  async createLesson(
    courseId: number,
    input: LessonFormInput,
    accessToken: string,
  ): Promise<Lesson> {
    const response = await chapterApi.createLesson(
      courseId,
      input.chapterId,
      toLessonRequestDto(input, false),
      accessToken,
    )
    return toLesson(response)
  },

  async updateLesson(
    courseId: number,
    lessonId: number,
    input: LessonFormInput,
    accessToken: string,
  ): Promise<Lesson> {
    const response = await chapterApi.updateLesson(
      courseId,
      lessonId,
      toLessonRequestDto(input, true),
      accessToken,
    )
    return toLesson(response)
  },

  async duplicateLesson(courseId: number, lessonId: number, accessToken: string): Promise<Lesson> {
    const response = await chapterApi.duplicateLesson(courseId, lessonId, accessToken)
    return toLesson(response)
  },

  async deleteLesson(courseId: number, lessonId: number, accessToken: string): Promise<void> {
    await chapterApi.deleteLesson(courseId, lessonId, accessToken)
  },

  async reorderLesson(
    courseId: number,
    lessonId: number,
    targetChapterId: number,
    targetIndex: number,
    accessToken: string,
  ): Promise<Lesson> {
    const response = await chapterApi.reorderLesson(
      courseId,
      lessonId,
      { targetChapterId, targetIndex },
      accessToken,
    )
    return toLesson(response)
  },

  async createUploadSignature(
    courseId: number,
    purpose: CloudinaryUploadPurpose,
    accessToken: string,
  ): Promise<CloudinaryUploadSignature> {
    const response = await chapterApi.createUploadSignature(courseId, { purpose }, accessToken)
    return toCloudinaryUploadSignature(response)
  },
}
