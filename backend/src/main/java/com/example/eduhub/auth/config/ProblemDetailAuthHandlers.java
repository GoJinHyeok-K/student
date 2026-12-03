package com.example.eduhub.auth.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.oauth2.server.resource.web.access.BearerTokenAccessDeniedHandler;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

/**
 * 인증 실패(401)·권한 없음(403)도 ProblemDetail(RFC 9457) 본문으로 응답한다 (NFR-04).
 *
 * <p>필터가 아니라 Spring Security의 확장 지점이다. WWW-Authenticate 헤더는 리소스 서버 기본 구현에 맡기고 본문만 채운다.
 */
@Component
public class ProblemDetailAuthHandlers implements AuthenticationEntryPoint, AccessDeniedHandler {

  private final AuthenticationEntryPoint bearerEntryPoint =
      new BearerTokenAuthenticationEntryPoint();
  private final AccessDeniedHandler bearerDeniedHandler = new BearerTokenAccessDeniedHandler();
  private final ObjectMapper objectMapper;

  public ProblemDetailAuthHandlers(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
  }

  @Override
  public void commence(
      HttpServletRequest request,
      HttpServletResponse response,
      AuthenticationException authException)
      throws IOException, jakarta.servlet.ServletException {
    bearerEntryPoint.commence(request, response, authException);
    write(request, response, HttpStatus.UNAUTHORIZED, "로그인이 필요합니다");
  }

  @Override
  public void handle(
      HttpServletRequest request,
      HttpServletResponse response,
      AccessDeniedException accessDeniedException)
      throws IOException, jakarta.servlet.ServletException {
    bearerDeniedHandler.handle(request, response, accessDeniedException);
    write(request, response, HttpStatus.FORBIDDEN, "이 기능을 쓸 권한이 없습니다");
  }

  private void write(
      HttpServletRequest request, HttpServletResponse response, HttpStatus status, String detail)
      throws IOException {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
    problem.setInstance(URI.create(request.getRequestURI()));
    response.setStatus(status.value());
    // MVC의 ProblemDetail 응답과 같은 Content-Type. Jackson은 바이트 스트림에 UTF-8로 쓴다
    response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    objectMapper.writeValue(response.getOutputStream(), problem);
  }
}
