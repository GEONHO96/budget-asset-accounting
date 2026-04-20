/**
 * 원 단위 정수(minor)를 한국어 금액 포맷으로 변환.
 * 예) 1234567  →  "₩1,234,567"
 *     -500     →  "-₩500"
 */
export function formatMoney(minor: number | null | undefined): string {
  if (minor == null) return '-'
  const sign = minor < 0 ? '-' : ''
  const abs = Math.abs(minor).toLocaleString('ko-KR')
  return `${sign}₩${abs}`
}

/** 집행률을 '정수 %' 문자열로. 잔액이 음수면 100% 초과 표시. */
export function formatRate(executed: number, adjusted: number): string {
  if (adjusted <= 0) return '—'
  const rate = (executed / adjusted) * 100
  return `${rate.toFixed(1)}%`
}

/** YYYY-MM-DD 형식으로 오늘 날짜. 입력 폼 기본값용. */
export function todayIso(): string {
  const d = new Date()
  const yyyy = d.getFullYear()
  const mm = String(d.getMonth() + 1).padStart(2, '0')
  const dd = String(d.getDate()).padStart(2, '0')
  return `${yyyy}-${mm}-${dd}`
}
