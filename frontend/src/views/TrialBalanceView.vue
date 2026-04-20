<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { trialBalanceApi } from '@/api/trialBalance'
import { formatMoney } from '@/utils/money'
import { ApiCallError } from '@/types/api'
import type { TrialBalanceSummary } from '@/types/domain'
import PeriodPicker from '@/components/PeriodPicker.vue'
import StatusBadge from '@/components/StatusBadge.vue'

const year = ref(2026)
const month = ref(9)  // V2 시드 기준 마감 가능한 기간 중 하나 (테스트 편의)
const loading = ref(false)
const error = ref<string | null>(null)
const summary = ref<TrialBalanceSummary | null>(null)

async function load() {
  loading.value = true
  error.value = null
  try {
    summary.value = await trialBalanceApi.findByPeriod(year.value, month.value)
  } catch (e) {
    summary.value = null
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
      <h1>시산표</h1>
      <PeriodPicker v-model:year="year" v-model:month="month" />
    </header>

    <p class="muted">
      월마감 배치(<code class="mono">POST /api/batch/closing</code>) 실행 시 생성된 스냅샷을 조회합니다.
      계정은 <strong>debit-positive</strong> 부호 — 자산·비용은 양수, 부채·자본·수익은 음수가 자연.
    </p>

    <div v-if="loading" class="muted">불러오는 중…</div>
    <div v-else-if="error" class="card text-danger">{{ error }}</div>

    <template v-else-if="summary && summary.rowCount > 0">
      <!-- 요약 카드 -->
      <section class="card summary-grid">
        <div>
          <div class="muted small">차변 총합</div>
          <div class="mono big">{{ formatMoney(summary.totalDebitMinor) }}</div>
        </div>
        <div>
          <div class="muted small">대변 총합</div>
          <div class="mono big">{{ formatMoney(summary.totalCreditMinor) }}</div>
        </div>
        <div>
          <div class="muted small">균형 검증</div>
          <div class="big" :class="summary.balanced ? 'text-success' : 'text-danger'">
            <StatusBadge :status="summary.balanced ? 'POSTED' : 'REJECTED'" />
            <span style="margin-left: 6px;">{{ summary.balanced ? '일치' : '불일치' }}</span>
          </div>
        </div>
        <div>
          <div class="muted small">행 수</div>
          <div class="big mono">{{ summary.rowCount }}</div>
        </div>
      </section>

      <!-- 계정별 상세 -->
      <table>
        <thead>
          <tr>
            <th>계정코드</th>
            <th>계정명</th>
            <th>정상방향</th>
            <th>부서</th>
            <th class="num">기초</th>
            <th class="num">차변</th>
            <th class="num">대변</th>
            <th class="num">기말</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="s in summary.snapshots" :key="s.id">
            <td class="mono">{{ s.accountCode }}</td>
            <td>{{ s.accountName }}</td>
            <td><span class="muted small">{{ s.accountNormalBalance }}</span></td>
            <td class="mono muted">{{ s.departmentCode ?? '—' }}</td>
            <td class="num">{{ formatMoney(s.openingBalanceMinor) }}</td>
            <td class="num">{{ formatMoney(s.debitSumMinor) }}</td>
            <td class="num">{{ formatMoney(s.creditSumMinor) }}</td>
            <td class="num">{{ formatMoney(s.closingBalanceMinor) }}</td>
          </tr>
        </tbody>
      </table>
    </template>

    <div v-else-if="summary" class="card muted">
      이 기간은 아직 마감되지 않았거나 생성된 스냅샷이 없습니다.
    </div>
  </div>
</template>

<style scoped>
h1 { margin: 0; }
.summary-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 16px;
}
.big { font-size: 22px; font-weight: 600; }
.small { font-size: 12px; }
code { background: #f0f2f5; padding: 1px 4px; border-radius: 3px; }
</style>
