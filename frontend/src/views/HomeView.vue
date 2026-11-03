<script setup lang="ts">
import { useCounterStore } from '../stores/counter'

const counter = useCounterStore()
</script>

<template>
  <main class="starter">
    <p class="eyebrow">CÙNG NHAU HỌC HỎI</p>
    <h1>CourseHub</h1>
    <p>Nền tảng khóa học trực tuyến.</p>
    <button type="button" @click="counter.increment()">
      Số lần nhấn: {{ counter.count }}
    </button>
    <p class="hint">Trang khởi tạo — các tính năng sẽ được phát triển ở bước tiếp theo.</p>
  </main>
</template>
