package com.arca.common.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 서비스 전역 에러 코드. 메시지는 기본값이며 예외 throw 시 override 가능.
 */
@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    // 공통 (COM-xxx)
    INVALID_REQUEST("COM-001", "잘못된 요청입니다."),
    UNAUTHORIZED("COM-002", "인증이 필요합니다."),
    FORBIDDEN("COM-003", "권한이 없습니다."),
    INTERNAL_ERROR("COM-999", "서버 내부 오류가 발생했습니다."),

    // 사용자 (USR-xxx)
    USER_NOT_FOUND("USR-001", "사용자를 찾을 수 없습니다."),
    EMAIL_ALREADY_EXISTS("USR-002", "이미 사용 중인 이메일입니다."),

    // 마스터 (MST-xxx)
    DEPARTMENT_NOT_FOUND("MST-001", "부서를 찾을 수 없습니다."),
    ACCOUNT_NOT_FOUND("MST-002", "계정과목을 찾을 수 없습니다."),
    FISCAL_PERIOD_NOT_FOUND("MST-003", "회계기간을 찾을 수 없습니다."),
    FISCAL_PERIOD_LOCKED("MST-004", "마감(락)된 회계기간은 변경할 수 없습니다."),

    // 예산 (BDG-xxx)
    BUDGET_NOT_FOUND("BDG-001", "예산을 찾을 수 없습니다."),
    BUDGET_EXCEEDED("BDG-002", "예산 잔액을 초과했습니다."),

    // 집행 (EXP-xxx)
    EXPENDITURE_NOT_FOUND("EXP-001", "지출결의서를 찾을 수 없습니다."),
    EXPENDITURE_INVALID_STATUS("EXP-002", "해당 상태에서는 수행할 수 없는 작업입니다."),

    // 자산 (AST-xxx)
    ASSET_NOT_FOUND("AST-001", "자산을 찾을 수 없습니다."),
    ASSET_ALREADY_DISPOSED("AST-002", "이미 처분된 자산입니다."),

    // 전표 (VCH-xxx)
    VOUCHER_NOT_FOUND("VCH-001", "전표를 찾을 수 없습니다."),
    VOUCHER_UNBALANCED("VCH-002", "차변과 대변의 합계가 일치하지 않습니다."),
    VOUCHER_ALREADY_POSTED("VCH-003", "이미 전기된 전표입니다.");

    private final String code;
    private final String message;
}
