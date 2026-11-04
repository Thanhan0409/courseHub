import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { ApiClientError } from '../api/httpClient'
import type { Account } from '../models/account'
import type { CheckedEmail } from '../models/authFlow'
import type { AuthSession } from '../models/authSession'
import { authService } from '../services/authService'
import { sessionService } from '../services/sessionService'

export const useAuthStore = defineStore('auth', () => {
  const restoredSession = sessionService.read()
  const accessToken = ref(restoredSession?.accessToken ?? '')
  const expiresAt = ref(restoredSession?.expiresAt ?? 0)
  const account = ref<Account | null>(restoredSession?.account ?? null)
  const pending = ref(false)
  const error = ref('')
  const errorCode = ref('')
  const fieldErrors = ref<Record<string, string>>({})
  const isAuthenticated = computed(() => Boolean(accessToken.value) && expiresAt.value > Date.now())

  function hasValidSession() {
    return Boolean(accessToken.value) && expiresAt.value > Date.now()
  }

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

  function saveSession(session: AuthSession) {
    sessionService.save(session)
    accessToken.value = session.accessToken
    expiresAt.value = session.expiresAt
    account.value = session.account
  }

  async function checkEmail(email: string): Promise<CheckedEmail | null> {
    clearError()
    pending.value = true
    try {
      return await authService.checkEmail(email)
    } catch (cause) {
      setError(cause)
      return null
    } finally {
      pending.value = false
    }
  }

  async function signIn(email: string, password: string): Promise<boolean> {
    clearError()
    pending.value = true
    try {
      saveSession(await authService.signIn(email, password))
      return true
    } catch (cause) {
      setError(cause)
      return false
    } finally {
      pending.value = false
    }
  }

  async function signUp(input: { email: string; firstName: string; lastName: string; password: string }): Promise<boolean> {
    clearError()
    pending.value = true
    try {
      saveSession(await authService.signUp(input))
      return true
    } catch (cause) {
      setError(cause)
      return false
    } finally {
      pending.value = false
    }
  }

  function logout() {
    sessionService.clear()
    accessToken.value = ''
    expiresAt.value = 0
    account.value = null
  }

  return {
    accessToken,
    expiresAt,
    account,
    pending,
    error,
    errorCode,
    fieldErrors,
    isAuthenticated,
    hasValidSession,
    checkEmail,
    signIn,
    signUp,
    logout,
    clearError,
  }
})
