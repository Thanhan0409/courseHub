import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { ApiClientError } from '../api/httpClient'
import type { Account } from '../models/account'
import type { CheckedEmail } from '../models/authFlow'
import type { AuthSession } from '../models/authSession'
import { authService } from '../services/authService'
import { sessionService } from '../services/sessionService'

const ACCESS_TOKEN_REFRESH_BUFFER_MS = 60_000
const REFRESH_RETRY_DELAY_MS = 30_000
const REFRESH_LOCK_NAME = 'coursehub-auth-token-refresh'
const SESSION_EXPIRED_EVENT = 'coursehub:auth-session-expired'
const SESSION_RESTORED_EVENT = 'coursehub:auth-session-restored'

export const useAuthStore = defineStore('auth', () => {
  const restoredSession = sessionService.read()
  const accessToken = ref(restoredSession?.accessToken ?? '')
  const refreshToken = ref(restoredSession?.refreshToken ?? '')
  const expiresAt = ref(restoredSession?.expiresAt ?? 0)
  const refreshExpiresAt = ref(restoredSession?.refreshExpiresAt ?? 0)
  const account = ref<Account | null>(restoredSession?.account ?? null)
  const pending = ref(false)
  const error = ref('')
  const errorCode = ref('')
  const fieldErrors = ref<Record<string, string>>({})
  const isAuthenticated = computed(() => Boolean(accessToken.value) && expiresAt.value > Date.now())
  const isTeacher = computed(() => account.value?.role === 'TEACHER' || account.value?.role === 'ADMIN')

  let refreshTimer: ReturnType<typeof setTimeout> | undefined
  let refreshPromise: Promise<boolean> | null = null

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

  function applySession(session: AuthSession | null) {
    accessToken.value = session?.accessToken ?? ''
    refreshToken.value = session?.refreshToken ?? ''
    expiresAt.value = session?.expiresAt ?? 0
    refreshExpiresAt.value = session?.refreshExpiresAt ?? 0
    account.value = session?.account ?? null
  }

  function scheduleRefresh(delay?: number) {
    if (refreshTimer) clearTimeout(refreshTimer)
    const session = sessionService.read()
    if (!session) return

    const nextDelay = delay ?? Math.max(0, session.expiresAt - Date.now() - ACCESS_TOKEN_REFRESH_BUFFER_MS)
    refreshTimer = setTimeout(async () => {
      const valid = await ensureValidSession()
      if (!valid && !sessionService.read() && typeof window !== 'undefined') {
        window.dispatchEvent(new Event(SESSION_EXPIRED_EVENT))
      } else if (valid && typeof window !== 'undefined') {
        window.dispatchEvent(new Event(SESSION_RESTORED_EVENT))
      }
    }, nextDelay)
  }

  function clearLocalSession() {
    if (refreshTimer) clearTimeout(refreshTimer)
    refreshTimer = undefined
    sessionService.clear()
    applySession(null)
  }

  function saveSession(session: AuthSession) {
    sessionService.save(session)
    applySession(session)
    scheduleRefresh()
  }

  function hasValidSession() {
    return Boolean(accessToken.value) && expiresAt.value > Date.now()
  }

  async function withRefreshLock<T>(operation: () => Promise<T>): Promise<T> {
    if (typeof navigator !== 'undefined' && 'locks' in navigator && navigator.locks) {
      return navigator.locks.request(REFRESH_LOCK_NAME, operation)
    }
    return operation()
  }

  async function refreshSession(force = false): Promise<boolean> {
    if (refreshPromise) {
      if (!force) return refreshPromise
      await refreshPromise
    }

    refreshPromise = withRefreshLock(async () => {
      // Another tab may have rotated the token while this tab waited for the lock.
      const currentSession = sessionService.read()
      if (!currentSession) {
        clearLocalSession()
        return false
      }

      applySession(currentSession)
      if (!force && currentSession.expiresAt > Date.now() + ACCESS_TOKEN_REFRESH_BUFFER_MS) {
        scheduleRefresh()
        return true
      }

      if (currentSession.refreshExpiresAt <= Date.now()) {
        clearLocalSession()
        return false
      }

      try {
        saveSession(await authService.refresh(currentSession.refreshToken))
        return true
      } catch (cause) {
        const latestSession = sessionService.read()
        if (
          !force
          && latestSession
          && latestSession.refreshToken !== currentSession.refreshToken
          && latestSession.expiresAt > Date.now()
        ) {
          applySession(latestSession)
          scheduleRefresh()
          return true
        }

        if (cause instanceof ApiClientError && cause.code === 'INVALID_REFRESH_TOKEN') {
          clearLocalSession()
        } else {
          // Keep the refresh token so a temporary network outage can be retried.
          scheduleRefresh(REFRESH_RETRY_DELAY_MS)
        }
        return false
      }
    }).finally(() => {
      refreshPromise = null
    })

    return refreshPromise
  }

  async function ensureValidSession(): Promise<boolean> {
    const storedSession = sessionService.read()
    if (!storedSession) {
      clearLocalSession()
      return false
    }

    applySession(storedSession)
    if (storedSession.expiresAt > Date.now() + ACCESS_TOKEN_REFRESH_BUFFER_MS) {
      scheduleRefresh()
      return true
    }

    return refreshSession()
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
    const tokenToRevoke = sessionService.read()?.refreshToken ?? refreshToken.value
    clearLocalSession()
    if (tokenToRevoke) {
      void authService.logout(tokenToRevoke).catch(() => {
        // Local logout must complete even if the API is temporarily unavailable.
      })
    }
  }

  if (restoredSession) scheduleRefresh()

  if (typeof window !== 'undefined') {
    window.addEventListener('storage', (event) => {
      if (event.key !== 'coursehub.auth.session') return
      const updatedSession = sessionService.read()
      applySession(updatedSession)
      if (updatedSession) scheduleRefresh()
      else {
        if (refreshTimer) clearTimeout(refreshTimer)
        window.dispatchEvent(new Event(SESSION_EXPIRED_EVENT))
      }
    })
  }

  return {
    accessToken,
    refreshToken,
    expiresAt,
    refreshExpiresAt,
    account,
    pending,
    error,
    errorCode,
    fieldErrors,
    isAuthenticated,
    isTeacher,
    hasValidSession,
    ensureValidSession,
    refreshSession,
    checkEmail,
    signIn,
    signUp,
    logout,
    clearError,
  }
})
