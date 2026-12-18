<script setup lang="ts">
import { BookOpen, CheckCircle2, Clock3, FileText } from 'lucide-vue-next'
import type { CourseSummary } from '../../../models/course'

defineProps<{ summary: CourseSummary }>()

const formatNumber = (value: number) => value.toLocaleString('vi-VN')
</script>

<template>
  <div class="summary-grid">
    <div v-for="item in [
      { icon: BookOpen, label: 'Tổng khóa học', value: summary.total, tone: 'violet' },
      { icon: CheckCircle2, label: 'Đã xuất bản', value: summary.published, tone: 'green' },
      { icon: Clock3, label: 'Chờ duyệt', value: summary.pending, tone: 'amber' },
      { icon: FileText, label: 'Bản nháp', value: summary.draft, tone: 'blue' },
    ]" :key="item.label" class="summary-card">
      <div class="summary-icon" :class="item.tone"><component :is="item.icon" :size="18" /></div>
      <div><span>{{ item.label }}</span><strong>{{ formatNumber(item.value) }}</strong></div>
    </div>
  </div>
</template>
