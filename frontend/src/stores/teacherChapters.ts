import { ref } from 'vue'
import { defineStore } from 'pinia'
import type {
  Chapter,
  ChapterFormInput,
  CourseChapterStats,
  Lesson,
  LessonFormInput,
  LessonResource,
  LessonResourceInput,
  LocatedLesson,
} from '../models/chapter'
import { isBlobUrl } from '../utils/lessonMedia'

const STORAGE_KEY = 'coursehub.teacher.chapters.v1'

interface PersistedState {
  nextId: number
  chaptersByCourse: Record<string, Chapter[]>
}

function createInitialState(): PersistedState {
  if (typeof window === 'undefined') {
    return { nextId: 1000, chaptersByCourse: {} }
  }

  try {
    const raw = window.localStorage.getItem(STORAGE_KEY)
    if (!raw) return { nextId: 1000, chaptersByCourse: {} }
    const parsed = JSON.parse(raw) as Partial<PersistedState>
    if (!parsed || typeof parsed !== 'object' || !parsed.chaptersByCourse) {
      return { nextId: 1000, chaptersByCourse: {} }
    }

    const sanitizedByCourse: Record<string, Chapter[]> = {}
    for (const [courseKey, list] of Object.entries(parsed.chaptersByCourse)) {
      if (!Array.isArray(list)) continue
      sanitizedByCourse[courseKey] = list.map((chapter, chapterIdx) => ({
        ...chapter,
        displayOrder: Number.isFinite(chapter.displayOrder) ? chapter.displayOrder : chapterIdx,
        lessons: Array.isArray(chapter.lessons)
          ? chapter.lessons.map((lesson, lessonIdx) => ({
              ...lesson,
              displayOrder: Number.isFinite(lesson.displayOrder) ? lesson.displayOrder : lessonIdx,
              objectives: Array.isArray(lesson.objectives) ? lesson.objectives : [],
              resources: Array.isArray(lesson.resources)
                ? lesson.resources.map(resource => ({
                    ...resource,
                    // Blob URLs expire on reload; clear stale blob URL while preserving file metadata.
                    sourceUrl: isBlobUrl(resource.sourceUrl) ? '' : resource.sourceUrl,
                  }))
                : [],
            }))
          : [],
      }))
    }

    return {
      nextId: typeof parsed.nextId === 'number' && parsed.nextId >= 1000 ? parsed.nextId : 1000,
      chaptersByCourse: sanitizedByCourse,
    }
  } catch {
    return { nextId: 1000, chaptersByCourse: {} }
  }
}

export const useTeacherChaptersStore = defineStore('teacherChapters', () => {
  const initial = createInitialState()
  const nextId = ref<number>(initial.nextId)
  const chaptersByCourse = ref<Record<string, Chapter[]>>(initial.chaptersByCourse)
  const error = ref('')

  // Runtime-only map for local File preview Object URLs (not persisted to localStorage).
  const runtimeBlobUrls = new Map<number, string>()

  function allocateId(): number {
    nextId.value += 1
    return nextId.value
  }

  function persist() {
    if (typeof window === 'undefined') return
    try {
      const serializableByCourse: Record<string, Chapter[]> = {}
      for (const [courseKey, chapters] of Object.entries(chaptersByCourse.value)) {
        serializableByCourse[courseKey] = chapters.map(chapter => ({
          ...chapter,
          lessons: chapter.lessons.map(lesson => ({
            ...lesson,
            resources: lesson.resources.map(resource => ({
              ...resource,
              sourceUrl: isBlobUrl(resource.sourceUrl) ? '' : resource.sourceUrl,
            })),
          })),
        }))
      }
      const payload: PersistedState = {
        nextId: nextId.value,
        chaptersByCourse: serializableByCourse,
      }
      window.localStorage.setItem(STORAGE_KEY, JSON.stringify(payload))
    } catch {
      // Ignore storage quota errors in preview persistence mode.
    }
  }

  function clearError() {
    error.value = ''
  }

  function keyOf(courseId: number): string {
    return String(courseId)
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

  function setCourseChapters(courseId: number, chapters: Chapter[]) {
    chaptersByCourse.value = {
      ...chaptersByCourse.value,
      [keyOf(courseId)]: normalizeOrders(chapters),
    }
    persist()
  }

  function getChapters(courseId: number): Chapter[] {
    if (!Number.isFinite(courseId) || courseId <= 0) return []
    const list = chaptersByCourse.value[keyOf(courseId)] ?? []
    return list.map(chapter => ({
      ...chapter,
      lessons: chapter.lessons.map(lesson => ({
        ...lesson,
        resources: lesson.resources.map(resource => {
          const liveBlob = runtimeBlobUrls.get(resource.id)
          if (liveBlob && !resource.sourceUrl) {
            return { ...resource, sourceUrl: liveBlob }
          }
          return resource
        }),
      })),
    }))
  }

  function getLessonCount(courseId: number): number {
    const list = chaptersByCourse.value[keyOf(courseId)] ?? []
    return list.reduce((sum, chapter) => sum + chapter.lessons.length, 0)
  }

  function getCourseStats(courseId: number): CourseChapterStats {
    const chapters = chaptersByCourse.value[keyOf(courseId)] ?? []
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

  function buildResources(lessonId: number, inputs: LessonResourceInput[]): LessonResource[] {
    return inputs.map((item) => {
      const id = item.id && item.id > 0 ? item.id : allocateId()
      const trimmedUrl = item.sourceUrl.trim()
      if (isBlobUrl(trimmedUrl)) {
        runtimeBlobUrls.set(id, trimmedUrl)
      }
      return {
        id,
        lessonId,
        mediaKind: item.mediaKind,
        provider: item.provider,
        providerAssetId: item.providerAssetId ?? null,
        providerPublicId: item.providerPublicId ?? null,
        sourceUrl: trimmedUrl,
        fileName: item.fileName.trim(),
        fileFormat: item.fileFormat ?? null,
        fileSizeBytes: item.fileSizeBytes ?? null,
      }
    })
  }

  function createChapter(courseId: number, input: ChapterFormInput): Chapter | null {
    clearError()
    const name = input.chapterName.trim()
    if (!name) {
      error.value = 'Vui lòng nhập tên chương học.'
      return null
    }
    if (name.length > 200) {
      error.value = 'Tên chương học không được vượt quá 200 ký tự.'
      return null
    }

    const now = new Date().toISOString()
    const existing = chaptersByCourse.value[keyOf(courseId)] ?? []
    const created: Chapter = {
      id: allocateId(),
      courseId,
      chapterName: name,
      displayOrder: existing.length,
      lessons: [],
      createdAt: now,
      updatedAt: now,
    }

    setCourseChapters(courseId, [...existing, created])
    return created
  }

  function updateChapter(courseId: number, chapterId: number, input: ChapterFormInput): Chapter | null {
    clearError()
    const name = input.chapterName.trim()
    if (!name) {
      error.value = 'Vui lòng nhập tên chương học.'
      return null
    }
    if (name.length > 200) {
      error.value = 'Tên chương học không được vượt quá 200 ký tự.'
      return null
    }

    const existing = chaptersByCourse.value[keyOf(courseId)] ?? []
    let updatedChapter: Chapter | null = null
    const nextList = existing.map((chapter) => {
      if (chapter.id !== chapterId) return chapter
      updatedChapter = {
        ...chapter,
        chapterName: name,
        updatedAt: new Date().toISOString(),
      }
      return updatedChapter
    })

    if (!updatedChapter) {
      error.value = 'Không tìm thấy chương học cần cập nhật.'
      return null
    }

    setCourseChapters(courseId, nextList)
    return updatedChapter
  }

  function deleteChapter(courseId: number, chapterId: number): boolean {
    clearError()
    const existing = chaptersByCourse.value[keyOf(courseId)] ?? []
    const nextList = existing.filter(chapter => chapter.id !== chapterId)
    if (nextList.length === existing.length) return false
    setCourseChapters(courseId, nextList)
    return true
  }

  function reorderChapters(courseId: number, fromIndex: number, toIndex: number): boolean {
    const existing = chaptersByCourse.value[keyOf(courseId)] ?? []
    if (
      fromIndex < 0 ||
      toIndex < 0 ||
      fromIndex >= existing.length ||
      toIndex >= existing.length ||
      fromIndex === toIndex
    ) {
      return false
    }
    const copy = [...existing]
    const [moved] = copy.splice(fromIndex, 1)
    if (!moved) return false
    copy.splice(toIndex, 0, moved)
    setCourseChapters(courseId, copy)
    return true
  }

  function moveChapter(courseId: number, chapterId: number, direction: 'up' | 'down'): boolean {
    const existing = chaptersByCourse.value[keyOf(courseId)] ?? []
    const index = existing.findIndex(chapter => chapter.id === chapterId)
    if (index < 0) return false
    const target = direction === 'up' ? index - 1 : index + 1
    return reorderChapters(courseId, index, target)
  }

  function createLesson(courseId: number, input: LessonFormInput): Lesson | null {
    clearError()
    const name = input.lessonName.trim()
    if (!name) {
      error.value = 'Vui lòng nhập tên bài học.'
      return null
    }
    if (name.length > 200) {
      error.value = 'Tên bài học không được vượt quá 200 ký tự.'
      return null
    }

    const existing = chaptersByCourse.value[keyOf(courseId)] ?? []
    const targetChapter = existing.find(chapter => chapter.id === input.chapterId)
    if (!targetChapter) {
      error.value = 'Không tìm thấy chương học để thêm bài học.'
      return null
    }

    const now = new Date().toISOString()
    const lessonId = allocateId()
    const resourceInputs: LessonResourceInput[] = [
      ...(input.videoResource ? [input.videoResource] : []),
      ...input.documentResources,
    ]

    const created: Lesson = {
      id: lessonId,
      chapterId: targetChapter.id,
      lessonName: name,
      displayOrder: targetChapter.lessons.length,
      description: input.description.trim(),
      objectives: input.objectives.map(item => item.trim()).filter(Boolean),
      primaryType: input.primaryType,
      durationText: input.durationText.trim(),
      isPreview: input.isPreview,
      resources: buildResources(lessonId, resourceInputs),
      createdAt: now,
      updatedAt: now,
    }

    const nextList = existing.map(chapter =>
      chapter.id === targetChapter.id
        ? { ...chapter, lessons: [...chapter.lessons, created], updatedAt: now }
        : chapter,
    )
    setCourseChapters(courseId, nextList)
    return created
  }

  function updateLesson(courseId: number, lessonId: number, input: LessonFormInput): Lesson | null {
    clearError()
    const name = input.lessonName.trim()
    if (!name) {
      error.value = 'Vui lòng nhập tên bài học.'
      return null
    }
    if (name.length > 200) {
      error.value = 'Tên bài học không được vượt quá 200 ký tự.'
      return null
    }

    const existing = chaptersByCourse.value[keyOf(courseId)] ?? []
    const sourceChapter = existing.find(chapter => chapter.lessons.some(lesson => lesson.id === lessonId))
    const targetChapter = existing.find(chapter => chapter.id === input.chapterId)
    if (!sourceChapter || !targetChapter) {
      error.value = 'Không tìm thấy bài học hoặc chương học đích.'
      return null
    }

    const currentLesson = sourceChapter.lessons.find(lesson => lesson.id === lessonId)
    if (!currentLesson) return null

    const now = new Date().toISOString()
    const resourceInputs: LessonResourceInput[] = [
      ...(input.videoResource ? [input.videoResource] : []),
      ...input.documentResources,
    ]

    const updated: Lesson = {
      ...currentLesson,
      chapterId: targetChapter.id,
      lessonName: name,
      description: input.description.trim(),
      objectives: input.objectives.map(item => item.trim()).filter(Boolean),
      primaryType: input.primaryType,
      durationText: input.durationText.trim(),
      isPreview: input.isPreview,
      resources: buildResources(lessonId, resourceInputs),
      updatedAt: now,
    }

    const nextList = existing.map((chapter) => {
      if (sourceChapter.id === targetChapter.id && chapter.id === sourceChapter.id) {
        return {
          ...chapter,
          lessons: chapter.lessons.map(item => (item.id === lessonId ? updated : item)),
          updatedAt: now,
        }
      }
      if (chapter.id === sourceChapter.id) {
        return {
          ...chapter,
          lessons: chapter.lessons.filter(item => item.id !== lessonId),
          updatedAt: now,
        }
      }
      if (chapter.id === targetChapter.id) {
        return {
          ...chapter,
          lessons: [...chapter.lessons, updated],
          updatedAt: now,
        }
      }
      return chapter
    })

    setCourseChapters(courseId, nextList)
    return updated
  }

  function duplicateLesson(courseId: number, chapterId: number, lessonId: number): Lesson | null {
    const existing = chaptersByCourse.value[keyOf(courseId)] ?? []
    const chapter = existing.find(item => item.id === chapterId)
    const source = chapter?.lessons.find(item => item.id === lessonId)
    if (!chapter || !source) return null

    const now = new Date().toISOString()
    const clonedId = allocateId()
    const clonedResources: LessonResource[] = source.resources.map((resource) => {
      const resourceId = allocateId()
      const liveBlob = runtimeBlobUrls.get(resource.id)
      const resolvedUrl = resource.sourceUrl || liveBlob || ''
      if (isBlobUrl(resolvedUrl)) {
        runtimeBlobUrls.set(resourceId, resolvedUrl)
      }
      return {
        ...resource,
        id: resourceId,
        lessonId: clonedId,
        sourceUrl: resolvedUrl,
      }
    })

    const suffix = ' (Bản sao)'
    const maxBaseLength = 200 - suffix.length
    const clonedName = `${source.lessonName.slice(0, maxBaseLength)}${suffix}`

    const cloned: Lesson = {
      ...source,
      id: clonedId,
      lessonName: clonedName,
      resources: clonedResources,
      createdAt: now,
      updatedAt: now,
    }

    const index = chapter.lessons.findIndex(item => item.id === lessonId)
    const nextLessons = [...chapter.lessons]
    nextLessons.splice(index + 1, 0, cloned)

    const nextList = existing.map(item =>
      item.id === chapterId ? { ...item, lessons: nextLessons, updatedAt: now } : item,
    )
    setCourseChapters(courseId, nextList)
    return cloned
  }

  function deleteLesson(courseId: number, chapterId: number, lessonId: number): boolean {
    clearError()
    const existing = chaptersByCourse.value[keyOf(courseId)] ?? []
    let removed = false
    const now = new Date().toISOString()

    const nextList = existing.map((chapter) => {
      if (chapter.id !== chapterId) return chapter
      const filtered = chapter.lessons.filter(lesson => lesson.id !== lessonId)
      if (filtered.length !== chapter.lessons.length) {
        removed = true
        return { ...chapter, lessons: filtered, updatedAt: now }
      }
      return chapter
    })

    if (!removed) return false
    setCourseChapters(courseId, nextList)
    return true
  }

  function moveLesson(
    courseId: number,
    chapterId: number,
    lessonId: number,
    direction: 'up' | 'down',
  ): boolean {
    const existing = chaptersByCourse.value[keyOf(courseId)] ?? []
    const chapter = existing.find(item => item.id === chapterId)
    if (!chapter) return false
    const index = chapter.lessons.findIndex(item => item.id === lessonId)
    if (index < 0) return false
    const targetIndex = direction === 'up' ? index - 1 : index + 1
    if (targetIndex < 0 || targetIndex >= chapter.lessons.length) return false
    return reorderLesson(courseId, chapterId, lessonId, chapterId, targetIndex)
  }

  function reorderLesson(
    courseId: number,
    fromChapterId: number,
    lessonId: number,
    toChapterId: number,
    toIndex: number,
  ): boolean {
    const existing = chaptersByCourse.value[keyOf(courseId)] ?? []
    const sourceChapter = existing.find(chapter => chapter.id === fromChapterId)
    const targetChapter = existing.find(chapter => chapter.id === toChapterId)
    if (!sourceChapter || !targetChapter) return false

    const sourceIndex = sourceChapter.lessons.findIndex(lesson => lesson.id === lessonId)
    if (sourceIndex < 0) return false
    const movingLesson = sourceChapter.lessons[sourceIndex]
    if (!movingLesson) return false

    const now = new Date().toISOString()

    if (fromChapterId === toChapterId) {
      const clampedTarget = Math.max(0, Math.min(toIndex, sourceChapter.lessons.length - 1))
      if (sourceIndex === clampedTarget) return false
      const lessonsCopy = [...sourceChapter.lessons]
      lessonsCopy.splice(sourceIndex, 1)
      lessonsCopy.splice(clampedTarget, 0, movingLesson)

      const nextList = existing.map(chapter =>
        chapter.id === fromChapterId ? { ...chapter, lessons: lessonsCopy, updatedAt: now } : chapter,
      )
      setCourseChapters(courseId, nextList)
      return true
    }

    const nextList = existing.map((chapter) => {
      if (chapter.id === fromChapterId) {
        return {
          ...chapter,
          lessons: chapter.lessons.filter(lesson => lesson.id !== lessonId),
          updatedAt: now,
        }
      }
      if (chapter.id === toChapterId) {
        const lessonsCopy = [...chapter.lessons]
        const clampedTarget = Math.max(0, Math.min(toIndex, lessonsCopy.length))
        lessonsCopy.splice(clampedTarget, 0, {
          ...movingLesson,
          chapterId: toChapterId,
          updatedAt: now,
        })
        return { ...chapter, lessons: lessonsCopy, updatedAt: now }
      }
      return chapter
    })

    setCourseChapters(courseId, nextList)
    return true
  }

  return {
    chaptersByCourse,
    error,
    clearError,
    getChapters,
    getLessonCount,
    getCourseStats,
    findLesson,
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
  }
})
