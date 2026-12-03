package com.example.eduhub.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 개발용 로그인 요청 (NFR-03). */
public record LoginRequest(
    @Schema(example = "E1001") @NotBlank @Size(max = 20) String employeeNo,
    @Schema(example = "dev-password") @NotBlank @Size(max = 100) String password) {

  /** 비밀번호가 로그에 남지 않게 한다 */
  @Override
  public String toString() {
    return "LoginRequest[employeeNo=" + employeeNo + ", password=***]";
  }
}
