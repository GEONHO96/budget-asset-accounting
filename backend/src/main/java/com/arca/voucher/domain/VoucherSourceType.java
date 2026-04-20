package com.arca.voucher.domain;

/**
 * 전표가 어느 업무에서 발생했는지. 역추적 및 도메인 라우팅용.
 */
public enum VoucherSourceType {
    /** 지출결의서 전기 */
    EXPENDITURE,
    /** 월 감가상각 배치 */
    DEPRECIATION,
    /** 자산 처분 */
    DISPOSAL,
    /** 예산 전용 (부서 간 예산 이동 시 자체 분개가 필요한 경우) */
    BUDGET_TRANSFER,
    /** 수기 전표 (회계 담당 직접 입력) */
    MANUAL,
    /** 월·연결산 배치 */
    CLOSING
}
