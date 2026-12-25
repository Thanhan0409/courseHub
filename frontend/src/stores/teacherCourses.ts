import { ref } from 'vue'
import { defineStore } from 'pinia'
import { ApiClientError } from '../api/httpClient'
import type {
  Course,
  CourseCategory,
  CourseFormInput,
  CourseSort,
  CourseStatusFilter,
  CourseSummary,
} from '../models/course'
import { courseService } from '../services/courseService'
import { useAuthStore } from './auth'

const EMPTY_SUMMARY: CourseSummary = {
  total: 0,
  draft: 0,
  pending: 0,
  published: 0,
  rejected: 0,
  hidden: 0,
}

export const useTeacherCoursesStore = defineStore('teacher-courses', () => {
  const query = ref('')
  const status = ref<CourseStatusFilter>('Tất cả trạng thái')
  const sort = ref<CourseSort>('Mới cập nhật')
  const pageSize = ref(5)
  const page = ref(1)
  const totalItems = ref(0)
  const totalPages = ref(1)
  const openMenuId = ref<number | null>(null)

  const courses = ref<Course[]>([])
  const currentCourse = ref<Course | null>(null)
  const categories = ref<CourseCategory[]>([])
  const summary = ref<CourseSummary>({ ...EMPTY_SUMMARY })

  const loadingList = ref(false)
  const loadingDetail = ref(false)
  const loadingCategories = ref(false)
  const submitting = ref(false)
  const lastSyncedAt = ref<Date | null>(null)

  const error = ref('')
  const errorCode = ref('')
  const fieldErrors = ref<Record<string, string>>({})

  let listRequestSequence = 0

  function clearError() {
    error.value = ''
    errorCode.value = ''
    fieldErrors.value = {}
  }

  function setError(cause: unknown) {
    if (cause instanceof ApiClientError) {
      error.value = cause.message
      errorCode.value = cause.code
      fieldErrors.value = cause.fieldErrors
      return
    }

    error.value = 'Đã xảy ra lỗi. Vui lòng thử lại.'
    errorCode.value = 'UNKNOWN_ERROR'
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

  function resetPage() {
    page.value = 1
  }

  function resetFilters() {
    query.value = ''
    status.value = 'Tất cả trạng thái'
    sort.value = 'Mới cập nhật'
    resetPage()
  }

  function upsertLocalCourse(updated: Course) {
    const index = courses.value.findIndex(item => item.id === updated.id)
    if (index >= 0) {
      courses.value[index] = updated
    }
    if (currentCourse.value?.id === updated.id) {
      currentCourse.value = updated
    }
  }

  function setCourseLessonCount(courseId: number, lessonCount: number) {
    const safeCount = Math.max(0, Math.floor(lessonCount))
    const index = courses.value.findIndex(item => item.id === courseId)
    if (index >= 0) {
      const existing = courses.value[index]
      if (existing) {
        courses.value[index] = { ...existing, lessonCount: safeCount }
      }
    }
    if (currentCourse.value?.id === courseId) {
      currentCourse.value = { ...currentCourse.value, lessonCount: safeCount }
    }
  }

  async function loadCategories(force = false): Promise<CourseCategory[]> {
    if (!force && categories.value.length > 0) return categories.value
    loadingCategories.value = true
    try {
      const result = await courseService.listCategories()
      categories.value = result
      return result
    } catch (cause) {
      setError(cause)
      return categories.value
    } finally {
      loadingCategories.value = false
    }
  }

  async function loadCourses(): Promise<boolean> {
    clearError()
    const accessToken = await requireAccessToken()
    if (!accessToken) return false

    const requestId = ++listRequestSequence
    loadingList.value = true
    try {
      const result = await courseService.listTeacherCourses(
        {
          query: query.value,
          status: status.value,
          sort: sort.value,
          page: page.value,
          pageSize: pageSize.value,
        },
        accessToken,
      )
      if (requestId !== listRequestSequence) return true

      courses.value = result.items
      page.value = result.page
      pageSize.value = result.size
      totalItems.value = result.totalItems
      totalPages.value = result.totalPages
      summary.value = result.summary
      lastSyncedAt.value = new Date()
      return true
    } catch (cause) {
      if (requestId === listRequestSequence) {
        setError(cause)
      }
      return false
    } finally {
      if (requestId === listRequestSequence) {
        loadingList.value = false
      }
    }
  }

  async function loadCourseDetail(courseId: number): Promise<Course | null> {
    clearError()
    const accessToken = await requireAccessToken()
    if (!accessToken) return null

    loadingDetail.value = true
    try {
      const result = await courseService.getTeacherCourse(courseId, accessToken)
      currentCourse.value = result
      upsertLocalCourse(result)
      return result
    } catch (cause) {
      currentCourse.value = null
      setError(cause)
      return null
    } finally {
      loadingDetail.value = false
    }
  }

  async function createCourse(input: CourseFormInput): Promise<Course | null> {
    clearError()
    const accessToken = await requireAccessToken()
    if (!accessToken) return null

    submitting.value = true
    try {
      const created = await courseService.createTeacherCourse(input, accessToken)
      page.value = 1
      await loadCourses()
      return created
    } catch (cause) {
      setError(cause)
      return null
    } finally {
      submitting.value = false
    }
  }

  async function updateCourse(courseId: number, input: CourseFormInput): Promise<Course | null> {
    clearError()
    const accessToken = await requireAccessToken()
    if (!accessToken) return null

    submitting.value = true
    try {
      const updated = await courseService.updateTeacherCourse(courseId, input, accessToken)
      upsertLocalCourse(updated)
      openMenuId.value = null
      return updated
    } catch (cause) {
      setError(cause)
      return null
    } finally {
      submitting.value = false
    }
  }

  async function deleteCourse(courseId: number): Promise<boolean> {
    clearError()
    const accessToken = await requireAccessToken()
    if (!accessToken) return false

    submitting.value = true
    try {
      await courseService.deleteTeacherCourse(courseId, accessToken)
      openMenuId.value = null
      if (currentCourse.value?.id === courseId) {
        currentCourse.value = null
      }
      if (courses.value.length === 1 && page.value > 1) {
        page.value -= 1
      }
      await loadCourses()
      return true
    } catch (cause) {
      setError(cause)
      return false
    } finally {
      submitting.value = false
    }
  }

  async function submitForReview(courseId: number): Promise<Course | null> {
    clearError()
    const accessToken = await requireAccessToken()
    if (!accessToken) return null

    submitting.value = true
    try {
      const updated = await courseService.submitTeacherCourse(courseId, accessToken)
      upsertLocalCourse(updated)
      openMenuId.value = null
      void loadCourses()
      return updated
    } catch (cause) {
      setError(cause)
      return null
    } finally {
      submitting.value = false
    }
  }

  async function hideCourse(courseId: number): Promise<Course | null> {
    clearError()
    const accessToken = await requireAccessToken()
    if (!accessToken) return null

    submitting.value = true
    try {
      const updated = await courseService.hideTeacherCourse(courseId, accessToken)
      upsertLocalCourse(updated)
      openMenuId.value = null
      void loadCourses()
      return updated
    } catch (cause) {
      setError(cause)
      return null
    } finally {
      submitting.value = false
    }
  }

  async function unhideCourse(courseId: number): Promise<Course | null> {
    clearError()
    const accessToken = await requireAccessToken()
    if (!accessToken) return null

    submitting.value = true
    try {
      const updated = await courseService.unhideTeacherCourse(courseId, accessToken)
      upsertLocalCourse(updated)
      openMenuId.value = null
      void loadCourses()
      return updated
    } catch (cause) {
      setError(cause)
      return null
    } finally {
      submitting.value = false
    }
  }

  function getCourse(courseId: number) {
    if (currentCourse.value?.id === courseId) return currentCourse.value
    return courses.value.find(course => course.id === courseId) ?? null
  }

  return {
    query,
    status,
    sort,
    pageSize,
    page,
    totalItems,
    totalPages,
    openMenuId,
    courses,
    currentCourse,
    categories,
    summary,
    loadingList,
    loadingDetail,
    loadingCategories,
    submitting,
    lastSyncedAt,
    error,
    errorCode,
    fieldErrors,
    clearError,
    resetPage,
    resetFilters,
    loadCategories,
    loadCourses,
    loadCourseDetail,
    createCourse,
    updateCourse,
    deleteCourse,
    submitForReview,
    hideCourse,
    unhideCourse,
    getCourse,
    setCourseLessonCount,
  }
})
