<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useAuthStore } from '@/stores/auth'
import { budgetApi } from '@/api/budget'
import { trialBalanceApi } from '@/api/trialBalance'
import { formatMoney } from '@/utils/money'
import { ApiCallError } from '@/types/api'
import type { Budget, TrialBalanceSummary } from '@/types/domain'
import StatusBadge from '@/components/StatusBadge.vue'

const auth = useAuthStore()

const year = ref(2026)
const month = ref(4)
const budgets = ref<Budget[]>([])
const trialBalance = ref<TrialBalanceSummary | null>(null)
const trialBalanceError = ref<string | null>(null)
const loading = ref(false)

const budgetTotals = computed(() => {
  return budgets.value.reduce(
    (acc, b) => {
      acc.adjusted += b.adjustedAmountMinor
      acc.committed += b.committedAmountMinor
      acc.executed += b.executedAmountMinor
      acc.available += b.availableAmountMinor
      return acc
    },
    { adjusted: 0, committed: 0, executed: 0, available: 0 },
  )
})

const executionRate = computed(() => {
  const t = budgetTotals.value
  if (t.adjusted === 0) return 0
  return (t.executed / t.adjusted) * 100
})

async function load() {
  loading.value = true
  trialBalanceError.value = null
  try {
    budgets.value = await budgetApi.findByMonth(year.value, month.value)
  } catch (e) {
    budgets.value = []
    if (e instanceof ApiCallError) console.warn('예산 조회 실패:', e.message)
  }
  try {
    trialBalance.value = await trialBalanceApi.findByPeriod(year.value, month.value)
  } catch (e) {
    trialBalance.value = null
    if (e instanceof ApiCallError) {
      trialBalanceError.value = e.code === 'MST-003' ? '해당 월이 아직 마감되지 않았거나 시산표가 없습니다.' : e.message
    }
  }
  loading.value = false
}

onMounted(load)
</script>

<template>
  <div class="stack-lg">
    <header>
      <h1>대시보드</h1>
      <p class="muted">{{ auth.user?.name }}님, 환영합니다.</p>
    </header>

    <!-- KPI -->
    <div class="kpi-grid">
      <div class="card kpi">
        <div class="muted">편성 예산 ({{ year }}-{{ String(month).padStart(2, '0') }})</div>
        <div class="value">{{ formatMoney(budgetTotals.adjusted) }}</div>
        <div class="muted small">{{ budgets.length }}개 부서·계정 조합</div>
      </div>
      <div class="card kpi">
        <div class="muted">집행 완료 (executed)</div>
        <div class="value">{{ formatMoney(budgetTotals.executed) }}</div>
        <div class="muted small">집행률 {{ executionRate.toFixed(1) }}%</div>
      </div>
      <div class="card kpi">
        <div class="muted">선점 (committed)</div>
        <div class="value">{{ formatMoney(budgetTotals.committed) }}</div>
        <div class="muted small">승인됐으나 아직 전기 전</div>
      </div>
      <div class="card kpi">
        <div class="muted">잔여</div>
        <div class="value">{{ formatMoney(budgetTotals.available) }}</div>
        <div class="muted small">adjusted − committed − executed</div>
      </div>
    </div>

    <!-- 시산표 요약 -->
    <section class="card stack">
      <header class="row" style="justify-content: space-between;">
        <h2>시산표 현황</h2>
        <StatusBadge v-if="trialBalance" :status="trialBalance.balanced ? 'OPEN' : 'REJECTED'" />
      </header>
      <div v-if="trialBalance">
        <div class="row" style="gap: 32px;">
          <div>
            <div class="muted small">차변 합계</div>
            <div class="mono big">{{ formatMoney(trialBalance.totalDebitMinor) }}</div>
          </div>
          <div>
            <div class="muted small">대변 합계</div>
            <div class="mono big">{{ formatMoney(trialBalance.totalCreditMinor) }}</div>
          </div>
          <div>
            <div class="muted small">균형</div>
            <div class="big" :class="trialBalance.balanced ? 'text-success' : 'text-danger'">
              {{ trialBalance.balanced ? '✓ 일치' : '✗ 불일치' }}
            </div>
          </div>
          <div>
            <div class="muted small">계정·부서 조합</div>
            <div class="big mono">{{ trialBalance.rowCount }}</div>
          </div>
        </div>
      </div>
      <div v-else-if="trialBalanceError" class="muted">
        {{ trialBalanceError }}
      </div>
      <div v-else-if="loading" class="muted">불러오는 중…</div>
    </section>
  </div>
</template>

<style scoped>
h1 { margin: 0; }
h2 { margin: 0; font-size: 18px; }

.kpi-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 16px;
}

.kpi .value {
  font-size: 24px;
  font-weight: 600;
  font-family: var(--font-mono);
  margin: 8px 0 4px;
}
.kpi .small { font-size: 12px; }

.big {
  font-size: 22px;
  font-weight: 600;
}
.small { font-size: 12px; }

@media (max-width: 900px) {
  .kpi-grid { grid-template-columns: repeat(2, 1fr); }
}
</style>
