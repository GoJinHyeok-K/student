package com.example.eduhub.enrollment.api;

import static com.example.eduhub.support.TestAuth.employee;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.eduhub.auth.domain.Role;
import com.example.eduhub.auth.repository.EmployeeRepository;
import com.example.eduhub.course.domain.CourseSession;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** FR-05·06과 NFR-03을 API로 확인한다: 대기 등록, 본인 신청만 취소, 취소하면 대기자 자동 확정 (테스트 DB 필요). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class EnrollmentCancelApiTest {

  @Autowired private MockMvc mvc;
  @Autowired private EntityManager em;
  @Autowired private EmployeeRepository employeeRepository;

  private Long kim;
  private Long lee;
  private Long sessionId;

  @BeforeEach
  void setUp() {
    EnrollmentFixtures f = new EnrollmentFixtures(em, employeeRepository);
    kim = f.employee("T4001", "김사원", Role.EMPLOYEE);
    lee = f.employee("T4002", "이사원", Role.EMPLOYEE);
    LocalDate start = LocalDate.now(ZoneId.of("Asia/Seoul")).plusDays(10);
    CourseSession session = f.session("Spring Boot 입문", start, "본관 3층", 1);
    sessionId = session.getId();
    f.clear();
  }

  private Integer enroll(Long employeeId, String expectedStatus) throws Exception {
    String body =
        mvc.perform(post("/api/v1/sessions/{id}/enrollments", sessionId).with(employee(employeeId)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value(expectedStatus))
            .andExpect(jsonPath("$.employeeId").value(employeeId))
            .andReturn()
            .getResponse()
            .getContentAsString();
    return JsonPath.read(body, "$.id");
  }

  @Test
  @DisplayName("정원이 차면 대기 1번, 남의 신청 취소는 404, 본인이 취소하면 대기자가 확정된다")
  void waitCancelPromote() throws Exception {
    Integer kimEnrollment = enroll(kim, "CONFIRMED");
    mvc.perform(post("/api/v1/sessions/{id}/enrollments", sessionId).with(employee(lee)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.status").value("WAITING"))
        .andExpect(jsonPath("$.waitingNo").value(1));

    // NFR-03: 이사원은 김사원의 신청을 취소할 수 없다. 존재도 알려 주지 않는다
    mvc.perform(delete("/api/v1/enrollments/{id}", kimEnrollment).with(employee(lee)))
        .andExpect(status().isNotFound());

    mvc.perform(delete("/api/v1/enrollments/{id}", kimEnrollment).with(employee(kim)))
        .andExpect(status().isNoContent());

    mvc.perform(get("/api/me/enrollments").with(employee(lee)))
        .andExpect(jsonPath("$[0].status").value("CONFIRMED"))
        .andExpect(jsonPath("$[0].waitingNo").doesNotExist());
    mvc.perform(get("/api/me/enrollments").with(employee(kim)))
        .andExpect(jsonPath("$[0].status").value("CANCELLED"));
  }

  @Test
  @DisplayName("정원 1이면 대기는 1명까지, 그다음은 409 SESSION_FULL. 취소 후 같은 회차에 다시 신청할 수 있다")
  void waitlistFullAndReenroll() throws Exception {
    Long park =
        new EnrollmentFixtures(em, employeeRepository).employee("T4003", "박사원", Role.EMPLOYEE);
    Integer kimEnrollment = enroll(kim, "CONFIRMED");
    enroll(lee, "WAITING");
    mvc.perform(post("/api/v1/sessions/{id}/enrollments", sessionId).with(employee(park)))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("SESSION_FULL"));

    mvc.perform(delete("/api/v1/enrollments/{id}", kimEnrollment).with(employee(kim)))
        .andExpect(status().isNoContent());
    mvc.perform(delete("/api/v1/enrollments/{id}", kimEnrollment).with(employee(kim)))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("NOT_CANCELLABLE"));

    enroll(kim, "WAITING"); // 이사원이 확정됐으므로 김사원은 이제 대기
  }
}
