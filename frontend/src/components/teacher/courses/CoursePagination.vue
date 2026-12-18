<script setup lang="ts">
import { computed } from 'vue'
import { ChevronLeft, ChevronRight, ChevronsLeft, ChevronsRight } from 'lucide-vue-next'

type PageItem = number | 'ellipsis-left' | 'ellipsis-right'

const props = withDefaults(
  defineProps<{
    page: number
    pageSize: number
    total: number
    totalPages: number
    itemLabel?: string
  }>(),
  { itemLabel: 'khóa học' },
)

const emit = defineEmits<{
  'update:page': [value: number]
  'update:pageSize': [value: number]
}>()

const safeTotalPages = computed(() => Math.max(1, props.totalPages))

const pageItems = computed<PageItem[]>(() => {
  const total = safeTotalPages.value
  const current = Math.min(Math.max(1, props.page), total)

  if (total <= 5) {
    return Array.from({ length: total }, (_, index) => index + 1)
  }

  const items: PageItem[] = [1]

  if (current <= 3) {
    items.push(2, 3, 'ellipsis-right', total)
    return items
  }

  if (current >= total - 2) {
    items.push('ellipsis-left', total - 2, total - 1, total)
    return items
  }

  items.push('ellipsis-left', current - 1, current, current + 1, 'ellipsis-right', total)
  return items
})

function goToPage(next: number) {
  const clamped = Math.min(Math.max(1, next), safeTotalPages.value)
  if (clamped !== props.page) {
    emit('update:page', clamped)
  }
}
</script>

<template>
  <div class="pagination-row">
    <div class="pagination-meta">
      <span class="pagination-total">
        Tổng cộng <strong>{{ total.toLocaleString('vi-VN') }}</strong> {{ itemLabel }}
      </span>
      <select
        class="pagination-size-select"
        :value="pageSize"
        aria-label="Số mục mỗi trang"
        @change="emit('update:pageSize', Number(($event.target as HTMLSelectElement).value))"
      >
        <option :value="5">5 / trang</option>
        <option :value="10">10 / trang</option>
        <option :value="20">20 / trang</option>
      </select>
    </div>

    <nav class="pagination-controls" aria-label="Phân trang">
      <button
        type="button"
        class="page-btn"
        :disabled="page <= 1"
        aria-label="Trang đầu"
        title="Trang đầu"
        @click="goToPage(1)"
      >
        <ChevronsLeft :size="15" />
      </button>
      <button
        type="button"
        class="page-btn"
        :disabled="page <= 1"
        aria-label="Trang trước"
        title="Trang trước"
        @click="goToPage(page - 1)"
      >
        <ChevronLeft :size="15" />
      </button>

      <template v-for="item in pageItems" :key="String(item)">
        <span v-if="typeof item !== 'number'" class="page-ellipsis" aria-hidden="true">…</span>
        <button
          v-else
          type="button"
          class="page-btn"
          :class="{ active: item === page }"
          :aria-current="item === page ? 'page' : undefined"
          @click="goToPage(item)"
        >
          {{ item }}
        </button>
      </template>

      <button
        type="button"
        class="page-btn"
        :disabled="page >= safeTotalPages"
        aria-label="Trang sau"
        title="Trang sau"
        @click="goToPage(page + 1)"
      >
        <ChevronRight :size="15" />
      </button>
      <button
        type="button"
        class="page-btn"
        :disabled="page >= safeTotalPages"
        aria-label="Trang cuối"
        title="Trang cuối"
        @click="goToPage(safeTotalPages)"
      >
        <ChevronsRight :size="15" />
      </button>
    </nav>
  </div>
</template>
