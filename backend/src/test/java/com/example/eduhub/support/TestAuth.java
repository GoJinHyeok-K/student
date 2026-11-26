package com.example.eduhub.support;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** 테스트에서 "이 사원으로 로그인한 요청"을 만든다. 토큰 발급 없이 검증을 통과한 JWT를 흉내 낸다. */
public final class TestAuth {

  private TestAuth() {}

  public static RequestPostProcessor as(Long employeeId, String role) {
    return jwt()
        .jwt(j -> j.subject(String.valueOf(employeeId)).claim("role", role))
        .authorities(new SimpleGrantedAuthority("ROLE_" + role));
  }

  public static RequestPostProcessor employee(Long employeeId) {
    return as(employeeId, "EMPLOYEE");
  }

  public static RequestPostProcessor admin(Long employeeId) {
    return as(employeeId, "ADMIN");
  }
}
