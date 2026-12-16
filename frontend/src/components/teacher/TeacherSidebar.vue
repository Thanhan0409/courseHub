<script setup lang="ts">
import { BookOpen, DollarSign, GraduationCap, HelpCircle, LayoutDashboard, MoreHorizontal, Settings, Users, X } from 'lucide-vue-next'

defineProps<{ open: boolean }>()
const emit = defineEmits<{ close: [] }>()

const navItems = [
  { label: 'Tổng quan', icon: LayoutDashboard },
  { label: 'Khóa học', icon: BookOpen, active: true, to: '/teacher/courses' },
  { label: 'Quiz tương tác', icon: HelpCircle, to: '/quiz' },
  { label: 'Học viên', icon: Users },
  { label: 'Buổi học trực tuyến', icon: GraduationCap },
  { label: 'Phân tích doanh thu', icon: DollarSign },
]
</script>

<template>
  <button class="sidebar-scrim" :class="{ show: open }" aria-label="Đóng menu" @click="emit('close')" />
  <aside class="teacher-sidebar" :class="{ open }">
    <div class="sidebar-brand">
      <div class="brand-mark"><BookOpen :size="18" /></div>
      <div><strong>CourseHub</strong><span>Teacher Studio</span></div>
      <button class="sidebar-close d-lg-none" aria-label="Đóng menu" @click="emit('close')"><X :size="18" /></button>
    </div>
    <nav class="sidebar-nav" aria-label="Điều hướng giảng viên">
      <template v-for="item in navItems" :key="item.label">
        <RouterLink v-if="item.to" :to="item.to" :class="{ active: item.active }" @click="emit('close')">
          <component :is="item.icon" :size="17" /><span>{{ item.label }}</span><span v-if="item.active" class="active-pip" />
        </RouterLink>
        <a v-else href="#" :class="{ active: item.active }" @click.prevent>
          <component :is="item.icon" :size="17" /><span>{{ item.label }}</span><span v-if="item.active" class="active-pip" />
        </a>
      </template>
    </nav>
    <div class="sidebar-bottom">
      <a href="#" @click.prevent><Settings :size="17" /> Cài đặt</a>
      <div class="profile-mini">
        <div class="avatar">AM</div>
        <div><strong>Alex Morgan</strong><span>Giảng viên</span></div>
        <MoreHorizontal :size="17" />
      </div>
    </div>
  </aside>
</template>
