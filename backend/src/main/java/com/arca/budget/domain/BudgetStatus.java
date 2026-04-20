package com.arca.budget.domain;

public enum BudgetStatus {
    /** 편성 작업 중. 집행 불가. */
    DRAFT,
    /** 확정. 집행 가능. */
    CONFIRMED,
    /** 동결. 조정·집행 모두 불가. */
    FROZEN
}
