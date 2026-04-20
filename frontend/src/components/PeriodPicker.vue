<script setup lang="ts">
/**
 * 연도·월 선택기. 거의 모든 화면에서 공통으로 쓰이는 필터.
 * v-model 로 { year, month } 을 관리.
 */
defineProps<{
  year: number
  month: number
}>()

const emit = defineEmits<{
  (e: 'update:year', value: number): void
  (e: 'update:month', value: number): void
}>()

const months = Array.from({ length: 12 }, (_, i) => i + 1)
const years = [2024, 2025, 2026, 2027]
</script>

<template>
  <div class="picker row">
    <select :value="year" @change="emit('update:year', Number(($event.target as HTMLSelectElement).value))">
      <option v-for="y in years" :key="y" :value="y">{{ y }}년</option>
    </select>
    <select :value="month" @change="emit('update:month', Number(($event.target as HTMLSelectElement).value))">
      <option v-for="m in months" :key="m" :value="m">{{ m }}월</option>
    </select>
  </div>
</template>

<style scoped>
.picker select { width: auto; min-width: 100px; }
</style>
