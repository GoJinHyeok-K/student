package com.example.eduhub.support;

import com.example.eduhub.auth.config.ProblemDetailAuthHandlers;
import com.example.eduhub.auth.config.SecurityConfig;
import java.nio.charset.StandardCharsets;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

/**
 * {@code @WebMvcTest}에 실제 SecurityFilterChain을 붙인다. WebMvcTest는 설정 클래스를 스캔하지 않으므로 직접 Import한다.
 *
 * <p>JwtDecoder는 테스트 전용 키로 만든다. 요청은 {@link TestAuth}로 인증한다.
 */
@TestConfiguration
@Import({SecurityConfig.class, ProblemDetailAuthHandlers.class})
public class WebSecurityTestConfig {

  @Bean
  JwtDecoder jwtDecoder() {
    byte[] key = "webmvc-test-only-secret-0123456789abcdef".getBytes(StandardCharsets.UTF_8);
    return NimbusJwtDecoder.withSecretKey(new SecretKeySpec(key, "HmacSHA256"))
        .macAlgorithm(MacAlgorithm.HS256)
        .build();
  }
}
