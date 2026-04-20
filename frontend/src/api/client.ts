import axios, { type AxiosInstance } from 'axios'
import { ApiCallError, type ApiResponse } from '@/types/api'

const STORAGE_KEY = 'arca.accessToken'

/**
 * 공용 axios 인스턴스.
 *  - 요청 인터셉터: localStorage 토큰을 Authorization 헤더에 자동 부착
 *  - 응답 인터셉터: 공통 응답 규약({success, data|error})을 벗겨서
 *                  실패 시 ApiCallError 로 throw
 */
export const api: AxiosInstance = axios.create({
  baseURL: '/api',
  headers: { 'Content-Type': 'application/json' },
})

api.interceptors.request.use((config) => {
  const token = localStorage.getItem(STORAGE_KEY)
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

api.interceptors.response.use(
  (response) => {
    const body: ApiResponse<unknown> = response.data
    if (body.success === false) {
      const err = body.error ?? { code: 'UNKNOWN', message: '알 수 없는 오류' }
      return Promise.reject(new ApiCallError(err.code, err.message))
    }
    return response
  },
  (error) => {
    // 네트워크·타임아웃 등
    if (!error.response) {
      return Promise.reject(new ApiCallError('NETWORK', '서버에 연결할 수 없습니다.'))
    }
    return Promise.reject(error)
  },
)

/** 성공 응답에서 data 만 꺼내는 헬퍼. */
export async function unwrap<T>(promise: Promise<{ data: ApiResponse<T> }>): Promise<T> {
  const response = await promise
  if (response.data.success && response.data.data !== undefined) {
    return response.data.data as T
  }
  throw new ApiCallError(
    response.data.error?.code ?? 'UNKNOWN',
    response.data.error?.message ?? '응답에 data 가 없습니다.',
  )
}

export const tokenStore = {
  get: () => localStorage.getItem(STORAGE_KEY),
  set: (token: string) => localStorage.setItem(STORAGE_KEY, token),
  clear: () => localStorage.removeItem(STORAGE_KEY),
}
