package com.example.eduhub.common.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** NFR-04: OpenAPI 문서 정보. 프론트 클라이언트는 이 스펙(/api-docs)에서 생성한다. */
@Configuration
public class OpenApiConfig {

  /** 로그인이 필요한 API는 {@code @SecurityRequirement(name = "bearerAuth")}를 단다 (NFR-03, D-15) */
  public static final String BEARER_AUTH = "bearerAuth";

  @Bean
  public OpenAPI eduhubOpenApi() {
    return new OpenAPI()
        .info(new Info().title("EduHub API").description("사내 교육과정 조회 및 수강 신청 API").version("v1"))
        .components(
            new Components()
                .addSecuritySchemes(
                    BEARER_AUTH,
                    new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                        .description("POST /api/auth/login 으로 받은 accessToken")));
  }
}
