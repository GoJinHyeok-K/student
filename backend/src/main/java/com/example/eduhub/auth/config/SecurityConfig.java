package com.example.eduhub.auth.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * 누가 어떤 API를 부를 수 있는가 (NFR-03, D-15).
 *
 * <ul>
 *   <li>공개: 로그인, 과정 조회(GET), 헬스 체크, OpenAPI 문서
 *   <li>ADMIN: 과정 등록·수정·회차·종료(FR-03, {@code /api/v1/admin/**}, GET 외 {@code /api/v1/courses/**}),
 *       명단·수료(FR-08, {@code /api/admin/**})
 *   <li>나머지: 로그인 필요
 * </ul>
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

  @Bean
  public SecurityFilterChain apiSecurity(HttpSecurity http, ProblemDetailAuthHandlers handlers)
      throws Exception {
    http.csrf(AbstractHttpConfigurer::disable) // 쿠키가 아니라 Authorization 헤더로 인증 → CSRF 대상 아님
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .httpBasic(AbstractHttpConfigurer::disable)
        .formLogin(AbstractHttpConfigurer::disable)
        .logout(AbstractHttpConfigurer::disable)
        .authorizeHttpRequests(
            auth ->
                auth.requestMatchers(HttpMethod.POST, "/api/auth/login")
                    .permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/v1/courses/**")
                    .permitAll()
                    .requestMatchers(
                        HttpMethod.GET,
                        "/api/health",
                        "/api-docs/**",
                        "/swagger-ui/**",
                        "/swagger-ui.html")
                    .permitAll()
                    .requestMatchers("/error") // 컨트롤러 오류가 401로 바뀌지 않게
                    .permitAll()
                    // 화면 파일(shell·remote)은 누구나. 보호는 /api에서 한다 (6주차 Step 4, D-20)
                    .requestMatchers(r -> !r.getRequestURI().startsWith("/api/"))
                    .permitAll()
                    .requestMatchers("/api/v1/courses/**", "/api/v1/admin/**", "/api/admin/**")
                    .hasRole("ADMIN")
                    .anyRequest()
                    .authenticated())
        .oauth2ResourceServer(
            rs ->
                rs.jwt(jwt -> jwt.jwtAuthenticationConverter(roleConverter()))
                    .authenticationEntryPoint(handlers)
                    .accessDeniedHandler(handlers))
        .exceptionHandling(e -> e.authenticationEntryPoint(handlers).accessDeniedHandler(handlers));
    return http.build();
  }

  /** 토큰의 role 클레임("ADMIN")을 Spring 권한("ROLE_ADMIN")으로. principal 이름은 sub(사원 id) */
  static JwtAuthenticationConverter roleConverter() {
    JwtGrantedAuthoritiesConverter roles = new JwtGrantedAuthoritiesConverter();
    roles.setAuthoritiesClaimName("role");
    roles.setAuthorityPrefix("ROLE_");
    JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
    converter.setJwtGrantedAuthoritiesConverter(roles);
    return converter;
  }
}
