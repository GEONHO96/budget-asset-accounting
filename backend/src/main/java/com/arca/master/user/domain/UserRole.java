package com.arca.master.user.domain;

public enum UserRole {
    /** 일반 사용자 (기안) */
    USER,
    /** 결재자 */
    APPROVER,
    /** 회계 담당 (전표 전기, 마감) */
    ACCOUNTANT,
    /** 시스템 관리자 */
    ADMIN
}
