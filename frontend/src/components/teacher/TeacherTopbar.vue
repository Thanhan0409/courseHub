<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  ArrowLeftRight,
  Bell,
  ChevronDown,
  CircleHelp,
  GraduationCap,
  LogOut,
  Menu,
  Moon,
  Settings,
  Sun,
  User,
} from 'lucide-vue-next'
import { useTeacherTheme } from '../../composables/useTeacherTheme'
import { useAuthStore } from '../../stores/auth'

defineEmits<{ 'open-sidebar': [] }>()

const auth = useAuthStore()
const router = useRouter()
const { theme, toggleTheme } = useTeacherTheme()

const menuOpen = ref(false)
const menuRef = ref<HTMLElement | null>(null)
const comingSoonNotice = ref('')
let noticeTimer: ReturnType<typeof setTimeout> | undefined

const displayName = computed(() => {
  if (!auth.account) return 'Giảng viên'
  return `${auth.account.firstName} ${auth.account.lastName}`.trim() || auth.account.email
})

const email = computed(() => auth.account?.email ?? '')

const roleLabel = computed(() =>
  auth.account?.role === 'ADMIN' ? 'Quản trị viên' : 'Giảng viên',
)

const initials = computed(() => {
  const parts = displayName.value.split(/\s+/).filter(Boolean)
  if (parts.length >= 2) {
    return `${parts[0]?.[0] ?? ''}${parts[parts.length - 1]?.[0] ?? ''}`.toUpperCase()
  }
  return displayName.value.slice(0, 2).toUpperCase() || 'GV'
})

function handleOutsideClick(event: MouseEvent) {
  if (!menuOpen.value) return
  const target = event.target as Node | null
  if (menuRef.value && target && !menuRef.value.contains(target)) {
    menuOpen.value = false
  }
}

function handleEscape(event: KeyboardEvent) {
  if (event.key === 'Escape') {
    menuOpen.value = false
  }
}

onMounted(() => {
  document.addEventListener('mousedown', handleOutsideClick)
  document.addEventListener('keydown', handleEscape)
})

onBeforeUnmount(() => {
  document.removeEventListener('mousedown', handleOutsideClick)
  document.removeEventListener('keydown', handleEscape)
  if (noticeTimer) clearTimeout(noticeTimer)
})

function notifyComingSoon(label: string) {
  menuOpen.value = false
  comingSoonNotice.value = `Tính năng “${label}” sẽ sớm được triển khai.`
  if (noticeTimer) clearTimeout(noticeTimer)
  noticeTimer = setTimeout(() => {
    comingSoonNotice.value = ''
  }, 3200)
}

async function goToStudentSpace() {
  menuOpen.value = false
  await router.push({ name: 'student-overview' })
}

async function signOut() {
  menuOpen.value = false
  auth.logout()
  await router.replace({ name: 'auth' })
}
</script>

<template>
  <header class="topbar">
    <div class="topbar-left">
      <button
        class="mobile-menu d-lg-none"
        type="button"
        aria-label="Mở menu điều hướng"
        @click="$emit('open-sidebar')"
      >
        <Menu :size="20" />
      </button>

      <button class="switch-student-btn" type="button" @click="goToStudentSpace">
        <span class="switch-icon"><GraduationCap :size="15" /></span>
        <span class="switch-text">Về trang học viên</span>
        <ArrowLeftRight :size="13" class="switch-arrow" />
      </button>
    </div>

    <div class="topbar-actions">
      <div v-if="comingSoonNotice" class="topbar-toast" role="status">
        {{ comingSoonNotice }}
      </div>

      <button
        class="theme-toggle-btn"
        type="button"
        :aria-label="theme === 'dark' ? 'Chuyển sang giao diện sáng' : 'Chuyển sang giao diện tối'"
        :title="theme === 'dark' ? 'Giao diện sáng' : 'Giao diện tối'"
        @click="toggleTheme"
      >
        <Sun v-if="theme === 'dark'" :size="17" />
        <Moon v-else :size="17" />
        <span class="theme-toggle-label">{{ theme === 'dark' ? 'Sáng' : 'Tối' }}</span>
      </button>

      <div ref="menuRef" class="avatar-menu-wrap">
        <button
          class="avatar-trigger"
          type="button"
          :aria-expanded="menuOpen"
          aria-haspopup="menu"
          :aria-label="`Tài khoản ${displayName}`"
          @click="menuOpen = !menuOpen"
        >
          <span class="top-avatar">{{ initials }}</span>
          <span class="avatar-trigger-meta">
            <strong>{{ displayName }}</strong>
            <small>{{ roleLabel }}</small>
          </span>
          <ChevronDown :size="14" class="avatar-chevron" :class="{ open: menuOpen }" />
        </button>

        <div v-if="menuOpen" class="avatar-dropdown" role="menu">
          <div class="avatar-dropdown-header">
            <div class="dropdown-avatar-lg">{{ initials }}</div>
            <div class="dropdown-user-copy">
              <strong>{{ displayName }}</strong>
              <span>{{ email }}</span>
              <em class="dropdown-role-pill">{{ roleLabel }}</em>
            </div>
          </div>

          <div class="dropdown-section">
            <button type="button" role="menuitem" @click="notifyComingSoon('Hồ sơ giảng viên')">
              <User :size="15" />
              <span>Hồ sơ giảng viên</span>
              <em class="soon-tag">Sắp có</em>
            </button>
            <button type="button" role="menuitem" @click="notifyComingSoon('Thông báo')">
              <Bell :size="15" />
              <span>Thông báo</span>
              <em class="soon-tag">Sắp có</em>
            </button>
            <button type="button" role="menuitem" @click="notifyComingSoon('Cài đặt tài khoản')">
              <Settings :size="15" />
              <span>Cài đặt tài khoản</span>
              <em class="soon-tag">Sắp có</em>
            </button>
            <button type="button" role="menuitem" @click="notifyComingSoon('Trung tâm trợ giúp')">
              <CircleHelp :size="15" />
              <span>Trung tâm trợ giúp</span>
              <em class="soon-tag">Sắp có</em>
            </button>
          </div>

          <div class="dropdown-divider" />

          <div class="dropdown-section">
            <button type="button" role="menuitem" @click="goToStudentSpace">
              <GraduationCap :size="15" />
              <span>Chuyển sang Học viên</span>
            </button>
            <button type="button" role="menuitem" class="danger-item" @click="signOut">
              <LogOut :size="15" />
              <span>Đăng xuất</span>
            </button>
          </div>
        </div>
      </div>
    </div>
  </header>
</template>
