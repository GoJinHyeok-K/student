package com.example.eduhub.dev;

import com.example.eduhub.auth.domain.Employee;
import com.example.eduhub.auth.domain.Role;
import com.example.eduhub.auth.repository.EmployeeRepository;
import com.example.eduhub.course.domain.Course;
import com.example.eduhub.course.domain.CourseSession;
import com.example.eduhub.course.repository.CourseRepository;
import com.example.eduhub.enrollment.domain.Enrollment;
import com.example.eduhub.enrollment.repository.EnrollmentRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * dev 프로필 전용 개발 데이터 (D-15). 운영·테스트 프로필에서는 만들어지지 않는다.
 *
 * <ul>
 *   <li>계정 3개: E1001 김사원, E1002 이사원(EMPLOYEE), A0001 박관리(ADMIN). 비밀번호는 EDUHUB_DEV_PASSWORD
 *   <li>계정을 처음 만들 때만: 이미 시작한 회차("Git 협업 기초")와 확정자 2명 (FR-08 수료 처리 확인용)
 * </ul>
 *
 * <p>비밀번호를 저장소에 두지 않으므로, EDUHUB_DEV_PASSWORD가 비어 있으면 아무것도 만들지 않는다.
 */
@Component
@Profile("dev")
class DevDataLoader implements ApplicationRunner {

  private static final Logger log = LoggerFactory.getLogger(DevDataLoader.class);

  private final EmployeeRepository employeeRepository;
  private final CourseRepository courseRepository;
  private final EnrollmentRepository enrollmentRepository;
  private final PasswordEncoder passwordEncoder;
  private final Clock clock;
  private final String password;

  DevDataLoader(
      EmployeeRepository employeeRepository,
      CourseRepository courseRepository,
      EnrollmentRepository enrollmentRepository,
      PasswordEncoder passwordEncoder,
      Clock clock,
      @Value("${eduhub.dev.password:}") String password) {
    this.employeeRepository = employeeRepository;
    this.courseRepository = courseRepository;
    this.enrollmentRepository = enrollmentRepository;
    this.passwordEncoder = passwordEncoder;
    this.clock = clock;
    this.password = password;
  }

  @Override
  @Transactional
  public void run(ApplicationArguments args) {
    if (password == null || password.isBlank()) {
      log.warn("EDUHUB_DEV_PASSWORD가 없어 개발용 계정을 만들지 않습니다 (.env.example 참고)");
      return;
    }
    if (employeeRepository.findByEmployeeNo("E1001").isPresent()) {
      return;
    }
    String hash = passwordEncoder.encode(password);
    Employee kim =
        employeeRepository.save(new Employee("E1001", "김사원", "개발1팀", hash, Role.EMPLOYEE));
    Employee lee =
        employeeRepository.save(new Employee("E1002", "이사원", "개발2팀", hash, Role.EMPLOYEE));
    employeeRepository.save(new Employee("A0001", "박관리", "인사팀", hash, Role.ADMIN));

    // FR-08 확인용: 사흘 전에 시작한 회차와 확정자 2명. 시작한 회차는 신청 API로 넣을 수 없어 직접 만든다
    LocalDate today = LocalDate.now(clock);
    Course git = Course.create("Git 협업 기초", "개발", "브랜치, PR, 충돌 해결");
    CourseSession started = git.addSession(today.minusDays(3), "본관 2층", 10);
    git.addSession(today.plusDays(14), "온라인", 1); // 정원 1: 마감 표시 확인용
    courseRepository.saveAndFlush(git);
    OffsetDateTime now = OffsetDateTime.now(clock);
    for (Employee e : new Employee[] {kim, lee}) {
      started.reserveSeat();
      enrollmentRepository.save(Enrollment.confirm(started, e.getId(), now));
    }
    log.info("dev 개발용 계정 3개(E1001, E1002, A0001)와 데모 과정을 만들었습니다");
  }
}
