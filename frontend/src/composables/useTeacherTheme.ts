import { ref } from 'vue'

export type TeacherTheme = 'light' | 'dark'

const THEME_STORAGE_KEY = 'coursehub.teacher.theme'

function readStoredTheme(): TeacherTheme {
  try {
    if (typeof window === 'undefined') return 'light'
    const stored = window.localStorage.getItem(THEME_STORAGE_KEY)
    return stored === 'dark' ? 'dark' : 'light'
  } catch {
    return 'light'
  }
}

const theme = ref<TeacherTheme>(readStoredTheme())

function applyTheme(next: TeacherTheme) {
  theme.value = next
  if (typeof document !== 'undefined') {
    document.documentElement.dataset.teacherTheme = next
  }
  try {
    if (typeof window !== 'undefined') {
      window.localStorage.setItem(THEME_STORAGE_KEY, next)
    }
  } catch {
    // Ignore storage errors in restricted browser contexts.
  }
}

export function useTeacherTheme() {
  if (typeof document !== 'undefined' && !document.documentElement.dataset.teacherTheme) {
    document.documentElement.dataset.teacherTheme = theme.value
  }

  function toggleTheme() {
    applyTheme(theme.value === 'dark' ? 'light' : 'dark')
  }

  function setTheme(next: TeacherTheme) {
    applyTheme(next)
  }

  return {
    theme,
    toggleTheme,
    setTheme,
  }
}
