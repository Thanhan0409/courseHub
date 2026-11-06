<script setup lang="ts">
import { ChevronLeft, ChevronRight } from 'lucide-vue-next'

const props = withDefaults(defineProps<{ page: number; pageSize: number; total: number; totalPages: number; itemLabel?: string }>(), { itemLabel: 'khóa học' })
const emit = defineEmits<{ 'update:page': [value: number]; 'update:pageSize': [value: number] }>()

const firstItem = () => props.total === 0 ? 0 : (props.page - 1) * props.pageSize + 1
const lastItem = () => Math.min(props.page * props.pageSize, props.total)
</script>

<template>
  <div class="pagination-row">
    <span>Đang hiển thị {{ firstItem() }}–{{ lastItem() }} trên {{ total }} {{ itemLabel }}</span>
    <div class="pagination-controls">
      <select :value="pageSize" aria-label="Số khóa học mỗi trang" @change="emit('update:pageSize', Number(($event.target as HTMLSelectElement).value))">
        <option :value="5">5 / trang</option>
        <option :value="10">10 / trang</option>
      </select>
      <button :disabled="page <= 1" aria-label="Trang trước" @click="emit('update:page', page - 1)"><ChevronLeft :size="16" /></button>
      <span class="page-current">{{ page }}</span>
      <button :disabled="page >= totalPages" aria-label="Trang sau" @click="emit('update:page', page + 1)"><ChevronRight :size="16" /></button>
    </div>
  </div>
</template>
