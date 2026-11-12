package com.example.eduhub.common.exception;

import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 애플리케이션 예외를 ProblemDetail(RFC 9457) 응답으로 바꾼다.
 *
 * <p>잘못된 파라미터 같은 Spring MVC 표준 예외는 {@code spring.mvc.problemdetails.enabled}가 처리한다.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

  @ExceptionHandler(NotFoundException.class)
  public ProblemDetail handleNotFound(NotFoundException ex) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
  }

  @ExceptionHandler(ConflictException.class)
  public ProblemDetail handleConflict(ConflictException ex) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
    if (ex.getCode() != null) {
      problem.setProperty("code", ex.getCode());
    }
    return problem;
  }

  /** 락 대기 시간 초과. 원본 메시지(SQL 포함)는 응답에 넣지 않는다. */
  @ExceptionHandler(PessimisticLockingFailureException.class)
  public ProblemDetail handleLockFailure(PessimisticLockingFailureException ex) {
    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(
            HttpStatus.SERVICE_UNAVAILABLE, "요청이 몰려 처리하지 못했습니다. 잠시 후 다시 시도하세요");
    problem.setProperty("code", "LOCK_TIMEOUT");
    return problem;
  }
}
