/**
 * 백엔드 공통 응답 규약.
 *   성공: { success: true,  data: T }
 *   실패: { success: false, error: { code, message } }
 */
export interface ApiResponse<T> {
  success: boolean
  data?: T
  error?: ApiError
}

export interface ApiError {
  code: string
  message: string
}

/** API 호출 실패를 호출부에 전달하기 위한 예외. */
export class ApiCallError extends Error {
  constructor(public readonly code: string, message: string) {
    super(message)
    this.name = 'ApiCallError'
  }
}
