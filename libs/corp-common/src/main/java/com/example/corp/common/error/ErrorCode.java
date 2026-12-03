package com.example.corp.common.error;

import org.springframework.http.HttpStatus;

/**
 * 업무 오류 코드. 각 도메인이 enum으로 구현한다 (예: CourseErrorCode.COURSE_NOT_FOUND).
 * 이름 규칙: 도메인_의미 (대문자, 밑줄). HTTP 상태와 사용자에게 보일 메시지를 함께 정한다.
 */
public interface ErrorCode {
    String name();          // enum이면 자동으로 구현된다

    HttpStatus status();

    String message();
}
