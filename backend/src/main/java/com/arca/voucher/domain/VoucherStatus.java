package com.arca.voucher.domain;

public enum VoucherStatus {
    /** 작성 중. 원장 미반영. */
    DRAFT,
    /** 전기 완료. 원장에 반영되어 결산 대상. */
    POSTED,
    /** 역분개로 상쇄됨. 이 전표는 수치만 남고 원장 효과는 상쇄됨. */
    REVERSED
}
