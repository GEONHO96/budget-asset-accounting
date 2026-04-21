<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import { expenditureApi } from '@/api/expenditure'
import { useAuthStore } from '@/stores/auth'
import { formatMoney } from '@/utils/money'
import { ApiCallError } from '@/types/api'
import type { Expenditure, ExpenditureStatus } from '@/types/domain'
import StatusBadge from '@/components/StatusBadge.vue'

const auth = useAuthStore()
const statusFilter = ref<ExpenditureStatus | ''>('')
const loading = ref(false)
const error = ref<string | null>(null)
const rows = ref<Expenditure[]>([])

const statuses: ExpenditureStatus[] = [
  'DRAFT', 'PENDING', 'APPROVED', 'REJECTED', 'EXECUTED', 'CANCELED',
]

async function load() {
  if (!auth.user) return
  loading.value = true
  error.value = null
  try {
    rows.value = await expenditureApi.findByDrafter(
      auth.user.id,
      statusFilter.value || undefined,
    )
  } catch (e) {
    rows.value = []
    error.value = e instanceof ApiCallError ? `${e.message} (${e.code})` : '불러오기 실패'
  } finally {
    loading.value = false
  }
}

onMounted(load)
watch(statusFilter, load)
</script>

<template>
  <div class="stack-lg">
    <header class="row" style="justify-content: space-between;">
      <h1>지출결의서</h1>
      <div class="row">
        <label class="muted small" for="status-filter">상태</label>
        <select id="status-filter" v-model="statusFilter" style="width: 160px;">
          <option value="">전체</option>
          <option v-for="s in statuses" :key="s" :value="s">{{ s }}</option>
        </select>
        <RouterLink to="/expenditures/new" class="btn-primary">+ 새 기안</RouterLink>
      </div>
    </header>

    <p class="muted">
      현재 로그인 사용자(<strong>{{ auth.user?.name }}</strong>)가 기안한 결의서만 표시됩니다.
    </p>

    <div v-if="loading" class="muted">불러오는 중…</div>
    <div v-else-if="error" class="card text-danger">{{ error }}</div>
    <div v-else-if="rows.length === 0" class="card muted">
      조건에 맞는 지출결의서가 없습니다.
    </div>

    <table v-else>
      <thead>
        <tr>
          <th>문서번호</th>
          <th>제목</th>
          <th>기간</th>
          <th class="num">금액</th>
          <th>상태</th>
          <th>상신 시각</th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="e in rows" :key="e.id">
          <td class="mono">{{ e.docNo }}</td>
          <td>{{ e.title }}</td>
          <td>{{ e.paymentDueDate ?? '-' }}</td>
          <td class="num">{{ formatMoney(e.totalAmountMinor) }}</td>
          <td><StatusBadge :status="e.status" /></td>
          <td class="mono muted small">{{ e.submittedAt ?? '-' }}</td>
        </tr>
      </tbody>
    </table>
  </div>
</template>

<style scoped>
h1 { margin: 0; }
.small { font-size: 12px; }
.btn-primary {
  padding: 8px 14px;
  background: var(--color-primary);
  color: white;
  border-radius: var(--radius);
  font-size: 14px;
}
.btn-primary:hover { background: var(--color-primary-hover); text-decoration: none; }
</style>
