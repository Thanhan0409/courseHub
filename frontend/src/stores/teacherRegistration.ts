import { ref } from 'vue'
import { defineStore } from 'pinia'
import { ApiClientError } from '../api/httpClient'
import type {
  TeacherRegistration,
  TeacherRegistrationConfig,
  TeacherRegistrationInput,
} from '../models/teacherRegistration'
import { userService } from '../services/userService'
import { useAuthStore } from './auth'

export const useTeacherRegistrationStore = defineStore('teacher-registration', () => {
  const config = ref<TeacherRegistrationConfig | null>(null)
  const latestRegistration = ref<TeacherRegistration | null>(null)
  const loadingConfig = ref(false)
  const pending = ref(false)
  const error = ref('')
  const errorCode = ref('')
  const fieldErrors = ref<Record<string, string>>({})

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

  async function loadConfig(): Promise<TeacherRegistrationConfig | null> {
    clearError()
    const accessToken = await requireAccessToken()
    if (!accessToken) return null

    loadingConfig.value = true
    try {
      const result = await userService.getTeacherRegistrationConfig(accessToken)
      config.value = result
      return result
    } catch (cause) {
      setError(cause)
      return null
    } finally {
      loadingConfig.value = false
    }
  }

  async function register(input: TeacherRegistrationInput): Promise<TeacherRegistration | null> {
    clearError()
    const accessToken = await requireAccessToken()
    if (!accessToken) return null

    pending.value = true
    try {
      const result = await userService.registerTeacher(input, accessToken)
      latestRegistration.value = result
      const auth = useAuthStore()
      await auth.refreshSession(true)
      return result
    } catch (cause) {
      setError(cause)
      return null
    } finally {
      pending.value = false
    }
  }

  return {
    config,
    latestRegistration,
    loadingConfig,
    pending,
    error,
    errorCode,
    fieldErrors,
    clearError,
    loadConfig,
    register,
  }
})
