<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { lookupApi, type LookupItem } from '@/api/lookup'
import { expenditureApi, type ExpenditureLineInput } from '@/api/expenditure'
import { formatMoney, todayIso } from '@/utils/money'
import { ApiCallError } from '@/types/api'

const router = useRouter()
const auth = useAuthStore()

const departments = ref<LookupItem[]>([])
const accounts = ref<LookupItem[]>([])        // 비용 리프 계정
const vendors = ref<LookupItem[]>([])

const title = ref('')
const departmentId = ref<number | null>(null)
const vendorId = ref<number | null>(null)
const paymentDueDate = ref<string>(todayIso())

interface LineRow {
  accountId: number | null
  amount: number | null
  description: string
}
const lines = ref<LineRow[]>([{ accountId: null, amount: null, description: '' }])

const submitAfterDraft = ref(true)
const saving = ref(false)
const error = ref<string | null>(null)
const successId = ref<number | null>(null)

const totalAmount = computed(() =>
  lines.value.reduce((sum, l) => sum + (Number(l.amount) || 0), 0),
)

const canSubmit = computed(() => {
  if (!title.value.trim() || !departmentId.value) return false
  const filledLines = lines.value.filter(
    (l) => l.accountId && Number(l.amount) > 0,
  )
  return filledLines.length > 0
})

function addLine() {
  lines.value.push({ accountId: null, amount: null, description: '' })
}
function removeLine(idx: number) {
  if (lines.value.length === 1) return
  lines.value.splice(idx, 1)
}

async function onSubmit() {
  if (!auth.user) return
  error.value = null
  saving.value = true
  successId.value = null
  try {
    const filledLines: ExpenditureLineInput[] = lines.value
      .filter((l) => l.accountId && Number(l.amount) > 0)
      .map((l) => ({
        accountId: l.accountId as number,
        amountMinor: Number(l.amount),
        description: l.description?.trim() || undefined,
      }))

    const created = await expenditureApi.create({
      title: title.value.trim(),
      departmentId: departmentId.value as number,
      drafterId: auth.user.id,
      vendorId: vendorId.value,
      paymentDueDate: paymentDueDate.value || null,
      lines: filledLines,
    })

    if (submitAfterDraft.value) {
      // DRAFT -> PENDING 으로 이어서 상신
      await expenditureApi.submit(created.id)
    }

    successId.value = created.id
    setTimeout(() => router.push({ name: 'expenditures' }), 800)
  } catch (e) {
    if (e instanceof ApiCallError) {
      error.value = `${e.message} (${e.code})`
    } else {
      error.value = '지출결의서 생성에 실패했습니다.'
    }
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  try {
    const [depts, accts, vnds] = await Promise.all([
      lookupApi.departments(),
      lookupApi.accounts('EXPENSE'),
      lookupApi.vendors().catch(() => [] as LookupItem[]),  // 거래처는 없어도 무방
    ])
    departments.value = depts
    accounts.value = accts
    vendors.value = vnds
    // 기본값: 로그인 유저 부서는 프로필에 없으니 첫 항목 선택
    if (depts.length) departmentId.value = depts[0].id
  } catch (e) {
    if (e instanceof ApiCallError) error.value = `룩업 데이터 로딩 실패: ${e.message}`
  }
})
</script>

<template>
  <div class="stack-lg">
    <header class="row" style="justify-content: space-between;">
      <h1>지출결의서 기안</h1>
      <button @click="router.back()">← 돌아가기</button>
    </header>

    <form class="card stack" @submit.prevent="onSubmit">
      <!-- 헤더 정보 -->
      <section class="grid">
        <div class="stack-sm">
          <label for="title">제목 *</label>
          <input id="title" v-model="title" placeholder="예) 부산 출장 경비" required />
        </div>

        <div class="stack-sm">
          <label for="dept">부서 *</label>
          <select id="dept" v-model="departmentId">
            <option :value="null" disabled>선택</option>
            <option v-for="d in departments" :key="d.id" :value="d.id">
              {{ d.code }} · {{ d.name }}
            </option>
          </select>
        </div>

        <div class="stack-sm">
          <label for="vendor">거래처</label>
          <select id="vendor" v-model="vendorId">
            <option :value="null">— 선택 안 함 —</option>
            <option v-for="v in vendors" :key="v.id" :value="v.id">{{ v.name }}</option>
          </select>
        </div>

        <div class="stack-sm">
          <label for="due">지급 예정일 (예산 차감 기간 결정)</label>
          <input id="due" v-model="paymentDueDate" type="date" />
        </div>
      </section>

      <!-- 라인 -->
      <section class="stack-sm">
        <div class="row" style="justify-content: space-between;">
          <strong>지출 라인</strong>
          <button type="button" @click="addLine">+ 라인 추가</button>
        </div>

        <table>
          <thead>
            <tr>
              <th style="width: 30%;">계정과목 (비용)</th>
              <th class="num" style="width: 20%;">금액 (원)</th>
              <th>적요</th>
              <th style="width: 60px;"></th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="(line, idx) in lines" :key="idx">
              <td>
                <select v-model="line.accountId">
                  <option :value="null" disabled>선택</option>
                  <option v-for="a in accounts" :key="a.id" :value="a.id">
                    {{ a.code }} · {{ a.name }}
                  </option>
                </select>
              </td>
              <td class="num">
                <input v-model.number="line.amount" type="number" min="1" step="1" />
              </td>
              <td>
                <input v-model="line.description" placeholder="세부 내역" />
              </td>
              <td>
                <button
                  type="button"
                  class="danger"
                  :disabled="lines.length === 1"
                  @click="removeLine(idx)"
                >×</button>
              </td>
            </tr>
          </tbody>
          <tfoot>
            <tr>
              <td><strong>합계</strong></td>
              <td class="num"><strong>{{ formatMoney(totalAmount) }}</strong></td>
              <td colspan="2" class="muted">
                백엔드는 합계가 라인 합과 일치하는지 검증합니다.
              </td>
            </tr>
          </tfoot>
        </table>
      </section>

      <!-- 옵션 -->
      <section class="row" style="gap: 12px;">
        <label class="checkbox">
          <input v-model="submitAfterDraft" type="checkbox" />
          생성 후 바로 결재 상신 (DRAFT → PENDING)
        </label>
      </section>

      <!-- 에러/성공 -->
      <div v-if="error" class="error">{{ error }}</div>
      <div v-if="successId" class="success">
        생성 완료 (id={{ successId }}). 목록으로 이동합니다…
      </div>

      <!-- 액션 -->
      <div class="row end">
        <button type="button" @click="router.back()">취소</button>
        <button type="submit" class="primary" :disabled="!canSubmit || saving">
          {{ saving ? '저장 중…' : (submitAfterDraft ? '기안 + 상신' : '기안 (DRAFT)') }}
        </button>
      </div>
    </form>
  </div>
</template>

<style scoped>
h1 { margin: 0; }
.grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 16px;
}
.grid > * { min-width: 0; }

label {
  display: block;
  font-size: 12px;
  color: var(--color-text-muted);
}

.checkbox {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  color: var(--color-text);
}
.checkbox input { width: auto; }

button.danger {
  color: var(--color-danger);
  border-color: #f5d8d6;
}

.error {
  color: var(--color-danger);
  background: #fde8e6;
  padding: 8px 10px;
  border-radius: var(--radius);
  font-size: 13px;
}
.success {
  color: var(--color-success);
  background: #d6ebde;
  padding: 8px 10px;
  border-radius: var(--radius);
  font-size: 13px;
}

tfoot td { border-top: 2px solid var(--color-border); }
</style>
