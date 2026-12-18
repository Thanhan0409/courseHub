<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  BookOpen,
  DollarSign,
  GraduationCap,
  HelpCircle,
  LayoutDashboard,
  LogOut,
  Users,
  X,
} from 'lucide-vue-next'
import { useAuthStore } from '../../stores/auth'

defineProps<{ open: boolean }>()
const emit = defineEmits<{ close: [] }>()

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const displayName = computed(() => {
  if (!auth.account) return 'Giảng viên'
  return `${auth.account.firstName} ${auth.account.lastName}`.trim() || auth.account.email
})

const initials = computed(() => {
  const parts = displayName.value.split(/\s+/).filter(Boolean)
  if (parts.length >= 2) {
    return `${parts[0]?.[0] ?? ''}${parts[parts.length - 1]?.[0] ?? ''}`.toUpperCase()
  }
  return displayName.value.slice(0, 2).toUpperCase() || 'GV'
})

const roleLabel = computed(() =>
  auth.account?.role === 'ADMIN' ? 'Quản trị viên' : 'Giảng viên',
)

const navItems = computed(() => [
  { label: 'Tổng quan', icon: LayoutDashboard, soon: true },
  {
    label: 'Khóa học',
    icon: BookOpen,
    active: route.path.startsWith('/teacher/courses'),
    to: '/teacher/courses',
  },
  {
    label: 'Quiz tương tác',
    icon: HelpCircle,
    active: route.path.startsWith('/quiz'),
    to: '/quiz',
  },
  { label: 'Học viên', icon: Users, soon: true },
  { label: 'Buổi học trực tuyến', icon: GraduationCap, soon: true },
  { label: 'Phân tích doanh thu', icon: DollarSign, soon: true },
])

async function signOut() {
  auth.logout()
  emit('close')
  await router.replace({ name: 'auth' })
}
</script>

<template>
  <button class="sidebar-scrim" :class="{ show: open }" aria-label="Đóng menu" @click="emit('close')" />
  <aside class="teacher-sidebar" :class="{ open }">
    <div class="sidebar-brand">
      <div class="brand-mark"><BookOpen :size="19" /></div>
      <div><strong>CourseHub</strong><span>Teacher Studio</span></div>
      <button class="sidebar-close d-lg-none" type="button" aria-label="Đóng menu" @click="emit('close')"><X :size="18" /></button>
    </div>
    <nav class="sidebar-nav" aria-label="Điều hướng giảng viên">
      <template v-for="item in navItems" :key="item.label">
        <RouterLink v-if="item.to" :to="item.to" :class="{ active: item.active }" @click="emit('close')">
          <component :is="item.icon" :size="18" />
          <span>{{ item.label }}</span>
          <span v-if="item.active" class="active-pip" />
        </RouterLink>
        <a v-else href="#" class="nav-soon" :class="{ active: item.active }" @click.prevent>
          <component :is="item.icon" :size="18" />
          <span>{{ item.label }}</span>
        </a>
      </template>
    </nav>
    <div class="sidebar-bottom">
      <div class="profile-mini">
        <div class="avatar">{{ initials }}</div>
        <div class="profile-copy"><strong>{{ displayName }}</strong><span>{{ roleLabel }}</span></div>
        <button class="sidebar-logout-btn" type="button" aria-label="Đăng xuất" title="Đăng xuất" @click="signOut">
          <LogOut :size="16" />
        </button>
      </div>
    </div>
  </aside>
</template>
