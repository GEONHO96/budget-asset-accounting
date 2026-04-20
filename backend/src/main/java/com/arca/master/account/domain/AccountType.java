package com.arca.master.account.domain;

/**
 * 계정과목 대분류. 차변 정상인지 대변 정상인지는 {@link NormalBalance}가 별도로 보관.
 */
public enum AccountType {
    /** 자산 (차변 정상) */
    ASSET,
    /** 부채 (대변 정상) */
    LIABILITY,
    /** 자본 (대변 정상) */
    EQUITY,
    /** 수익 (대변 정상) */
    REVENUE,
    /** 비용 (차변 정상) */
    EXPENSE
}
