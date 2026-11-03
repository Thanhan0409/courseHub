import { ref } from 'vue'
import { defineStore } from 'pinia'

// Starter example; replace with domain stores as CourseHub features are built.
export const useCounterStore = defineStore('counter', () => {
  const count = ref(0)

  function increment() {
    count.value++
  }

  return { count, increment }
})
