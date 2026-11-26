package com.example.eduhub.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.eduhub.auth.domain.Employee;
import com.example.eduhub.auth.domain.Role;
import com.example.eduhub.auth.repository.EmployeeRepository;
import com.jayway.jsonpath.JsonPath;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** NFR-03, D-15: 실제 로그인으로 받은 토큰과 실제 SecurityFilterChain으로 확인한다 (테스트 DB 필요). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AuthSecurityTest {

  private static final String PASSWORD = "pw-1234";

  @Autowired private MockMvc mvc;
  @Autowired private EmployeeRepository employeeRepository;
  @Autowired private PasswordEncoder passwordEncoder;
  @Autowired private JwtEncoder jwtEncoder;
  @Autowired private JwtDecoder jwtDecoder;

  private Employee employee;

  @BeforeEach
  void setUp() {
    String hash = passwordEncoder.encode(PASSWORD);
    employee = employeeRepository.save(new Employee("T0001", "테스트사원", "QA", hash, Role.EMPLOYEE));
    employeeRepository.save(new Employee("T0002", "테스트관리자", "인사", hash, Role.ADMIN));
    employeeRepository.save(new Employee("T0003", "비번없음", null, null, Role.EMPLOYEE));
  }

  private static String loginBody(String employeeNo, String password) {
    return """
        {"employeeNo":"%s","password":"%s"}"""
        .formatted(employeeNo, password);
  }

  private String login(String employeeNo) throws Exception {
    String body =
        mvc.perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(loginBody(employeeNo, PASSWORD)))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    return JsonPath.read(body, "$.accessToken");
  }

  @Test
  @DisplayName("로그인: 사번·비밀번호가 맞으면 토큰과 사용자 정보를 주고, 그 토큰으로 /api/me를 본다")
  void loginSucceedsAndTokenWorks() throws Exception {
    mvc.perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginBody("T0001", PASSWORD)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.expiresIn").value(3600))
        .andExpect(jsonPath("$.user.employeeId").value(employee.getId()))
        .andExpect(jsonPath("$.user.employeeNo").value("T0001"))
        .andExpect(jsonPath("$.user.role").value("EMPLOYEE"))
        .andExpect(jsonPath("$.user.passwordHash").doesNotExist());

    String token = login("T0001");
    mvc.perform(get("/api/me").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.employeeId").value(employee.getId()))
        .andExpect(jsonPath("$.name").value("테스트사원"));
  }

  @Test
  @DisplayName("토큰: HS256, sub=사원 id, role 클레임, 만료 60분")
  void tokenHasExpectedClaims() throws Exception {
    Jwt jwt = jwtDecoder.decode(login("T0001"));

    assertThat(jwt.getHeaders()).containsEntry("alg", "HS256");
    assertThat(jwt.getSubject()).isEqualTo(String.valueOf(employee.getId()));
    assertThat(jwt.getClaimAsString("role")).isEqualTo("EMPLOYEE");
    assertThat(jwt.getExpiresAt()).isEqualTo(jwt.getIssuedAt().plusSeconds(3600));
  }

  @Test
  @DisplayName("로그인: 비밀번호가 틀리든, 사번이 없든, 비밀번호가 없는 계정이든 같은 401 ProblemDetail")
  void loginFailuresAreIndistinguishable() throws Exception {
    String expectedDetail = "사번 또는 비밀번호가 올바르지 않습니다";
    for (String body :
        new String[] {
          loginBody("T0001", "wrong"), loginBody("NOPE", PASSWORD), loginBody("T0003", PASSWORD)
        }) {
      mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
          .andExpect(status().isUnauthorized())
          .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
          .andExpect(jsonPath("$.detail").value(expectedDetail))
          .andExpect(jsonPath("$.accessToken").doesNotExist());
    }
  }

  @Test
  @DisplayName("로그인: 사번이나 비밀번호가 비어 있으면 400")
  void loginRejectsBlank() throws Exception {
    mvc.perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginBody("", "")))
        .andExpect(status().isBadRequest());
  }

  @Test
  @DisplayName("인증: 토큰이 없으면 401 ProblemDetail과 WWW-Authenticate: Bearer")
  void missingTokenIs401() throws Exception {
    mvc.perform(get("/api/me"))
        .andExpect(status().isUnauthorized())
        .andExpect(header().string("WWW-Authenticate", org.hamcrest.Matchers.startsWith("Bearer")))
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.status").value(401));
  }

  @Test
  @DisplayName("인증: 형식이 깨진 토큰, 다른 키로 서명한 위조 토큰, 만료된 토큰은 401")
  void invalidTokensAre401() throws Exception {
    Instant now = Instant.now();
    JwtClaimsSet adminClaims =
        JwtClaimsSet.builder()
            .subject(String.valueOf(employee.getId()))
            .claim("role", "ADMIN")
            .issuedAt(now)
            .expiresAt(now.plusSeconds(600))
            .build();
    byte[] otherKey = "attacker-secret-attacker-secret-0123456789".getBytes(StandardCharsets.UTF_8);
    String forged =
        new NimbusJwtEncoder(new ImmutableSecret<>(new SecretKeySpec(otherKey, "HmacSHA256")))
            .encode(
                JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), adminClaims))
            .getTokenValue();
    String expired =
        jwtEncoder
            .encode(
                JwtEncoderParameters.from(
                    JwsHeader.with(MacAlgorithm.HS256).build(),
                    JwtClaimsSet.builder()
                        .subject(String.valueOf(employee.getId()))
                        .claim("role", "EMPLOYEE")
                        .issuedAt(now.minusSeconds(7200))
                        .expiresAt(now.minusSeconds(3600))
                        .build()))
            .getTokenValue();

    for (String token : new String[] {"abc.def.ghi", forged, expired}) {
      mvc.perform(get("/api/me").header("Authorization", "Bearer " + token))
          .andExpect(status().isUnauthorized());
    }
  }

  @Test
  @DisplayName("공개: 과정 목록 조회와 헬스 체크는 로그인 없이 된다")
  void publicEndpoints() throws Exception {
    mvc.perform(get("/api/v1/courses")).andExpect(status().isOk());
    mvc.perform(get("/api/health")).andExpect(status().isOk());
  }

  @Test
  @DisplayName("과정 등록(FR-03): 토큰 없음 401, 사원 403, 관리자 201")
  void createCourseRequiresAdmin() throws Exception {
    String course =
        """
        {"title":"보안 테스트 과정","category":"개발","description":"설명"}""";
    mvc.perform(
            post("/api/v1/admin/courses").contentType(MediaType.APPLICATION_JSON).content(course))
        .andExpect(status().isUnauthorized());
    mvc.perform(
            post("/api/v1/admin/courses")
                .header("Authorization", "Bearer " + login("T0001"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(course))
        .andExpect(status().isForbidden())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    mvc.perform(
            post("/api/v1/admin/courses")
                .header("Authorization", "Bearer " + login("T0002"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(course))
        .andExpect(status().isCreated());
  }

  @Test
  @DisplayName("관리자 API(/api/admin/**, GET 외 /api/v1/courses/**)는 사원 토큰이면 403")
  void adminApisForbidEmployees() throws Exception {
    String token = "Bearer " + login("T0001");
    mvc.perform(get("/api/admin/sessions/1/roster").header("Authorization", token))
        .andExpect(status().isForbidden());
    mvc.perform(post("/api/v1/courses").header("Authorization", token))
        .andExpect(status().isForbidden());
  }
}
