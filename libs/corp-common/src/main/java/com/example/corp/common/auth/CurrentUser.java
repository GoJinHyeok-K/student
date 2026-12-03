package com.example.corp.common.auth;

import org.springframework.security.oauth2.jwt.Jwt;

/**
 * 현재 로그인한 사용자. 사용자 정보는 이것으로만 얻는다 (요청 본문의 userId를 믿지 않는다).
 * 컨트롤러 메서드에 CurrentUser 파라미터를 두면 자동으로 채워진다 (CurrentUserArgumentResolver).
 * 토큰 클레임: sub = 사번(숫자), name = 이름, role = EMPLOYEE | ADMIN
 */
public record CurrentUser(Long employeeId, String name, String role) {

    public static CurrentUser from(Jwt jwt) {
        return new CurrentUser(Long.valueOf(jwt.getSubject()), jwt.getClaimAsString("name"), jwt.getClaimAsString("role"));
    }

    public boolean isAdmin() {
        return "ADMIN".equals(role);
    }
}
