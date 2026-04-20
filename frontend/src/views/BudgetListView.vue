<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { budgetApi } from '@/api/budget'
import { formatMoney } from '@/utils/money'
import { ApiCallError } from '@/types/api'
import type { Budget } from '@/types/domain'
import PeriodPicker from '@/components/PeriodPicker.vue'
import StatusBadge from '@/components/StatusBadge.vue'

const year = ref(2026)
const month = ref(4)
const loading = ref(false)
const error = ref<string | null>(null)
const budgets = ref<Budget[]>([])

const sorted = computed(() =>
  [...budgets.value].sort((a, b) => {
    if (a.departmentCode !== b.departmentCode) return a.departmentCode.localeCompare(b.departmentCode)
    return a.accountCode.localeCompare(b.accountCode)
  }),
)

function executionRateOf(b: Budget): number {
  if (b.adjustedAmountMinor === 0) return 0
  return (b.executedAmountMinor / b.adjustedAmountMinor) * 100
}

async function load() {
  loading.value = true
  error.value = null
  try {
    budgets.value = await budgetApi.findByMonth(year.value, month.value)
  } catch (e) {
    budgets.value = []
    error.value = e instanceof ApiCallError ? `${e.message} (${e.code})` : '불러오기 실패'
  } finally {
    loading.value = false
  }
}

onMounted(load)
watch([year, month], load)
</script>

<template>
  <div class="stack-lg">
    <header class="row" style="justify-content: space-between;">
      <h1>예산</h1>
      <PeriodPicker v-model:year="year" v-model:month="month" />
    </header>

    <div v-if="loading" class="muted">불러오는 중…</div>
    <div v-else-if="error" class="card text-danger">{{ error }}</div>
    <div v-else-if="sorted.length === 0" class="card muted">
      이 기간에 편성된 예산이 없습니다.
    </div>

    <table v-else>
      <thead>
        <tr>
          <th>부서</th>
          <th>계정과목</th>
          <th class="num">편성액</th>
          <th class="num">선점</th>
          <th class="num">집행</th>
          <th class="num">잔여</th>
          <th class="num">집행률</th>
          <th>상태</th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="b in sorted" :key="b.id">
          <td>
            <span class="mono muted">{{ b.departmentCode }}</span><br />
            {{ b.departmentName }}
          </td>
          <td>
            <span class="mono muted">{{ b.accountCode }}</span><br />
            {{ b.accountName }}
          </td>
          <td class="num">{{ formatMoney(b.adjustedAmountMinor) }}</td>
          <td class="num">{{ formatMoney(b.committedAmountMinor) }}</td>
          <td class="num">{{ formatMoney(b.executedAmountMinor) }}</td>
          <td class="num" :class="{ 'text-danger': b.availableAmountMinor < 0 }">
            {{ formatMoney(b.availableAmountMinor) }}
          </td>
          <td class="num">{{ executionRateOf(b).toFixed(1) }}%</td>
          <td><StatusBadge :status="b.status" /></td>
        </tr>
      </tbody>
    </table>
  </div>
</template>

<style scoped>
h1 { margin: 0; }
</style>
