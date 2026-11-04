<script setup lang="ts">
import { useCounterStore } from '../stores/counter'
import { RouterLink } from 'vue-router'

const counter = useCounterStore()
</script>

<template>
  <main class="starter">
    <p class="eyebrow">CÙNG NHAU HỌC HỎI</p>
    <h1>CourseHub</h1>
    <p>Nền tảng khóa học trực tuyến.</p>
    <RouterLink to="/auth">Đăng nhập hoặc tạo tài khoản</RouterLink>
    <button type="button" @click="counter.increment()">
      Số lần nhấn: {{ counter.count }}
    </button>
    <p class="hint">Trang khởi tạo — các tính năng sẽ được phát triển ở bước tiếp theo.</p>
  </main>
</template>
