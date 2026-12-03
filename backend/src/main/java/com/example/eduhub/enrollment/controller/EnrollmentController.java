package com.example.eduhub.enrollment.controller;

import com.example.eduhub.auth.CurrentUser;
import com.example.eduhub.common.config.OpenApiConfig;
import com.example.eduhub.enrollment.dto.EnrollmentResponse;
import com.example.eduhub.enrollment.service.EnrollmentCommandService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.net.URI;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/** 수강 신청·대기(FR-04, FR-05)와 취소(FR-06) API. */
@Tag(name = "Enrollment", description = "수강 신청")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
@RestController
public class EnrollmentController {

  private final EnrollmentCommandService enrollmentCommandService;

  public EnrollmentController(EnrollmentCommandService enrollmentCommandService) {
    this.enrollmentCommandService = enrollmentCommandService;
  }

  @Operation(
      operationId = "enroll",
      summary = "회차에 수강 신청한다 (자리가 없으면 대기)",
      description =
          """
          검사 순서: 회차 없음(404) → 종료된 회차(409 SESSION_CLOSED) → 신청 기간 지남(409 ENROLLMENT_CLOSED) \
          → 중복 신청(409 ALREADY_ENROLLED) → 정원과 대기 모두 마감(409 SESSION_FULL). \
          자리가 없으면 정원의 50%(올림)까지 대기(WAITING)로 받고 waitingNo를 준다. \
          회차 락을 얻지 못하면 503 LOCK_TIMEOUT.""")
  @ApiResponse(responseCode = "201", description = "신청 성공 (확정 또는 대기)")
  @ApiResponse(
      responseCode = "400",
      description = "경로 값이 잘못됨",
      content =
          @Content(
              mediaType = "application/problem+json",
              schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(
      responseCode = "401",
      description = "로그인하지 않았거나 토큰이 유효하지 않음",
      content =
          @Content(
              mediaType = "application/problem+json",
              schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(
      responseCode = "404",
      description = "회차가 없음",
      content =
          @Content(
              mediaType = "application/problem+json",
              schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(
      responseCode = "409",
      description =
          "신청할 수 없음 (code: SESSION_CLOSED, ENROLLMENT_CLOSED, ALREADY_ENROLLED, SESSION_FULL)",
      content =
          @Content(
              mediaType = "application/problem+json",
              schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(
      responseCode = "503",
      description = "요청이 몰려 회차 락을 얻지 못함 (code: LOCK_TIMEOUT)",
      content =
          @Content(
              mediaType = "application/problem+json",
              schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/api/v1/sessions/{sessionId}/enrollments")
  public ResponseEntity<EnrollmentResponse> enroll(
      @PathVariable Long sessionId, @AuthenticationPrincipal Jwt jwt) {
    // NFR-03, D-15: 신청자는 요청 값이 아니라 토큰의 사원이다
    EnrollmentResponse response =
        enrollmentCommandService.enroll(sessionId, CurrentUser.from(jwt).employeeId());
    // Location은 이 신청의 취소 경로와 같다 (단건 조회는 내 신청 내역 FR-07으로 대신한다)
    return ResponseEntity.created(URI.create("/api/v1/enrollments/" + response.id()))
        .body(response);
  }

  @Operation(
      operationId = "cancelEnrollment",
      summary = "내 신청을 취소한다",
      description =
          """
          확정을 취소하면 대기 1순위가 자동으로 확정된다. 회차 시작일 전날까지만 취소할 수 있다(409 CANCEL_CLOSED). \
          이미 취소·수료한 신청은 409 NOT_CANCELLABLE. 남의 신청이나 없는 신청은 404.""")
  @ApiResponse(responseCode = "204", description = "취소됨")
  @ApiResponse(
      responseCode = "401",
      description = "로그인하지 않았거나 토큰이 유효하지 않음",
      content =
          @Content(
              mediaType = "application/problem+json",
              schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(
      responseCode = "404",
      description = "신청이 없거나 본인 신청이 아님",
      content =
          @Content(
              mediaType = "application/problem+json",
              schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(
      responseCode = "409",
      description = "취소할 수 없음 (code: CANCEL_CLOSED, NOT_CANCELLABLE)",
      content =
          @Content(
              mediaType = "application/problem+json",
              schema = @Schema(implementation = ProblemDetail.class)))
  @DeleteMapping("/api/v1/enrollments/{enrollmentId}")
  public ResponseEntity<Void> cancel(
      @PathVariable Long enrollmentId, @AuthenticationPrincipal Jwt jwt) {
    // NFR-03: 본인 신청만. 취소하는 사람은 토큰의 사원이다
    enrollmentCommandService.cancel(enrollmentId, CurrentUser.from(jwt).employeeId());
    return ResponseEntity.noContent().build();
  }
}
