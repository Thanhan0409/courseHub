<script setup lang="ts">
import type { CourseStatus } from '../../../models/course'

defineProps<{ status: CourseStatus }>()

const classes: Record<CourseStatus, string> = {
  'Đã xuất bản': 'published',
  'Chờ duyệt': 'pending',
  'Bản nháp': 'draft',
  'Bị từ chối': 'rejected',
  'Đã ẩn': 'hidden',
}
</script>

<template>
  <span class="status-badge" :class="classes[status]"><i aria-hidden="true" />{{ status }}</span>
</template>
