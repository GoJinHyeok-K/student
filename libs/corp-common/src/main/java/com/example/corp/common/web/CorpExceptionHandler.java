package com.example.corp.common.web;

import com.example.corp.common.api.ApiResponse;
import com.example.corp.common.error.BizException;
import com.example.corp.common.error.CommonErrorCode;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** BizException과 입력값 검증 실패를 ApiResponse.fail로 바꾼다. 앱이 따로 만들 필요 없음 (자동 등록) */
@RestControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE)   // 앱이 같은 예외를 직접 처리하면 앱 쪽이 먼저
public class CorpExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(CorpExceptionHandler.class);

    @ExceptionHandler(BizException.class)
    public ResponseEntity<ApiResponse<Void>> biz(BizException e) {
        log.info("업무 오류 {}: {}", e.code().name(), e.getMessage());   // 업무 오류는 장애가 아니므로 INFO
        return ResponseEntity.status(e.code().status()).body(ApiResponse.fail(e.code()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> invalid(MethodArgumentNotValidException e) {
        String detail = e.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getField() + ": " + f.getDefaultMessage())
                .collect(Collectors.joining(", "));
        CommonErrorCode code = CommonErrorCode.COMMON_INVALID_INPUT;
        return ResponseEntity.status(code.status()).body(ApiResponse.fail(code, detail));
    }
}
