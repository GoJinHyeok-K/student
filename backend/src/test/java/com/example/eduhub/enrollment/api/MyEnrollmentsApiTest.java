package com.example.eduhub.enrollment.api;

import static com.example.eduhub.support.TestAuth.employee;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.eduhub.auth.domain.Role;
import com.example.eduhub.auth.repository.EmployeeRepository;
import com.example.eduhub.course.domain.CourseSession;
import com.example.eduhub.enrollment.domain.EnrollmentStatus;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** FR-07 내 신청 내역 (테스트 DB 필요). 실행한 SQL 수는 Hibernate 통계로 센다. */
@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MyEnrollmentsApiTest {

  private static final String URI = "/api/me/enrollments";

  @Autowired private MockMvc mvc;
  @Autowired private EntityManager em;
  @Autowired private EmployeeRepository employeeRepository;

  private Long kim;
  private Long lee;
  private Long park;

  @BeforeEach
  void setUp() {
    EnrollmentFixtures f = new EnrollmentFixtures(em, employeeRepository);
    kim = f.employee("T2001", "김사원", Role.EMPLOYEE);
    lee = f.employee("T2002", "이사원", Role.EMPLOYEE);
    park = f.employee("T2003", "박사원", Role.EMPLOYEE);
    CourseSession full = f.session("Spring Boot 입문", LocalDate.of(2026, 12, 7), "본관", 1);
    CourseSession open = f.session("JPA 실전", LocalDate.of(2026, 12, 14), "온라인", 10);
    f.enroll(full, kim, EnrollmentStatus.CONFIRMED);
    f.enroll(full, lee, EnrollmentStatus.WAITING); // 대기 1번
    f.enroll(full, park, EnrollmentStatus.WAITING); // 대기 2번
    f.enroll(open, park, EnrollmentStatus.CONFIRMED);
    f.enroll(open, lee, EnrollmentStatus.CANCELLED);
    f.clear();
  }

  @Test
  @DisplayName("내 신청만 최근 신청순으로, 과정·회차 정보와 대기 순번(대기일 때만)을 함께 준다")
  void returnsOnlyMineNewestFirst() throws Exception {
    mvc.perform(get(URI).with(employee(park)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(2))
        .andExpect(jsonPath("$[0].courseTitle").value("JPA 실전"))
        .andExpect(jsonPath("$[0].place").value("온라인"))
        .andExpect(jsonPath("$[0].startDate").value("2026-12-14"))
        .andExpect(jsonPath("$[0].status").value("CONFIRMED"))
        .andExpect(jsonPath("$[0].waitingNo").doesNotExist())
        .andExpect(jsonPath("$[1].courseTitle").value("Spring Boot 입문"))
        .andExpect(jsonPath("$[1].status").value("WAITING"))
        .andExpect(jsonPath("$[1].waitingNo").value(2));

    mvc.perform(get(URI).with(employee(kim)))
        .andExpect(jsonPath("$.length()").value(1))
        .andExpect(jsonPath("$[0].status").value("CONFIRMED"));
  }

  @Test
  @DisplayName("status로 거를 수 있다. 취소 내역도 조회된다")
  void filtersByStatus() throws Exception {
    mvc.perform(get(URI).param("status", "WAITING").with(employee(lee)))
        .andExpect(jsonPath("$.length()").value(1))
        .andExpect(jsonPath("$[0].status").value("WAITING"))
        .andExpect(jsonPath("$[0].waitingNo").value(1));
    mvc.perform(get(URI).param("status", "CANCELLED").with(employee(lee)))
        .andExpect(jsonPath("$.length()").value(1))
        .andExpect(jsonPath("$[0].courseTitle").value("JPA 실전"));
    mvc.perform(get(URI).param("status", "COMPLETED").with(employee(lee)))
        .andExpect(jsonPath("$.length()").value(0));
  }

  @Test
  @DisplayName("잘못된 status는 400, 로그인하지 않으면 401")
  void rejectsBadStatusAndAnonymous() throws Exception {
    mvc.perform(get(URI).param("status", "NOPE").with(employee(kim)))
        .andExpect(status().isBadRequest());
    mvc.perform(get(URI)).andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName("목록은 SQL 한 번으로 조회한다 (N+1 없음, NFR-02)")
  void singleQuery() throws Exception {
    Statistics stats = em.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
    stats.clear();

    mvc.perform(get(URI).with(employee(park))).andExpect(status().isOk());

    assertThat(stats.getPrepareStatementCount()).isEqualTo(1);
  }
}
