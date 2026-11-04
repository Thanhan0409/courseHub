import type { AuthSession } from '../models/authSession'

const SESSION_KEY = 'coursehub.auth.session'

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
    && typeof session.tokenType === 'string'
    && typeof session.expiresAt === 'number'
    && session.account
    && typeof session.account.id === 'string'
    && typeof session.account.email === 'string'
    && typeof session.account.firstName === 'string'
    && typeof session.account.lastName === 'string',
  )
}

function readValidSession(storage: Storage | null): AuthSession | null {
  if (!storage) return null
  try {
    const raw = storage.getItem(SESSION_KEY)
    if (!raw) return null

    const session: unknown = JSON.parse(raw)
    return isAuthSession(session) && session.expiresAt > Date.now() ? session : null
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

    // Migrate a valid session created by the former tab-scoped implementation.
    const legacyStorage = getLegacySessionStorage()
    const legacySession = readValidSession(legacyStorage)
    if (!legacySession) {
      removeStoredSession(legacyStorage)
      return null
    }

    try {
      localStorage?.setItem(SESSION_KEY, JSON.stringify(legacySession))
    } catch {
      // Keep using the legacy session in this tab if shared storage is unavailable.
    }
    removeStoredSession(legacyStorage)
    return legacySession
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
