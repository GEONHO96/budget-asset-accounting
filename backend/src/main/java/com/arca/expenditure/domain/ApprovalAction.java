package com.arca.expenditure.domain;

public enum ApprovalAction {
    APPROVE,
    REJECT,
    /** 결재선에 올라가 있으나 아직 행동하지 않은 상태 */
    PENDING
}
