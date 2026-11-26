package com.example.eduhub.enrollment.controller;

import com.example.eduhub.common.config.OpenApiConfig;
import com.example.eduhub.enrollment.dto.CompletionRequest;
import com.example.eduhub.enrollment.dto.CompletionResult;
import com.example.eduhub.enrollment.dto.RosterResponse;
import com.example.eduhub.enrollment.service.RosterService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 회차 명단과 수료 처리 API (FR-08). /api/admin/** 는 SecurityConfig에서 ADMIN만 허용한다 (D-03, D-15). */
@Tag(name = "EnrollmentAdmin", description = "회차 명단과 수료 처리 (관리자)")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
@RestController
@RequestMapping("/api/admin/sessions/{sessionId}")
@ApiResponse(
    responseCode = "401",
    description = "로그인하지 않았거나 토큰이 유효하지 않음",
    content =
        @Content(
            mediaType = "application/problem+json",
            schema = @Schema(implementation = ProblemDetail.class)))
@ApiResponse(
    responseCode = "403",
    description = "관리자(ADMIN)가 아님",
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
public class AdminEnrollmentController {

  private final RosterService rosterService;

  public AdminEnrollmentController(RosterService rosterService) {
    this.rosterService = rosterService;
  }

  @Operation(
      operationId = "getRoster",
      summary = "회차 명단을 조회한다",
      description = "확정자(수료 포함, 신청순)와 대기자(대기 순번 순)를 사번·이름과 함께 준다.")
  @ApiResponse(responseCode = "200", description = "명단")
  @GetMapping("/roster")
  public RosterResponse getRoster(@PathVariable Long sessionId) {
    return rosterService.roster(sessionId);
  }

  @Operation(
      operationId = "completeEnrollments",
      summary = "확정자를 수료 처리한다",
      description =
          """
          확정(CONFIRMED)만 수료(COMPLETED)로 바꾼다. 대기·취소·이미 수료·신청 없음은 처리하지 않고 failed에 사유를 담는다 \
          (일부만 처리돼도 200). 회차 시작일 전이면 409 SESSION_NOT_STARTED.""")
  @ApiResponse(responseCode = "200", description = "처리 결과")
  @ApiResponse(
      responseCode = "400",
      description = "employeeIds가 비어 있음",
      content =
          @Content(
              mediaType = "application/problem+json",
              schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(
      responseCode = "409",
      description = "회차 시작일 전 (code: SESSION_NOT_STARTED)",
      content =
          @Content(
              mediaType = "application/problem+json",
              schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/completions")
  public CompletionResult complete(
      @PathVariable Long sessionId, @Valid @RequestBody CompletionRequest request) {
    return rosterService.complete(sessionId, request.employeeIds());
  }
}
