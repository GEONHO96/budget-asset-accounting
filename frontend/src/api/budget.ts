import { api, unwrap } from './client'
import type { Budget } from '@/types/domain'

export const budgetApi = {
  findByMonth: (fiscalYear: number, periodMonth: number) =>
    unwrap<Budget[]>(api.get('/budgets', { params: { fiscalYear, periodMonth } })),

  findByDepartment: (fiscalYear: number, departmentId: number) =>
    unwrap<Budget[]>(api.get('/budgets', { params: { fiscalYear, departmentId } })),

  findOne: (id: number) => unwrap<Budget>(api.get(`/budgets/${id}`)),

  create: (req: {
    fiscalYear: number
    periodMonth: number
    departmentId: number
    accountId: number
    initialAmountMinor: number
  }) => unwrap<Budget>(api.post('/budgets', req)),
}
