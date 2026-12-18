import type { AccountRole } from '../models/account'
import type { AuthSession } from '../models/authSession'

const SESSION_KEY = 'coursehub.auth.session'
const VALID_ROLES: ReadonlySet<AccountRole> = new Set(['STUDENT', 'TEACHER', 'ADMIN'])

function isAccountRole(value: unknown): value is AccountRole {
  return typeof value === 'string' && VALID_ROLES.has(value as AccountRole)
}

function getLocalStorage(): Storage | null {
  try {
    return typeof window === 'undefined' ? null : window.localStorage
  } catch {
    return null
  }
}

function getLegacySessionStorage(): Storage | null {
  try {
    return typeof window === 'undefined' ? null : window.sessionStorage
  } catch {
    return null
  }
}

function isAuthSession(value: unknown): value is AuthSession {
  if (!value || typeof value !== 'object') return false
  const session = value as Partial<AuthSession>
  return Boolean(
    typeof session.accessToken === 'string'
    && typeof session.refreshToken === 'string'
    && typeof session.tokenType === 'string'
    && typeof session.expiresAt === 'number'
    && typeof session.refreshExpiresAt === 'number'
    && session.account
    && typeof session.account.id === 'string'
    && typeof session.account.email === 'string'
    && typeof session.account.firstName === 'string'
    && typeof session.account.lastName === 'string'
    && isAccountRole(session.account.role),
  )
}

function readValidSession(storage: Storage | null): AuthSession | null {
  if (!storage) return null
  try {
    const raw = storage.getItem(SESSION_KEY)
    if (!raw) return null

    const session: unknown = JSON.parse(raw)
    // Keep an expired access token while its refresh token is still usable.
    return isAuthSession(session) && session.refreshExpiresAt > Date.now() ? session : null
  } catch {
    return null
  }
}

function removeStoredSession(storage: Storage | null) {
  try {
    storage?.removeItem(SESSION_KEY)
  } catch {
    // Storage may be unavailable in restricted browser contexts.
  }
}

export const sessionService = {
  read(): AuthSession | null {
    const localStorage = getLocalStorage()
    const localSession = readValidSession(localStorage)
    if (localSession) return localSession
    removeStoredSession(localStorage)
    // Earlier sessionStorage entries did not have refresh tokens and cannot be renewed.
    removeStoredSession(getLegacySessionStorage())
    return null
  },

  save(session: AuthSession) {
    try {
      getLocalStorage()?.setItem(SESSION_KEY, JSON.stringify(session))
    } catch {
      // Keep the in-memory session usable when browser storage is unavailable.
    }
  },

  clear() {
    removeStoredSession(getLocalStorage())
    removeStoredSession(getLegacySessionStorage())
  },
}
