package com.example.eduhub.auth.config;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * HS256(공유 비밀키) JWT 발급(JwtEncoder)과 검증(JwtDecoder) (NFR-03, D-15).
 *
 * <p>비밀키는 환경 변수 EDUHUB_JWT_SECRET으로만 받는다. 32바이트보다 짧으면 기동하지 않는다. 서명·만료 검사는 Spring Security 리소스 서버가
 * 한다 (직접 파싱하지 않는다).
 */
@Configuration
public class JwtConfig {

  static final int MIN_SECRET_BYTES = 32;

  private final SecretKey key;
  private final Duration ttl;

  public JwtConfig(
      @Value("${eduhub.jwt.secret}") String secret, @Value("${eduhub.jwt.ttl:60m}") Duration ttl) {
    this.key = toKey(secret);
    this.ttl = ttl;
  }

  static SecretKey toKey(String secret) {
    byte[] bytes = secret == null ? new byte[0] : secret.getBytes(StandardCharsets.UTF_8);
    if (bytes.length < MIN_SECRET_BYTES) {
      throw new IllegalStateException(
          "EDUHUB_JWT_SECRET은 " + MIN_SECRET_BYTES + "바이트 이상이어야 합니다 (.env.example 참고)");
    }
    return new SecretKeySpec(bytes, "HmacSHA256");
  }

  @Bean
  public JwtEncoder jwtEncoder() {
    return new NimbusJwtEncoder(new ImmutableSecret<>(key));
  }

  @Bean
  public JwtDecoder jwtDecoder() {
    return NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
  }

  /** 토큰 유효 시간. TokenService가 exp와 expiresIn에 쓴다 */
  @Bean
  public JwtProperties jwtProperties() {
    return new JwtProperties(ttl);
  }

  /** BCrypt({bcrypt} 접두어). 알고리즘을 바꿔도 기존 해시를 읽을 수 있다 */
  @Bean
  public PasswordEncoder passwordEncoder() {
    return PasswordEncoderFactories.createDelegatingPasswordEncoder();
  }

  public record JwtProperties(Duration ttl) {}
}
