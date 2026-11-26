package com.example.eduhub.enrollment.api;

import static com.example.eduhub.support.TestAuth.admin;
import static com.example.eduhub.support.TestAuth.employee;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.eduhub.auth.domain.Role;
import com.example.eduhub.auth.repository.EmployeeRepository;
import com.example.eduhub.course.domain.CourseSession;
import com.example.eduhub.enrollment.domain.EnrollmentStatus;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/** FR-08 명단과 수료 처리 (테스트 DB 필요). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RosterApiTest {

  @Autowired private MockMvc mvc;
  @Autowired private EntityManager em;
  @Autowired private EmployeeRepository employeeRepository;

  private Long adminId;
  private Long kim;
  private Long lee;
  private Long park;
  private Long choi;
  private Long started;
  private Long upcoming;

  @BeforeEach
  void setUp() {
    EnrollmentFixtures f = new EnrollmentFixtures(em, employeeRepository);
    LocalDate today = LocalDate.now(ZoneId.of("Asia/Seoul"));
    adminId = f.employee("T3000", "박관리", Role.ADMIN);
    kim = f.employee("T3001", "김사원", Role.EMPLOYEE);
    lee = f.employee("T3002", "이사원", Role.EMPLOYEE);
    park = f.employee("T3003", "박사원", Role.EMPLOYEE);
    choi = f.employee("T3004", "최사원", Role.EMPLOYEE);
    CourseSession s1 = f.session("Git 협업 기초", today.minusDays(1), "본관", 2);
    CourseSession s2 = f.session("Git 협업 기초", today.plusDays(7), "본관", 10);
    started = s1.getId();
    upcoming = s2.getId();
    f.enroll(s1, kim, EnrollmentStatus.CONFIRMED);
    f.enroll(s1, choi, EnrollmentStatus.CANCELLED);
    f.enroll(s1, lee, EnrollmentStatus.WAITING); // 대기 1번
    f.enroll(s2, kim, EnrollmentStatus.CONFIRMED);
    f.clear();
  }

  private MockHttpServletRequestBuilder completions(Long sessionId, Long... employeeIds) {
    return post("/api/admin/sessions/{id}/completions", sessionId)
        .with(admin(adminId))
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"employeeIds\":" + Arrays.toString(employeeIds) + "}");
  }

  @Test
  @DisplayName("명단: 확정자와 대기자를 사번·이름과 함께, 대기자는 대기 순번을 준다 (취소는 빠진다)")
  void rosterShowsConfirmedAndWaiting() throws Exception {
    mvc.perform(get("/api/admin/sessions/{id}/roster", started).with(admin(adminId)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.courseTitle").value("Git 협업 기초"))
        .andExpect(jsonPath("$.capacity").value(2))
        .andExpect(jsonPath("$.confirmed.length()").value(1))
        .andExpect(jsonPath("$.confirmed[0].employeeNo").value("T3001"))
        .andExpect(jsonPath("$.confirmed[0].name").value("김사원"))
        .andExpect(jsonPath("$.confirmed[0].waitingNo").doesNotExist())
        .andExpect(jsonPath("$.waiting.length()").value(1))
        .andExpect(jsonPath("$.waiting[0].name").value("이사원"))
        .andExpect(jsonPath("$.waiting[0].waitingNo").value(1));
  }

  @Test
  @DisplayName("명단·수료: 사원 토큰이면 403, 토큰이 없으면 401")
  void requiresAdmin() throws Exception {
    mvc.perform(get("/api/admin/sessions/{id}/roster", started).with(employee(kim)))
        .andExpect(status().isForbidden());
    mvc.perform(
            post("/api/admin/sessions/{id}/completions", started)
                .with(employee(kim))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"employeeIds\":[" + kim + "]}"))
        .andExpect(status().isForbidden());
    mvc.perform(get("/api/admin/sessions/{id}/roster", started))
        .andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName("수료: 확정자만 처리하고, 대기·취소·신청 없음은 사유를 돌려준다. 다시 처리하면 '이미 수료'")
  void completesOnlyConfirmed() throws Exception {
    mvc.perform(completions(started, kim, lee, choi, park, kim))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.completed.length()").value(1))
        .andExpect(jsonPath("$.completed[0]").value(kim))
        .andExpect(jsonPath("$.failed.length()").value(3))
        .andExpect(jsonPath("$.failed[0].employeeId").value(lee))
        .andExpect(jsonPath("$.failed[0].reason").value("대기 중인 신청"))
        .andExpect(jsonPath("$.failed[1].reason").value("취소된 신청"))
        .andExpect(jsonPath("$.failed[2].reason").value("이 회차 신청 내역 없음"));

    mvc.perform(completions(started, kim))
        .andExpect(jsonPath("$.completed.length()").value(0))
        .andExpect(jsonPath("$.failed[0].reason").value("이미 수료 처리됨"));

    mvc.perform(get("/api/admin/sessions/{id}/roster", started).with(admin(adminId)))
        .andExpect(jsonPath("$.confirmed[0].status").value("COMPLETED"));
  }

  @Test
  @DisplayName("수료: 회차 시작일 전이면 409 SESSION_NOT_STARTED, 아무도 처리하지 않는다")
  void rejectsBeforeStart() throws Exception {
    mvc.perform(completions(upcoming, kim))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("SESSION_NOT_STARTED"));
    mvc.perform(get("/api/admin/sessions/{id}/roster", upcoming).with(admin(adminId)))
        .andExpect(jsonPath("$.confirmed[0].status").value("CONFIRMED"));
  }

  @Test
  @DisplayName("수료: 빈 목록은 400, 없는 회차는 404")
  void rejectsEmptyAndUnknown() throws Exception {
    mvc.perform(completions(started)).andExpect(status().isBadRequest());
    mvc.perform(completions(999_999L, kim)).andExpect(status().isNotFound());
    mvc.perform(get("/api/admin/sessions/{id}/roster", 999_999L).with(admin(adminId)))
        .andExpect(status().isNotFound());
  }
}
