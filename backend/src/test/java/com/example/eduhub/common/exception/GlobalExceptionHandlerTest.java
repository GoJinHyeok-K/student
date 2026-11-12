package com.example.eduhub.common.exception;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.http.ProblemDetail;

class GlobalExceptionHandlerTest {

  private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

  @Test
  @DisplayName("code가 있는 ConflictException은 409와 code 속성으로 응답한다")
  void conflictWithCode() {
    ProblemDetail problem =
        handler.handleConflict(new ConflictException("COURSE_FULL", "정원이 찼습니다"));

    assertThat(problem.getStatus()).isEqualTo(409);
    assertThat(problem.getDetail()).isEqualTo("정원이 찼습니다");
    assertThat(problem.getProperties()).containsEntry("code", "COURSE_FULL");
  }

  @Test
  @DisplayName("code가 없는 ConflictException은 409이고 code 속성이 없다")
  void conflictWithoutCode() {
    ProblemDetail problem = handler.handleConflict(new ConflictException("종료된 과정입니다"));

    assertThat(problem.getStatus()).isEqualTo(409);
    Map<String, Object> properties = problem.getProperties();
    assertThat(properties == null || !properties.containsKey("code")).isTrue();
  }

  @Test
  @DisplayName("락 획득 실패는 503과 LOCK_TIMEOUT 코드로 응답하고 원본 메시지를 노출하지 않는다")
  void lockFailure() {
    ProblemDetail problem =
        handler.handleLockFailure(new CannotAcquireLockException("select ... for update timeout"));

    assertThat(problem.getStatus()).isEqualTo(503);
    assertThat(problem.getDetail()).isEqualTo("요청이 몰려 처리하지 못했습니다. 잠시 후 다시 시도하세요");
    assertThat(problem.getDetail()).doesNotContain("select");
    assertThat(problem.getProperties()).containsEntry("code", "LOCK_TIMEOUT");
  }
}
