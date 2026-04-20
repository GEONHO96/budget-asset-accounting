package com.arca.expenditure.domain;

/**
 * 지출결의서 상태 전이.
 * <pre>
 *   DRAFT ──submit──▶ PENDING ──approve──▶ APPROVED ──execute──▶ EXECUTED (M5)
 *                      │                        │
 *                      └──reject──▶ REJECTED     └──cancel──▶ CANCELED
 *                                                              (선점 예산 복원)
 *   DRAFT ──cancel──▶ CANCELED (선점 없었으므로 복원 불필요)
 * </pre>
 */
public enum ExpenditureStatus {
    /** 기안 작성 중 */
    DRAFT,
    /** 결재 대기 */
    PENDING,
    /** 최종 승인 (예산 committed 선점 완료) */
    APPROVED,
    /** 반려 */
    REJECTED,
    /** 전표 전기 완료 (M5 단계) */
    EXECUTED,
    /** 취소 (APPROVED에서 온 경우 committed 복원) */
    CANCELED
}
