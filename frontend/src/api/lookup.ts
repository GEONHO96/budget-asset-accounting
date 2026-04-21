import { api, unwrap } from './client'

export interface LookupItem {
  id: number
  code: string | null
  name: string
}

/**
 * 마스터 데이터 드롭다운용 공통 조회.
 * 백엔드 LookupController 와 1:1 매핑.
 */
export const lookupApi = {
  departments: () => unwrap<LookupItem[]>(api.get('/lookups/departments')),

  /** 리프 계정만 기본 반환. type=EXPENSE / ASSET 등으로 필터 가능. */
  accounts: (type?: 'ASSET' | 'LIABILITY' | 'EQUITY' | 'REVENUE' | 'EXPENSE') =>
    unwrap<LookupItem[]>(api.get('/lookups/accounts', { params: { type } })),

  vendors: () => unwrap<LookupItem[]>(api.get('/lookups/vendors')),
}
