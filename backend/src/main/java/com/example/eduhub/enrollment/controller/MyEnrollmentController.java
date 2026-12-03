package com.example.eduhub.enrollment.controller;

import com.example.eduhub.auth.CurrentUser;
import com.example.eduhub.common.config.OpenApiConfig;
import com.example.eduhub.enrollment.domain.EnrollmentStatus;
import com.example.eduhub.enrollment.dto.MyEnrollmentResponse;
import com.example.eduhub.enrollment.service.MyEnrollmentQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 내 신청 내역 API (FR-07). */
@Tag(name = "MyEnrollment", description = "내 신청 내역")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
@RestController
public class MyEnrollmentController {

  private final MyEnrollmentQueryService myEnrollmentQueryService;

  public MyEnrollmentController(MyEnrollmentQueryService myEnrollmentQueryService) {
    this.myEnrollmentQueryService = myEnrollmentQueryService;
  }

  @Operation(
      operationId = "getMyEnrollments",
      summary = "로그인한 사원의 신청 내역을 최근 신청순으로 조회한다",
      description = "과정 제목, 회차 시작일·장소, 상태, 대기 순번(대기일 때만)을 준다. 페이지 없이 전체 목록이다.")
  @ApiResponse(responseCode = "200", description = "내 신청 목록 (없으면 빈 배열)")
  @ApiResponse(
      responseCode = "400",
      description = "status 값이 잘못됨",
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
  @GetMapping("/api/me/enrollments")
  public List<MyEnrollmentResponse> getMyEnrollments(
      @Parameter(description = "이 상태만 조회. 생략하면 전체") @RequestParam(required = false)
          EnrollmentStatus status,
      @AuthenticationPrincipal Jwt jwt) {
    // NFR-03: 사원 id는 요청 파라미터가 아니라 토큰에서
    return myEnrollmentQueryService.findMine(CurrentUser.from(jwt).employeeId(), status);
  }
}
