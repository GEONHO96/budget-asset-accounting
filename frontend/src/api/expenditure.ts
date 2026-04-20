import { api, unwrap } from './client'
import type { Expenditure, ExpenditureStatus } from '@/types/domain'

export const expenditureApi = {
  findByDrafter: (drafterId: number, status?: ExpenditureStatus) =>
    unwrap<Expenditure[]>(
      api.get('/expenditures', { params: { drafterId, status } }),
    ),

  findOne: (id: number) => unwrap<Expenditure>(api.get(`/expenditures/${id}`)),
}
