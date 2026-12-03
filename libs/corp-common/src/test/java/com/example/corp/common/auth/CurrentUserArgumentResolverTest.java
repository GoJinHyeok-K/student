package com.example.corp.common.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.corp.common.error.BizException;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

class CurrentUserArgumentResolverTest {
    private final CurrentUserArgumentResolver resolver = new CurrentUserArgumentResolver();

    @AfterEach
    void clear() { SecurityContextHolder.clearContext(); }

    @Test
    void 토큰의_클레임으로_CurrentUser를_만든다() {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "HS256").subject("1001")
                .claim("name", "김교육").claim("role", "ADMIN")
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).build();
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken(jwt, null, List.of()));

        CurrentUser user = resolver.resolveArgument(null, null, null, null);

        assertThat(user).isEqualTo(new CurrentUser(1001L, "김교육", "ADMIN"));
        assertThat(user.isAdmin()).isTrue();
    }

    @Test
    void 로그인하지_않았으면_COMMON_UNAUTHORIZED() {
        assertThatThrownBy(() -> resolver.resolveArgument(null, null, null, null))
                .isInstanceOf(BizException.class)
                .extracting(e -> ((BizException) e).code().name()).isEqualTo("COMMON_UNAUTHORIZED");
    }
}
