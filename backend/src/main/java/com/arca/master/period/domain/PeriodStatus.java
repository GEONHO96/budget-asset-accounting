package com.arca.master.period.domain;

public enum PeriodStatus {
    /** 전표 생성·수정 가능 */
    OPEN,
    /** 월마감 완료. 추가 전표 금지. 수정 제한적 허용 */
    CLOSED,
    /** 연결산 후 최종 락. 어떤 변경도 불가 */
    LOCKED
}
