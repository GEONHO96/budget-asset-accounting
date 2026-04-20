package com.arca.common.exception;

import lombok.Getter;

/**
 * 예측 가능한 비즈니스 오류. GlobalExceptionHandler가 ErrorCode를 응답으로 변환.
 */
@Getter
public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;

    public BusinessException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }

    public BusinessException(ErrorCode errorCode, String overrideMessage) {
        super(overrideMessage);
        this.errorCode = errorCode;
    }
}
