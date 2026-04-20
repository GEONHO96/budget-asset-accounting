<script setup lang="ts">
import { computed } from 'vue'

const props = defineProps<{ status: string }>()

const colorMap: Record<string, { bg: string; fg: string }> = {
  // Budget
  DRAFT: { bg: '#f0f2f5', fg: '#5b6478' },
  CONFIRMED: { bg: '#d6ebde', fg: '#1c8a4a' },
  FROZEN: { bg: '#dbe7f5', fg: '#2b6fb5' },
  // Expenditure
  PENDING: { bg: '#fff2d4', fg: '#b56700' },
  APPROVED: { bg: '#d6ebde', fg: '#1c8a4a' },
  REJECTED: { bg: '#f5d8d6', fg: '#b3261e' },
  EXECUTED: { bg: '#dbe7f5', fg: '#2b6fb5' },
  CANCELED: { bg: '#f0f2f5', fg: '#5b6478' },
  // Period / Voucher
  OPEN: { bg: '#d6ebde', fg: '#1c8a4a' },
  CLOSED: { bg: '#dbe7f5', fg: '#2b6fb5' },
  LOCKED: { bg: '#f0f2f5', fg: '#5b6478' },
  POSTED: { bg: '#d6ebde', fg: '#1c8a4a' },
  REVERSED: { bg: '#f5d8d6', fg: '#b3261e' },
}

const style = computed(() => colorMap[props.status] ?? { bg: '#f0f2f5', fg: '#5b6478' })
</script>

<template>
  <span class="badge" :style="{ background: style.bg, color: style.fg }">
    {{ status }}
  </span>
</template>

<style scoped>
.badge {
  display: inline-block;
  padding: 2px 8px;
  border-radius: 10px;
  font-size: 12px;
  font-weight: 500;
  white-space: nowrap;
}
</style>
