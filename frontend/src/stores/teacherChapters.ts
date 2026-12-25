import { ref } from 'vue'
import { defineStore } from 'pinia'
import { ApiClientError } from '../api/httpClient'
import type {
  Chapter,
  ChapterFormInput,
  CloudinaryUploadPurpose,
  CourseChaptersData,
  CourseChapterStats,
  Lesson,
  LessonFormInput,
  LocatedLesson,
  UploadedCloudinaryAsset,
} from '../models/chapter'
import { chapterService } from '../services/chapterService'
import { cloudinaryUploadService } from '../services/cloudinaryUploadService'
import { useAuthStore } from './auth'
import { useTeacherCoursesStore } from './teacherCourses'

const EMPTY_STATS: CourseChapterStats = {
  chapterCount: 0,
  lessonCount: 0,
  videoCount: 0,
  documentCount: 0,
  previewCount: 0,
}

function computeStats(chapters: Chapter[]): CourseChapterStats {
  let lessonCount = 0
  let videoCount = 0
  let documentCount = 0
  let previewCount = 0

  for (const chapter of chapters) {
    for (const lesson of chapter.lessons) {
      lessonCount += 1
      if (lesson.isPreview) previewCount += 1
      for (const resource of lesson.resources) {
        if (resource.mediaKind === 'VIDEO') videoCount += 1
        if (resource.mediaKind === 'DOCUMENT') documentCount += 1
      }
    }
  }

  return {
    chapterCount: chapters.length,
    lessonCount,
    videoCount,
    documentCount,
    previewCount,
  }
}

function normalizeOrders(chapters: Chapter[]): Chapter[] {
  return chapters.map((chapter, chapterIndex) => ({
    ...chapter,
    displayOrder: chapterIndex,
    lessons: chapter.lessons.map((lesson, lessonIndex) => ({
      ...lesson,
      chapterId: chapter.id,
      displayOrder: lessonIndex,
    })),
  }))
}

function formatBackendError(cause: ApiClientError): string {
  if (cause.code === 'CLOUDINARY_NOT_CONFIGURED') {
    return 'Cloudinary chưa được cấu hình ở máy chủ (thiếu CLOUDINARY_CLOUD_NAME, CLOUDINARY_API_KEY hoặc CLOUDINARY_API_SECRET trong backend/.env).'
  }
  if (cause.code === 'INVALID_COURSE_STATE') {
    return 'Không thể chỉnh sửa nội dung khi khóa học đang chờ quản trị viên kiểm duyệt.'
  }
  if (cause.code === 'CHAPTER_NOT_FOUND') {
    return 'Không tìm thấy chương học tương ứng.'
  }
  if (cause.code === 'LESSON_NOT_FOUND') {
    return 'Không tìm thấy bài học tương ứng.'
  }
  return cause.message
}

export const useTeacherChaptersStore = defineStore('teacherChapters', () => {
  const chaptersByCourse = ref<Record<string, Chapter[]>>({})
  const statsByCourse = ref<Record<string, CourseChapterStats>>({})
  const loadedCourseIds = ref<Record<string, boolean>>({})
  const loadingCourseIds = ref<Record<string, boolean>>({})
  const submitting = ref(false)

  const error = ref('')
  const errorCode = ref('')
  const fieldErrors = ref<Record<string, string>>({})

  const loadSequenceByCourse = new Map<string, number>()

  function keyOf(courseId: number): string {
    return String(courseId)
  }

  function clearError() {
    error.value = ''
    errorCode.value = ''
    fieldErrors.value = {}
  }

  function setError(cause: unknown) {
    if (cause instanceof ApiClientError) {
      error.value = formatBackendError(cause)
      errorCode.value = cause.code
      fieldErrors.value = cause.fieldErrors
      return
    }
    error.value = 'Đã xảy ra lỗi. Vui lòng thử lại.'
    errorCode.value = 'UNKNOWN_ERROR'
    fieldErrors.value = {}
  }

  async function requireAccessToken(): Promise<string | null> {
    const auth = useAuthStore()
    const valid = await auth.ensureValidSession()
    if (!valid || !auth.accessToken) {
      error.value = 'Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.'
      errorCode.value = 'UNAUTHORIZED'
      return null
    }
    return auth.accessToken
  }

  function applyCourseChapters(courseId: number, chapters: Chapter[], stats?: CourseChapterStats) {
    const key = keyOf(courseId)
    const normalized = normalizeOrders(chapters)
    const nextStats = stats ?? computeStats(normalized)

    chaptersByCourse.value = {
      ...chaptersByCourse.value,
      [key]: normalized,
    }
    statsByCourse.value = {
      ...statsByCourse.value,
      [key]: nextStats,
    }
    loadedCourseIds.value = {
      ...loadedCourseIds.value,
      [key]: true,
    }

    const coursesStore = useTeacherCoursesStore()
    coursesStore.setCourseLessonCount(courseId, nextStats.lessonCount)
  }

  function hasLoaded(courseId: number): boolean {
    if (!Number.isFinite(courseId) || courseId <= 0) return false
    return Boolean(loadedCourseIds.value[keyOf(courseId)])
  }

  function isLoading(courseId: number): boolean {
    if (!Number.isFinite(courseId) || courseId <= 0) return false
    return Boolean(loadingCourseIds.value[keyOf(courseId)])
  }

  function getChapters(courseId: number): Chapter[] {
    if (!Number.isFinite(courseId) || courseId <= 0) return []
    return chaptersByCourse.value[keyOf(courseId)] ?? []
  }

  function getLessonCount(courseId: number): number {
    if (!Number.isFinite(courseId) || courseId <= 0) return 0
    const stats = statsByCourse.value[keyOf(courseId)]
    if (stats) return stats.lessonCount
    return getChapters(courseId).reduce((sum, chapter) => sum + chapter.lessons.length, 0)
  }

  function getCourseStats(courseId: number): CourseChapterStats {
    if (!Number.isFinite(courseId) || courseId <= 0) return { ...EMPTY_STATS }
    return statsByCourse.value[keyOf(courseId)] ?? computeStats(getChapters(courseId))
  }

  function findLesson(courseId: number, lessonId: number): LocatedLesson | null {
    const chapters = getChapters(courseId)
    let globalOrder = 0
    for (let chapterIndex = 0; chapterIndex < chapters.length; chapterIndex += 1) {
      const chapter = chapters[chapterIndex]
      if (!chapter) continue
      for (let lessonIndex = 0; lessonIndex < chapter.lessons.length; lessonIndex += 1) {
        globalOrder += 1
        const lesson = chapter.lessons[lessonIndex]
        if (lesson && lesson.id === lessonId) {
          return { chapter, lesson, chapterIndex, lessonIndex, globalOrder }
        }
      }
    }
    return null
  }

  async function loadCourseChapters(
    courseId: number,
    force = false,
  ): Promise<CourseChaptersData | null> {
    if (!Number.isFinite(courseId) || courseId <= 0) return null
    const key = keyOf(courseId)
    if (!force && loadedCourseIds.value[key]) {
      return {
        courseId,
        stats: getCourseStats(courseId),
        chapters: getChapters(courseId),
      }
    }

    clearError()
    const accessToken = await requireAccessToken()
    if (!accessToken) return null

    const requestSeq = (loadSequenceByCourse.get(key) ?? 0) + 1
    loadSequenceByCourse.set(key, requestSeq)
    loadingCourseIds.value = { ...loadingCourseIds.value, [key]: true }

    try {
      const data = await chapterService.getCourseChapters(courseId, accessToken)
      if (loadSequenceByCourse.get(key) !== requestSeq) return data

      applyCourseChapters(courseId, data.chapters, data.stats)
      return data
    } catch (cause) {
      if (loadSequenceByCourse.get(key) === requestSeq) {
        setError(cause)
      }
      return null
    } finally {
      if (loadSequenceByCourse.get(key) === requestSeq) {
        loadingCourseIds.value = { ...loadingCourseIds.value, [key]: false }
      }
    }
  }

  async function createChapter(
    courseId: number,
    input: ChapterFormInput,
  ): Promise<Chapter | null> {
    clearError()
    const accessToken = await requireAccessToken()
    if (!accessToken) return null

    submitting.value = true
    try {
      const created = await chapterService.createChapter(courseId, input, accessToken)
      const existing = getChapters(courseId)
      applyCourseChapters(courseId, [...existing, created])
      return created
    } catch (cause) {
      setError(cause)
      return null
    } finally {
      submitting.value = false
    }
  }

  async function updateChapter(
    courseId: number,
    chapterId: number,
    input: ChapterFormInput,
  ): Promise<Chapter | null> {
    clearError()
    const accessToken = await requireAccessToken()
    if (!accessToken) return null

    submitting.value = true
    try {
      const updated = await chapterService.updateChapter(courseId, chapterId, input, accessToken)
      const existing = getChapters(courseId)
      const nextList = existing.map(chapter =>
        chapter.id === chapterId
          ? {
              ...updated,
              lessons: updated.lessons.length > 0 ? updated.lessons : chapter.lessons,
            }
          : chapter,
      )
      applyCourseChapters(courseId, nextList)
      return updated
    } catch (cause) {
      setError(cause)
      return null
    } finally {
      submitting.value = false
    }
  }

  async function deleteChapter(courseId: number, chapterId: number): Promise<boolean> {
    clearError()
    const accessToken = await requireAccessToken()
    if (!accessToken) return false

    submitting.value = true
    try {
      await chapterService.deleteChapter(courseId, chapterId, accessToken)
      const existing = getChapters(courseId)
      applyCourseChapters(
        courseId,
        existing.filter(chapter => chapter.id !== chapterId),
      )
      return true
    } catch (cause) {
      setError(cause)
      return false
    } finally {
      submitting.value = false
    }
  }

  async function reorderChapters(
    courseId: number,
    fromIndex: number,
    toIndex: number,
  ): Promise<boolean> {
    clearError()
    const existing = getChapters(courseId)
    if (
      fromIndex < 0 ||
      toIndex < 0 ||
      fromIndex >= existing.length ||
      toIndex >= existing.length ||
      fromIndex === toIndex
    ) {
      return false
    }

    const accessToken = await requireAccessToken()
    if (!accessToken) return false

    const copy = [...existing]
    const [moved] = copy.splice(fromIndex, 1)
    if (!moved) return false
    copy.splice(toIndex, 0, moved)

    // Optimistic reorder for responsive drag-and-drop; rollback on API error.
    applyCourseChapters(courseId, copy)

    submitting.value = true
    try {
      const result = await chapterService.reorderChapters(
        courseId,
        copy.map(chapter => chapter.id),
        accessToken,
      )
      applyCourseChapters(courseId, result.chapters, result.stats)
      return true
    } catch (cause) {
      applyCourseChapters(courseId, existing)
      setError(cause)
      return false
    } finally {
      submitting.value = false
    }
  }

  async function moveChapter(
    courseId: number,
    chapterId: number,
    direction: 'up' | 'down',
  ): Promise<boolean> {
    const existing = getChapters(courseId)
    const index = existing.findIndex(chapter => chapter.id === chapterId)
    if (index < 0) return false
    const target = direction === 'up' ? index - 1 : index + 1
    return reorderChapters(courseId, index, target)
  }

  async function createLesson(courseId: number, input: LessonFormInput): Promise<Lesson | null> {
    clearError()
    const accessToken = await requireAccessToken()
    if (!accessToken) return null

    submitting.value = true
    try {
      const created = await chapterService.createLesson(courseId, input, accessToken)
      const existing = getChapters(courseId)
      const nextList = existing.map(chapter =>
        chapter.id === created.chapterId
          ? { ...chapter, lessons: [...chapter.lessons, created], updatedAt: created.updatedAt }
          : chapter,
      )
      applyCourseChapters(courseId, nextList)
      return created
    } catch (cause) {
      setError(cause)
      return null
    } finally {
      submitting.value = false
    }
  }

  async function updateLesson(
    courseId: number,
    lessonId: number,
    input: LessonFormInput,
  ): Promise<Lesson | null> {
    clearError()
    const accessToken = await requireAccessToken()
    if (!accessToken) return null

    submitting.value = true
    try {
      const updated = await chapterService.updateLesson(courseId, lessonId, input, accessToken)
      const existing = getChapters(courseId)
      const sourceChapter = existing.find(chapter =>
        chapter.lessons.some(lesson => lesson.id === lessonId),
      )

      const nextList = existing.map((chapter) => {
        if (sourceChapter && sourceChapter.id === updated.chapterId && chapter.id === updated.chapterId) {
          return {
            ...chapter,
            lessons: chapter.lessons.map(item => (item.id === lessonId ? updated : item)),
            updatedAt: updated.updatedAt,
          }
        }
        if (sourceChapter && chapter.id === sourceChapter.id) {
          return {
            ...chapter,
            lessons: chapter.lessons.filter(item => item.id !== lessonId),
            updatedAt: updated.updatedAt,
          }
        }
        if (chapter.id === updated.chapterId) {
          return {
            ...chapter,
            lessons: [...chapter.lessons, updated],
            updatedAt: updated.updatedAt,
          }
        }
        return chapter
      })
      applyCourseChapters(courseId, nextList)
      return updated
    } catch (cause) {
      setError(cause)
      return null
    } finally {
      submitting.value = false
    }
  }

  async function duplicateLesson(
    courseId: number,
    chapterId: number,
    lessonId: number,
  ): Promise<Lesson | null> {
    clearError()
    const accessToken = await requireAccessToken()
    if (!accessToken) return null

    submitting.value = true
    try {
      const cloned = await chapterService.duplicateLesson(courseId, lessonId, accessToken)
      const existing = getChapters(courseId)
      const nextList = existing.map((chapter) => {
        if (chapter.id !== chapterId) return chapter
        const index = chapter.lessons.findIndex(item => item.id === lessonId)
        const nextLessons = [...chapter.lessons]
        nextLessons.splice(index >= 0 ? index + 1 : nextLessons.length, 0, cloned)
        return { ...chapter, lessons: nextLessons, updatedAt: cloned.updatedAt }
      })
      applyCourseChapters(courseId, nextList)
      return cloned
    } catch (cause) {
      setError(cause)
      return null
    } finally {
      submitting.value = false
    }
  }

  async function deleteLesson(
    courseId: number,
    chapterId: number,
    lessonId: number,
  ): Promise<boolean> {
    clearError()
    const accessToken = await requireAccessToken()
    if (!accessToken) return false

    submitting.value = true
    try {
      await chapterService.deleteLesson(courseId, lessonId, accessToken)
      const existing = getChapters(courseId)
      const nextList = existing.map(chapter =>
        chapter.id === chapterId
          ? { ...chapter, lessons: chapter.lessons.filter(lesson => lesson.id !== lessonId) }
          : chapter,
      )
      applyCourseChapters(courseId, nextList)
      return true
    } catch (cause) {
      setError(cause)
      return false
    } finally {
      submitting.value = false
    }
  }

  async function reorderLesson(
    courseId: number,
    fromChapterId: number,
    lessonId: number,
    toChapterId: number,
    toIndex: number,
  ): Promise<boolean> {
    clearError()
    const existing = getChapters(courseId)
    const sourceChapter = existing.find(chapter => chapter.id === fromChapterId)
    const targetChapter = existing.find(chapter => chapter.id === toChapterId)
    if (!sourceChapter || !targetChapter) return false

    const sourceIndex = sourceChapter.lessons.findIndex(lesson => lesson.id === lessonId)
    if (sourceIndex < 0) return false
    const movingLesson = sourceChapter.lessons[sourceIndex]
    if (!movingLesson) return false

    let clampedTarget: number
    let nextList: Chapter[]

    if (fromChapterId === toChapterId) {
      clampedTarget = Math.max(0, Math.min(toIndex, sourceChapter.lessons.length - 1))
      if (sourceIndex === clampedTarget) return false
      const lessonsCopy = [...sourceChapter.lessons]
      lessonsCopy.splice(sourceIndex, 1)
      lessonsCopy.splice(clampedTarget, 0, movingLesson)
      nextList = existing.map(chapter =>
        chapter.id === fromChapterId ? { ...chapter, lessons: lessonsCopy } : chapter,
      )
    } else {
      clampedTarget = Math.max(0, Math.min(toIndex, targetChapter.lessons.length))
      nextList = existing.map((chapter) => {
        if (chapter.id === fromChapterId) {
          return {
            ...chapter,
            lessons: chapter.lessons.filter(lesson => lesson.id !== lessonId),
          }
        }
        if (chapter.id === toChapterId) {
          const lessonsCopy = [...chapter.lessons]
          lessonsCopy.splice(clampedTarget, 0, {
            ...movingLesson,
            chapterId: toChapterId,
          })
          return { ...chapter, lessons: lessonsCopy }
        }
        return chapter
      })
    }

    const accessToken = await requireAccessToken()
    if (!accessToken) return false

    // Optimistic reorder with rollback on failure.
    applyCourseChapters(courseId, nextList)

    submitting.value = true
    try {
      await chapterService.reorderLesson(
        courseId,
        lessonId,
        toChapterId,
        clampedTarget,
        accessToken,
      )
      return true
    } catch (cause) {
      applyCourseChapters(courseId, existing)
      setError(cause)
      return false
    } finally {
      submitting.value = false
    }
  }

  async function moveLesson(
    courseId: number,
    chapterId: number,
    lessonId: number,
    direction: 'up' | 'down',
  ): Promise<boolean> {
    const existing = getChapters(courseId)
    const chapter = existing.find(item => item.id === chapterId)
    if (!chapter) return false
    const index = chapter.lessons.findIndex(item => item.id === lessonId)
    if (index < 0) return false
    const targetIndex = direction === 'up' ? index - 1 : index + 1
    if (targetIndex < 0 || targetIndex >= chapter.lessons.length) return false
    return reorderLesson(courseId, chapterId, lessonId, chapterId, targetIndex)
  }

  async function uploadMedia(
    courseId: number,
    file: File,
    purpose: CloudinaryUploadPurpose,
    onProgress?: (percent: number) => void,
  ): Promise<UploadedCloudinaryAsset | null> {
    clearError()
    const accessToken = await requireAccessToken()
    if (!accessToken) return null

    try {
      return await cloudinaryUploadService.uploadFile(
        courseId,
        file,
        purpose,
        accessToken,
        onProgress,
      )
    } catch (cause) {
      setError(cause)
      return null
    }
  }

  return {
    chaptersByCourse,
    statsByCourse,
    submitting,
    error,
    errorCode,
    fieldErrors,
    clearError,
    hasLoaded,
    isLoading,
    getChapters,
    getLessonCount,
    getCourseStats,
    findLesson,
    loadCourseChapters,
    createChapter,
    updateChapter,
    deleteChapter,
    reorderChapters,
    moveChapter,
    createLesson,
    updateLesson,
    duplicateLesson,
    deleteLesson,
    moveLesson,
    reorderLesson,
    uploadMedia,
  }
})
