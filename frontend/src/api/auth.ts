import { api, unwrap } from './client'
import type { LoginResponse, UserInfo } from '@/types/domain'

export const authApi = {
  login: (email: string, password: string) =>
    unwrap<LoginResponse>(api.post('/auth/login', { email, password })),

  register: (email: string, password: string, name: string, departmentId?: number) =>
    unwrap<UserInfo>(api.post('/auth/register', { email, password, name, departmentId })),
}
