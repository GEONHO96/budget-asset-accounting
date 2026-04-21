import { api, unwrap } from './client'
import type { Expenditure, ExpenditureStatus } from '@/types/domain'

export interface ExpenditureLineInput {
  accountId: number
  departmentId?: number | null
  amountMinor: number
  description?: string
}

export interface ExpenditureCreateInput {
  title: string
  departmentId: number
  drafterId: number
  vendorId?: number | null
  paymentDueDate?: string | null    // YYYY-MM-DD
  lines: ExpenditureLineInput[]
}

export const expenditureApi = {
  findByDrafter: (drafterId: number, status?: ExpenditureStatus) =>
    unwrap<Expenditure[]>(
      api.get('/expenditures', { params: { drafterId, status } }),
    ),

  findOne: (id: number) => unwrap<Expenditure>(api.get(`/expenditures/${id}`)),

  create: (req: ExpenditureCreateInput) =>
    unwrap<Expenditure>(api.post('/expenditures', req)),

  submit: (id: number) =>
    unwrap<Expenditure>(api.post(`/expenditures/${id}/submit`)),
}
