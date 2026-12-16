<script setup lang="ts">
withDefaults(
  defineProps<{
    compact?: boolean
    to?: string
  }>(),
  {
    compact: false,
    to: '/quiz',
  },
)
</script>

<template>
  <RouterLink :to="to" class="quiz-logo" :class="{ compact }" aria-label="CourseHub Quiz">
    <span class="letter q">Q</span>
    <span class="letter u">U</span>
    <span class="letter i">I</span>
    <span class="letter z">Z</span>
    <span class="suffix">.hub</span>
  </RouterLink>
</template>

<style scoped>
.quiz-logo {
  display: inline-flex;
  align-items: baseline;
  text-decoration: none;
  font-family: 'Nunito', sans-serif;
  font-weight: 900;
  font-size: 32px;
  line-height: 1;
  letter-spacing: -0.04em;
  user-select: none;
  flex-shrink: 0;
}

.quiz-logo.compact {
  font-size: 23px;
}

.letter {
  display: inline-block;
  -webkit-text-stroke: 2.5px #0b1618;
  paint-order: stroke fill;
  text-shadow: 0 3px 0 #0b1618;
}

.quiz-logo.compact .letter {
  -webkit-text-stroke: 2px #0b1618;
  text-shadow: 0 2px 0 #0b1618;
}

.letter.q {
  color: #ff94ab;
  transform: rotate(-5deg);
}

.letter.u {
  color: #ffc679;
  transform: rotate(3deg);
}

.letter.i {
  color: #c6ea84;
  transform: rotate(-2deg);
}

.letter.z {
  color: #6feeff;
  transform: rotate(4deg);
}

.suffix {
  margin-left: 1px;
  font-size: 0.62em;
  color: #fffae6;
  -webkit-text-stroke: 2px #0b1618;
  paint-order: stroke fill;
  text-shadow: 0 2px 0 #0b1618;
}
</style>
