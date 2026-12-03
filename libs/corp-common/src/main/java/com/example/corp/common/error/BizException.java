package com.example.corp.common.error;

/** 업무 오류. throw new BizException(CourseErrorCode.COURSE_NOT_FOUND) — CorpExceptionHandler가 ApiResponse.fail로 바꾼다 */
public class BizException extends RuntimeException {
    private final ErrorCode code;

    public BizException(ErrorCode code) {
        super(code.message());
        this.code = code;
    }

    public ErrorCode code() {
        return code;
    }
}
