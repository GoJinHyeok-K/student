package com.example.eduhub.auth.controller;

import com.example.eduhub.auth.CurrentUser;
import com.example.eduhub.auth.dto.LoginRequest;
import com.example.eduhub.auth.dto.LoginResponse;
import com.example.eduhub.auth.dto.UserResponse;
import com.example.eduhub.auth.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 개발용 로그인과 현재 사용자 (NFR-03, D-15). */
@Tag(name = "Auth", description = "로그인과 현재 사용자")
@RestController
@RequestMapping("/api")
public class AuthController {

  private final AuthService authService;

  public AuthController(AuthService authService) {
    this.authService = authService;
  }

  @Operation(
      operationId = "login",
      summary = "사번과 비밀번호로 로그인해 액세스 토큰(JWT)을 받는다",
      description = "토큰은 60분 동안 유효하다. 이후 요청에 Authorization: Bearer {accessToken} 헤더로 보낸다.")
  @ApiResponse(responseCode = "200", description = "로그인 성공")
  @ApiResponse(
      responseCode = "400",
      description = "사번 또는 비밀번호가 비어 있음",
      content =
          @Content(
              mediaType = "application/problem+json",
              schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(
      responseCode = "401",
      description = "사번 또는 비밀번호가 올바르지 않음 (어느 쪽인지 구분하지 않는다)",
      content =
          @Content(
              mediaType = "application/problem+json",
              schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/auth/login")
  public LoginResponse login(@Valid @RequestBody LoginRequest request) {
    return authService.login(request.employeeNo(), request.password());
  }

  @Operation(operationId = "getMe", summary = "현재 로그인한 사용자 정보를 조회한다")
  @SecurityRequirement(name = "bearerAuth")
  @ApiResponse(responseCode = "200", description = "현재 사용자")
  @ApiResponse(
      responseCode = "401",
      description = "토큰이 없거나 유효하지 않음",
      content =
          @Content(
              mediaType = "application/problem+json",
              schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/me")
  public UserResponse me(@AuthenticationPrincipal Jwt jwt) {
    return authService.me(CurrentUser.from(jwt).employeeId());
  }
}
