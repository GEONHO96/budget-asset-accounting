package com.arca.common.response;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 공통 API 응답 규약.
 *
 * <pre>
 * 성공: { "success": true,  "data": {...} }
 * 실패: { "success": false, "error": { "code": "...", "message": "..." } }
 * </pre>
 *
 * HTTP 상태코드는 항상 200을 반환한다 (내부 비즈니스 결과는 body로 표현).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResponse<T>(boolean success, T data, ErrorBody error) {

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(true, data, null);
    }

    public static ApiResponse<Void> ok() {
        return new ApiResponse<>(true, null, null);
    }

    public static ApiResponse<Void> fail(String code, String message) {
        return new ApiResponse<>(false, null, new ErrorBody(code, message));
    }

    public record ErrorBody(String code, String message) {}
}
