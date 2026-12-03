package com.example.eduhub.enrollment.controller;

import static com.example.eduhub.support.TestAuth.employee;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.example.eduhub.common.exception.ConflictException;
import com.example.eduhub.common.exception.NotFoundException;
import com.example.eduhub.enrollment.domain.EnrollmentStatus;
import com.example.eduhub.enrollment.dto.EnrollmentResponse;
import com.example.eduhub.enrollment.service.EnrollmentCommandService;
import com.example.eduhub.support.WebSecurityTestConfig;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@WebMvcTest(EnrollmentController.class)
@Import(WebSecurityTestConfig.class)
class EnrollmentControllerTest {

  private static final String URI = "/api/v1/sessions/7/enrollments";

  @Autowired private MockMvcTester mvc;
  @MockitoBean private EnrollmentCommandService enrollmentCommandService;

  @Test
  @DisplayName("수강 신청: 201과 Location, 신청 결과를 돌려준다")
  void enrollReturns201() {
    given(enrollmentCommandService.enroll(7L, 1001L))
        .willReturn(
            new EnrollmentResponse(
                42L,
                7L,
                3L,
                1001L,
                EnrollmentStatus.CONFIRMED,
                null,
                OffsetDateTime.parse("2026-11-12T10:15:30+09:00")));

    assertThat(mvc.post().uri(URI).with(employee(1001L)))
        .hasStatus(HttpStatus.CREATED)
        .hasHeader("Location", "/api/v1/enrollments/42")
        .bodyJson()
        .isLenientlyEqualTo(
            """
            {"id":42,"sessionId":7,"courseId":3,"employeeId":1001,"status":"CONFIRMED"}
            """);
  }

  @Test
  @DisplayName("수강 신청: 로그인하지 않으면 401 ProblemDetail, 서비스를 부르지 않는다")
  void enrollRejectsAnonymous() {
    assertThat(mvc.post().uri(URI))
        .hasStatus(HttpStatus.UNAUTHORIZED)
        .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    verifyNoInteractions(enrollmentCommandService);
  }

  @Test
  @DisplayName("수강 신청: 신청자는 요청 헤더가 아니라 토큰의 사원이다 (NFR-03)")
  void enrollUsesTokenSubject() {
    given(enrollmentCommandService.enroll(7L, 2002L))
        .willReturn(
            new EnrollmentResponse(
                43L,
                7L,
                3L,
                2002L,
                EnrollmentStatus.CONFIRMED,
                null,
                OffsetDateTime.parse("2026-11-12T10:15:30+09:00")));

    assertThat(mvc.post().uri(URI).header("X-Employee-Id", "1001").with(employee(2002L)))
        .hasStatus(HttpStatus.CREATED)
        .bodyJson()
        .extractingPath("$.employeeId")
        .isEqualTo(2002);
  }

  @Test
  @DisplayName("수강 신청: 회차가 없으면 404 ProblemDetail")
  void enrollReturns404() {
    given(enrollmentCommandService.enroll(7L, 1001L))
        .willThrow(new NotFoundException("회차를 찾을 수 없습니다: id=7"));

    assertThat(mvc.post().uri(URI).with(employee(1001L)))
        .hasStatus(HttpStatus.NOT_FOUND)
        .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
  }

  @Test
  @DisplayName("수강 신청: 정원이 차면 409 ProblemDetail에 code=SESSION_FULL")
  void enrollReturns409WithCode() {
    given(enrollmentCommandService.enroll(7L, 1001L))
        .willThrow(new ConflictException("SESSION_FULL", "정원이 찼습니다: sessionId=7"));

    assertThat(mvc.post().uri(URI).with(employee(1001L)))
        .hasStatus(HttpStatus.CONFLICT)
        .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
        .bodyJson()
        .extractingPath("$.code")
        .isEqualTo("SESSION_FULL");
  }

  @Test
  @DisplayName("수강 신청: 회차 락을 못 얻으면 503 ProblemDetail에 code=LOCK_TIMEOUT")
  void enrollReturns503OnLockTimeout() {
    given(enrollmentCommandService.enroll(7L, 1001L))
        .willThrow(new CannotAcquireLockException("lock timeout"));

    assertThat(mvc.post().uri(URI).with(employee(1001L)))
        .hasStatus(HttpStatus.SERVICE_UNAVAILABLE)
        .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
        .bodyJson()
        .extractingPath("$.code")
        .isEqualTo("LOCK_TIMEOUT");
  }

  @Test
  @DisplayName("취소: 토큰의 사원으로 취소하고 204를 돌려준다")
  void cancelReturns204() {
    assertThat(mvc.delete().uri("/api/v1/enrollments/42").with(employee(1001L)))
        .hasStatus(HttpStatus.NO_CONTENT);
    verify(enrollmentCommandService).cancel(42L, 1001L);
  }

  @Test
  @DisplayName("취소: 남의 신청이면 404 ProblemDetail (존재를 숨긴다)")
  void cancelOthersReturns404() {
    willThrow(new NotFoundException("신청을 찾을 수 없습니다: id=42"))
        .given(enrollmentCommandService)
        .cancel(42L, 2002L);

    assertThat(mvc.delete().uri("/api/v1/enrollments/42").with(employee(2002L)))
        .hasStatus(HttpStatus.NOT_FOUND)
        .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
  }

  @Test
  @DisplayName("취소: 로그인하지 않으면 401, 서비스를 부르지 않는다")
  void cancelRequiresLogin() {
    assertThat(mvc.delete().uri("/api/v1/enrollments/42")).hasStatus(HttpStatus.UNAUTHORIZED);
    verifyNoInteractions(enrollmentCommandService);
  }
}
