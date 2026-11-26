package com.example.eduhub.enrollment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.eduhub.common.exception.ConflictException;
import com.example.eduhub.common.exception.NotFoundException;
import com.example.eduhub.course.domain.Course;
import com.example.eduhub.course.domain.CourseSession;
import com.example.eduhub.course.domain.CourseSessionErrorCode;
import com.example.eduhub.enrollment.domain.Enrollment;
import com.example.eduhub.enrollment.domain.EnrollmentErrorCode;
import com.example.eduhub.enrollment.domain.EnrollmentStatus;
import com.example.eduhub.enrollment.dto.EnrollmentResponse;
import com.example.eduhub.enrollment.repository.EnrollmentRepository;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

// 로컬 PostgreSQL 테스트 DB에서 신청 규칙과 DB 제약을 확인한다 (FR-04, NFR-01). 동시성은 W6 테스트가 맡는다.
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import({EnrollmentCommandService.class, EnrollmentCommandServiceTest.FixedClock.class})
class EnrollmentCommandServiceTest {

  private static final OffsetDateTime NOW =
      OffsetDateTime.of(2026, 11, 12, 0, 0, 0, 0, ZoneOffset.ofHours(9));

  /** 오늘 = 2026-11-12 (Asia/Seoul) */
  @TestConfiguration
  static class FixedClock {
    @Bean
    Clock clock() {
      return Clock.fixed(NOW.toInstant(), ZoneId.of("Asia/Seoul"));
    }
  }

  private static final LocalDate START = LocalDate.of(2026, 12, 1);
  private static final Long EMPLOYEE = 1001L;

  @Autowired private EnrollmentCommandService service;
  @Autowired private EnrollmentRepository enrollmentRepository;
  @Autowired private EntityManager em;

  private Course course;

  private CourseSession newSession(LocalDate startDate, int capacity) {
    if (course == null) {
      course = Course.create("JPA 기초", "개발", null);
      em.persist(course);
    }
    CourseSession session = course.addSession(startDate, "A동", capacity);
    em.flush();
    return session;
  }

  /** 1차 캐시를 비우고 DB에 저장된 확정 인원을 다시 읽는다 */
  private int reloadedConfirmedCount(Long sessionId) {
    em.flush();
    em.clear();
    return em.find(CourseSession.class, sessionId).getConfirmedCount();
  }

  private long enrollmentRows(Long sessionId) {
    em.flush();
    return em.createQuery("select count(e) from Enrollment e where e.session.id = :id", Long.class)
        .setParameter("id", sessionId)
        .getSingleResult();
  }

  private void assertConflict(Runnable action, String code) {
    assertThatThrownBy(action::run)
        .isInstanceOf(ConflictException.class)
        .extracting("code")
        .isEqualTo(code);
  }

  @Test
  @DisplayName("S1: 열린 회차에 신청하면 CONFIRMED로 저장되고 확정 인원이 1이 된다")
  void enrollConfirms() {
    CourseSession session = newSession(START, 10);

    EnrollmentResponse response = service.enroll(session.getId(), EMPLOYEE);

    assertThat(response.id()).isNotNull();
    assertThat(response.sessionId()).isEqualTo(session.getId());
    assertThat(response.courseId()).isEqualTo(course.getId());
    assertThat(response.employeeId()).isEqualTo(EMPLOYEE);
    assertThat(response.status()).isEqualTo(EnrollmentStatus.CONFIRMED);
    assertThat(response.enrolledAt().toInstant()).isEqualTo(NOW.toInstant());
    assertThat(reloadedConfirmedCount(session.getId())).isEqualTo(1);
    assertThat(enrollmentRepository.findById(response.id()).orElseThrow().getStatus())
        .isEqualTo(EnrollmentStatus.CONFIRMED);
  }

  @Test
  @DisplayName("S2: 없는 회차는 404")
  void enrollUnknownSession() {
    assertThatThrownBy(() -> service.enroll(999_999_999L, EMPLOYEE))
        .isInstanceOf(NotFoundException.class)
        .hasMessageContaining("999999999");
  }

  @Test
  @DisplayName("S3: 종료된 회차는 409 SESSION_CLOSED이고 신청 행이 없다")
  void enrollClosedSession() {
    CourseSession session = newSession(START, 10);
    session.close();
    em.flush();

    assertConflict(
        () -> service.enroll(session.getId(), EMPLOYEE), CourseSessionErrorCode.SESSION_CLOSED);
    assertThat(enrollmentRows(session.getId())).isZero();
  }

  @Test
  @DisplayName("S4: 오늘이 시작일이거나 시작일 다음날이면 409 ENROLLMENT_CLOSED")
  void enrollAfterDeadline() {
    CourseSession today = newSession(LocalDate.of(2026, 11, 12), 10);
    CourseSession yesterday = newSession(LocalDate.of(2026, 11, 11), 10);

    assertConflict(
        () -> service.enroll(today.getId(), EMPLOYEE), EnrollmentErrorCode.ENROLLMENT_CLOSED);
    assertConflict(
        () -> service.enroll(yesterday.getId(), EMPLOYEE), EnrollmentErrorCode.ENROLLMENT_CLOSED);
  }

  @Test
  @DisplayName("S5: 오늘이 시작일 전날이면 신청된다")
  void enrollOnDayBefore() {
    CourseSession session = newSession(LocalDate.of(2026, 11, 13), 10);

    EnrollmentResponse response = service.enroll(session.getId(), EMPLOYEE);

    assertThat(response.status()).isEqualTo(EnrollmentStatus.CONFIRMED);
  }

  @Test
  @DisplayName("S6: 같은 사람이 같은 회차에 두 번 신청하면 409 ALREADY_ENROLLED이고 확정 인원은 1")
  void enrollTwice() {
    CourseSession session = newSession(START, 10);
    service.enroll(session.getId(), EMPLOYEE);

    assertConflict(
        () -> service.enroll(session.getId(), EMPLOYEE), EnrollmentErrorCode.ALREADY_ENROLLED);
    assertThat(reloadedConfirmedCount(session.getId())).isEqualTo(1);
  }

  @Test
  @DisplayName("S7: 같은 과정의 다른 회차에는 신청할 수 있다")
  void enrollOtherSessionOfSameCourse() {
    CourseSession first = newSession(START, 10);
    CourseSession second = newSession(START.plusDays(7), 10);
    service.enroll(first.getId(), EMPLOYEE);

    EnrollmentResponse response = service.enroll(second.getId(), EMPLOYEE);

    assertThat(response.sessionId()).isEqualTo(second.getId());
  }

  @Test
  @DisplayName("S8: 정원이 차면 대기(WAITING) 1번으로 받고 확정 인원은 그대로다 (FR-05)")
  void enrollFullBecomesWaiting() {
    CourseSession session = newSession(START, 1);
    service.enroll(session.getId(), EMPLOYEE);

    EnrollmentResponse waiting = service.enroll(session.getId(), 1002L);

    assertThat(waiting.status()).isEqualTo(EnrollmentStatus.WAITING);
    assertThat(waiting.waitingNo()).isEqualTo(1);
    assertThat(reloadedConfirmedCount(session.getId())).isEqualTo(1);
  }

  @Test
  @DisplayName("S8-2: 대기는 정원의 50%(올림)까지. 정원 3이면 대기 2명, 그다음은 409 SESSION_FULL (D-02, D-18)")
  void waitlistLimit() {
    CourseSession session = newSession(START, 3);
    for (long i = 0; i < 3; i++) {
      service.enroll(session.getId(), 2000L + i);
    }
    assertThat(service.enroll(session.getId(), 3001L).waitingNo()).isEqualTo(1);
    assertThat(service.enroll(session.getId(), 3002L).waitingNo()).isEqualTo(2);

    assertConflict(
        () -> service.enroll(session.getId(), 3003L), CourseSessionErrorCode.SESSION_FULL);
    assertThat(enrollmentRows(session.getId())).isEqualTo(5);
  }

  @Test
  @DisplayName("C1: 확정을 취소하면 대기 1순위가 확정되고 확정 인원은 그대로다 (FR-06)")
  void cancelPromotesFirstWaiting() {
    CourseSession session = newSession(START, 1);
    EnrollmentResponse mine = service.enroll(session.getId(), EMPLOYEE);
    EnrollmentResponse first = service.enroll(session.getId(), 1002L);

    service.cancel(mine.id(), EMPLOYEE);

    em.flush();
    em.clear();
    assertThat(enrollmentRepository.findById(mine.id()).orElseThrow().getStatus())
        .isEqualTo(EnrollmentStatus.CANCELLED);
    assertThat(enrollmentRepository.findById(first.id()).orElseThrow().getStatus())
        .isEqualTo(EnrollmentStatus.CONFIRMED);
    assertThat(reloadedConfirmedCount(session.getId())).isEqualTo(1);
  }

  @Test
  @DisplayName("C2: 대기자가 없으면 확정 취소 시 좌석을 돌려준다. 대기를 취소하면 확정 인원은 그대로다")
  void cancelReleasesSeatOrKeepsIt() {
    // newSession은 같은 과정에 회차를 붙이므로, em.clear() 전에 두 회차를 모두 만든다
    CourseSession open = newSession(START, 10);
    CourseSession full = newSession(START.plusDays(1), 1);
    EnrollmentResponse confirmed = service.enroll(open.getId(), EMPLOYEE);
    service.cancel(confirmed.id(), EMPLOYEE);
    assertThat(reloadedConfirmedCount(open.getId())).isZero();

    service.enroll(full.getId(), 1002L);
    EnrollmentResponse waiting = service.enroll(full.getId(), EMPLOYEE);
    service.cancel(waiting.id(), EMPLOYEE);
    assertThat(reloadedConfirmedCount(full.getId())).isEqualTo(1);
  }

  @Test
  @DisplayName("C3: 남의 신청이나 없는 신청은 404, 이미 취소한 신청은 409 NOT_CANCELLABLE")
  void cancelRules() {
    CourseSession session = newSession(START, 10);
    EnrollmentResponse mine = service.enroll(session.getId(), EMPLOYEE);

    assertThatThrownBy(() -> service.cancel(mine.id(), 1002L))
        .isInstanceOf(NotFoundException.class);
    assertThatThrownBy(() -> service.cancel(999_999L, EMPLOYEE))
        .isInstanceOf(NotFoundException.class);

    service.cancel(mine.id(), EMPLOYEE);
    assertConflict(() -> service.cancel(mine.id(), EMPLOYEE), EnrollmentErrorCode.NOT_CANCELLABLE);
  }

  @Test
  @DisplayName("C4: 회차 시작일 당일에는 취소할 수 없다 409 CANCEL_CLOSED (D-01)")
  void cancelAfterDeadline() {
    CourseSession session = newSession(LocalDate.of(2026, 11, 13), 10); // 오늘(11-12) 신청, 내일 시작
    EnrollmentResponse mine = service.enroll(session.getId(), EMPLOYEE);
    em.createNativeQuery("update course_session set start_date = :d where id = :id")
        .setParameter("d", LocalDate.of(2026, 11, 12))
        .setParameter("id", session.getId())
        .executeUpdate();
    em.clear();

    assertConflict(() -> service.cancel(mine.id(), EMPLOYEE), EnrollmentErrorCode.CANCEL_CLOSED);
  }

  @Test
  @DisplayName("S9: 정원이 찬 회차에 이미 신청한 사람이 다시 신청하면 ALREADY_ENROLLED")
  void enrollAgainWhenFull() {
    CourseSession session = newSession(START, 1);
    service.enroll(session.getId(), EMPLOYEE);

    assertConflict(
        () -> service.enroll(session.getId(), EMPLOYEE), EnrollmentErrorCode.ALREADY_ENROLLED);
  }

  @Test
  @DisplayName("S10: 취소한 신청이 있어도 같은 사람이 다시 신청할 수 있다")
  void enrollAfterCancelled() {
    CourseSession session = newSession(START, 10);
    // CANCELLED를 만드는 메서드는 FR-06에서 생기므로 네이티브 INSERT로 넣는다
    em.createNativeQuery(
            "insert into enrollment (session_id, employee_id, status, enrolled_at)"
                + " values (:sessionId, :employeeId, 'CANCELLED', now())")
        .setParameter("sessionId", session.getId())
        .setParameter("employeeId", EMPLOYEE)
        .executeUpdate();

    EnrollmentResponse response = service.enroll(session.getId(), EMPLOYEE);

    assertThat(response.status()).isEqualTo(EnrollmentStatus.CONFIRMED);
  }

  @Test
  @DisplayName("S11: 같은 회차·사람의 CONFIRMED 행 두 개는 유일 인덱스 위반이다")
  void uniqueIndexRejectsDuplicates() {
    CourseSession session = newSession(START, 10);
    em.persist(Enrollment.confirm(session, EMPLOYEE, NOW));

    // IDENTITY 키라 persist 시점에 INSERT가 나간다
    assertThatThrownBy(
            () -> {
              em.persist(Enrollment.confirm(session, EMPLOYEE, NOW));
              em.flush();
            })
        .satisfiesAnyOf(
            e -> assertThat(e).isInstanceOf(ConstraintViolationException.class),
            e -> assertThat(e).hasCauseInstanceOf(ConstraintViolationException.class))
        .satisfies(
            e -> {
              // Hibernate의 getConstraintName()은 DB 메시지가 한국어면 null이라 원인 메시지로 이름을 확인한다
              Throwable t = e;
              boolean named = false;
              while (t != null) {
                if (t instanceof ConstraintViolationException cve
                    && "uk_enrollment_session_employee_active"
                        .equalsIgnoreCase(cve.getConstraintName())) {
                  named = true;
                }
                if (t.getMessage() != null
                    && t.getMessage()
                        .toLowerCase()
                        .contains("uk_enrollment_session_employee_active")) {
                  named = true;
                }
                t = t.getCause();
              }
              assertThat(named).isTrue();
            });
  }
}
