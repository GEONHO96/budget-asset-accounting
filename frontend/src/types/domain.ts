// =============================================================================
// 도메인 타입. 백엔드 DTO 와 1:1 매핑.
// =============================================================================

// ---- Auth ----
export interface UserInfo {
  id: number
  email: string
  name: string
  role: 'USER' | 'APPROVER' | 'ACCOUNTANT' | 'ADMIN'
}

export interface LoginResponse {
  accessToken: string
  expiresInSeconds: number
  user: UserInfo
}

// ---- Budget ----
export type BudgetStatus = 'DRAFT' | 'CONFIRMED' | 'FROZEN'

export interface Budget {
  id: number
  fiscalYear: number
  periodMonth: number
  departmentId: number
  departmentCode: string
  departmentName: string
  accountId: number
  accountCode: string
  accountName: string
  initialAmountMinor: number
  adjustedAmountMinor: number
  executedAmountMinor: number
  committedAmountMinor: number
  availableAmountMinor: number
  status: BudgetStatus
}

// ---- Expenditure ----
export type ExpenditureStatus =
  | 'DRAFT'
  | 'PENDING'
  | 'APPROVED'
  | 'REJECTED'
  | 'EXECUTED'
  | 'CANCELED'

export interface ExpenditureLine {
  id: number
  lineNo: number
  accountId: number
  accountCode: string
  accountName: string
  departmentId?: number | null
  departmentCode?: string | null
  amountMinor: number
  description?: string | null
}

export interface Expenditure {
  id: number
  docNo: string
  title: string
  departmentId: number
  departmentName: string
  drafterId: number
  drafterName: string
  vendorId?: number | null
  vendorName?: string | null
  totalAmountMinor: number
  paymentDueDate?: string | null
  status: ExpenditureStatus
  submittedAt?: string | null
  postedVoucherId?: number | null
  lines: ExpenditureLine[]
}

// ---- Trial Balance ----
export type NormalBalance = 'DEBIT' | 'CREDIT'

export interface TrialBalanceSnapshot {
  id: number
  periodId: number
  accountId: number
  accountCode: string
  accountName: string
  accountNormalBalance: NormalBalance
  departmentId?: number | null
  departmentCode?: string | null
  openingBalanceMinor: number
  debitSumMinor: number
  creditSumMinor: number
  closingBalanceMinor: number
  generatedAt: string
}

export interface TrialBalanceSummary {
  periodId: number
  fiscalYear: number
  periodMonth: number
  totalDebitMinor: number
  totalCreditMinor: number
  balanced: boolean
  rowCount: number
  snapshots: TrialBalanceSnapshot[]
}
