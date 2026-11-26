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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 수강 신청 API (FR-04). */
@Tag(name = "Enrollment", description = "수강 신청")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
@RestController
@RequestMapping("/api/v1/sessions/{sessionId}/enrollments")
public class EnrollmentController {

  private final EnrollmentCommandService enrollmentCommandService;

  public EnrollmentController(EnrollmentCommandService enrollmentCommandService) {
    this.enrollmentCommandService = enrollmentCommandService;
  }

  @Operation(
      operationId = "enroll",
      summary = "회차에 수강 신청한다",
      description =
          """
          검사 순서: 회차 없음(404) → 종료된 회차(409 SESSION_CLOSED) → 신청 기간 지남(409 ENROLLMENT_CLOSED) \
          → 중복 신청(409 ALREADY_ENROLLED) → 정원 마감(409 SESSION_FULL). \
          회차 락을 얻지 못하면 503 LOCK_TIMEOUT.""")
  @ApiResponse(responseCode = "201", description = "신청 성공 (확정)")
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
  @PostMapping
  public ResponseEntity<EnrollmentResponse> enroll(
      @PathVariable Long sessionId, @AuthenticationPrincipal Jwt jwt) {
    // NFR-03, D-15: 신청자는 요청 값이 아니라 토큰의 사원이다
    EnrollmentResponse response =
        enrollmentCommandService.enroll(sessionId, CurrentUser.from(jwt).employeeId());
    // Location이 가리키는 신청 조회 API는 FR-07에서 만든다. 지금은 위치만 정해 둔다
    return ResponseEntity.created(URI.create("/api/v1/enrollments/" + response.id()))
        .body(response);
  }
}
