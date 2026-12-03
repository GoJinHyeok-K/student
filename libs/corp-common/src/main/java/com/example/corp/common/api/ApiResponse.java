package com.example.corp.common.api;

import com.example.corp.common.error.ErrorCode;

/**
 * 사내 공통 응답. 모든 API는 이것으로 감싸 반환한다.
 * 성공: {"success":true,"data":{...},"error":null}
 * 실패: {"success":false,"data":null,"error":{"code":"COURSE_NOT_FOUND","message":"..."}}
 */
public record ApiResponse<T>(boolean success, T data, ErrorBody error) {

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(true, data, null);
    }

    /** 돌려줄 데이터가 없는 성공 (취소, 삭제 등) */
    public static ApiResponse<Void> ok() {
        return new ApiResponse<>(true, null, null);
    }

    public static ApiResponse<Void> fail(ErrorCode code) {
        return new ApiResponse<>(false, null, new ErrorBody(code.name(), code.message()));
    }

    /** 같은 코드에 상황별 메시지를 줄 때 (예: 입력값 검증 실패 내용) */
    public static ApiResponse<Void> fail(ErrorCode code, String message) {
        return new ApiResponse<>(false, null, new ErrorBody(code.name(), message));
    }
}
