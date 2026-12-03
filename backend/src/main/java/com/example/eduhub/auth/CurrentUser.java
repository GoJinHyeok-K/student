package com.example.eduhub.auth;

import com.example.eduhub.auth.domain.Role;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * 토큰에서 꺼낸 현재 사용자 (NFR-03, D-15).
 *
 * <p>컨트롤러는 사용자를 이것으로만 얻는다. 요청 본문·헤더·파라미터의 사원 id는 믿지 않는다. 토큰은 리소스 서버가 서명·만료를 검증한 뒤에만 여기에 온다.
 */
public record CurrentUser(Long employeeId, Role role) {

  public static CurrentUser from(Jwt jwt) {
    return new CurrentUser(
        Long.valueOf(jwt.getSubject()), Role.valueOf(jwt.getClaimAsString("role")));
  }

  public boolean isAdmin() {
    return role == Role.ADMIN;
  }
}
