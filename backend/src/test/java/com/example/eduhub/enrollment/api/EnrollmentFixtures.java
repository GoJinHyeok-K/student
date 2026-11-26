package com.example.eduhub.enrollment.api;

import com.example.eduhub.auth.domain.Employee;
import com.example.eduhub.auth.domain.Role;
import com.example.eduhub.auth.repository.EmployeeRepository;
import com.example.eduhub.course.domain.Course;
import com.example.eduhub.course.domain.CourseSession;
import com.example.eduhub.enrollment.domain.Enrollment;
import com.example.eduhub.enrollment.domain.EnrollmentStatus;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/**
 * FR-07·08 API 테스트용 데이터. 테스트 트랜잭션 안에서 만들고 롤백한다.
 *
 * <p>대기(WAITING) 신청을 만드는 기능(FR-05)이 아직 없으므로, 대기 상태는 확정으로 저장한 뒤 SQL로 바꾼다.
 */
final class EnrollmentFixtures {

  private static final OffsetDateTime BASE =
      OffsetDateTime.of(2026, 11, 1, 9, 0, 0, 0, ZoneOffset.ofHours(9));

  private final EntityManager em;
  private final EmployeeRepository employeeRepository;
  private int minutes;

  EnrollmentFixtures(EntityManager em, EmployeeRepository employeeRepository) {
    this.em = em;
    this.employeeRepository = employeeRepository;
  }

  Long employee(String employeeNo, String name, Role role) {
    return employeeRepository.save(new Employee(employeeNo, name, "개발팀", null, role)).getId();
  }

  CourseSession session(String courseTitle, LocalDate startDate, String place, int capacity) {
    Course course = Course.create(courseTitle, "개발", null);
    CourseSession session = course.addSession(startDate, place, capacity);
    em.persist(course);
    em.flush();
    return session;
  }

  /** 신청 시각은 호출 순서대로 1분씩 늘어난다 */
  Long enroll(CourseSession session, Long employeeId, EnrollmentStatus status) {
    OffsetDateTime at = BASE.plusMinutes(minutes++);
    if (status == EnrollmentStatus.CONFIRMED || status == EnrollmentStatus.COMPLETED) {
      session.reserveSeat();
    }
    Enrollment enrollment = Enrollment.confirm(session, employeeId, at);
    em.persist(enrollment);
    em.flush();
    if (status != EnrollmentStatus.CONFIRMED) {
      em.createNativeQuery("update enrollment set status = :status where id = :id")
          .setParameter("status", status.name())
          .setParameter("id", enrollment.getId())
          .executeUpdate();
    }
    return enrollment.getId();
  }

  void clear() {
    em.flush();
    em.clear();
  }
}
