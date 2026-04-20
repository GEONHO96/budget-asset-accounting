import { api, unwrap } from './client'
import type { TrialBalanceSummary } from '@/types/domain'

export const trialBalanceApi = {
  findByPeriod: (fiscalYear: number, periodMonth: number) =>
    unwrap<TrialBalanceSummary>(
      api.get('/trial-balances', { params: { fiscalYear, periodMonth } }),
    ),
}
