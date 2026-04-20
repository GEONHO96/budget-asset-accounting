package com.arca.asset.domain;

public enum DepreciationMethod {
    /** 정액법 — 매월 동일액 상각 */
    STRAIGHT_LINE,
    /** 정률법 — 장부가에 일정률을 곱해 상각 (초반 큰 금액) */
    DECLINING_BALANCE
}
