package com.example.eduhub.enrollment.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.example.eduhub.common.exception.ConflictException;
import com.example.eduhub.course.domain.Course;
import com.example.eduhub.course.domain.CourseSession;
import com.example.eduhub.course.repository.CourseSessionRepository;
import com.example.eduhub.enrollment.domain.Enrollment;
import com.example.eduhub.enrollment.domain.EnrollmentErrorCode;
import com.example.eduhub.enrollment.repository.EnrollmentRepository;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;

// saveAndFlush 예외 변환 분기를 DB 없이 확인한다 (FR-04)
class EnrollmentCommandServiceUnitTest {

  private final CourseSessionRepository sessionRepository = mock(CourseSessionRepository.class);
  private final EnrollmentRepository enrollmentRepository = mock(EnrollmentRepository.class);
  private final Clock clock =
      Clock.fixed(
          OffsetDateTime.of(2026, 11, 12, 0, 0, 0, 0, ZoneOffset.ofHours(9)).toInstant(),
          ZoneId.of("Asia/Seoul"));
  private final EnrollmentCommandService service =
      new EnrollmentCommandService(
          sessionRepository, enrollmentRepository, clock, mock(ApplicationEventPublisher.class));

  @BeforeEach
  void setUp() {
    CourseSession session =
        Course.create("JPA 기초", "개발", null).addSession(LocalDate.of(2026, 12, 1), "A동", 10);
    when(sessionRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(session));
    when(enrollmentRepository.existsBySessionIdAndEmployeeIdAndStatusIn(
            anyLong(), anyLong(), anyCollection()))
        .thenReturn(false);
  }

  private DataIntegrityViolationException violation(String constraintName) {
    return new DataIntegrityViolationException(
        "위반", new ConstraintViolationException("위반", new SQLException("x"), constraintName));
  }

  @Test
  @DisplayName("유일 인덱스 위반은 409 ALREADY_ENROLLED로 바꾼다")
  void uniqueIndexViolationBecomesConflict() {
    when(enrollmentRepository.saveAndFlush(any(Enrollment.class)))
        .thenThrow(violation("UK_ENROLLMENT_SESSION_EMPLOYEE_ACTIVE"));

    assertThatThrownBy(() -> service.enroll(7L, 1001L))
        .isInstanceOf(ConflictException.class)
        .extracting("code")
        .isEqualTo(EnrollmentErrorCode.ALREADY_ENROLLED);
  }

  @Test
  @DisplayName("다른 제약 위반은 중복으로 바꾸지 않고 그대로 던진다")
  void otherViolationPropagates() {
    DataIntegrityViolationException other = violation("ck_course_session_confirmed_count");
    when(enrollmentRepository.saveAndFlush(any(Enrollment.class))).thenThrow(other);

    assertThatThrownBy(() -> service.enroll(7L, 1001L)).isSameAs(other);
  }

  /** 한국어 로케일 DB: Hibernate가 제약 이름을 못 뽑아 getConstraintName()이 null이다 */
  private DataIntegrityViolationException violationWithoutName(String sqlMessage) {
    return new DataIntegrityViolationException(
        "위반", new ConstraintViolationException("위반", new SQLException(sqlMessage), null));
  }

  @Test
  @DisplayName("제약 이름이 null이어도 원인 메시지에 유일 인덱스 이름이 있으면 409 ALREADY_ENROLLED")
  void uniqueIndexNameInMessageBecomesConflict() {
    when(enrollmentRepository.saveAndFlush(any(Enrollment.class)))
        .thenThrow(
            violationWithoutName(
                "오류: 중복된 키 값이 \"uk_enrollment_session_employee_active\" 고유 인덱스를 위반함"));

    assertThatThrownBy(() -> service.enroll(7L, 1001L))
        .isInstanceOf(ConflictException.class)
        .extracting("code")
        .isEqualTo(EnrollmentErrorCode.ALREADY_ENROLLED);
  }

  @Test
  @DisplayName("제약 이름이 null이고 메시지에도 인덱스 이름이 없으면 원래 예외를 그대로 던진다")
  void unnamedOtherViolationPropagates() {
    DataIntegrityViolationException other =
        violationWithoutName("오류: \"ck_course_session_confirmed_count\" 제약 조건 위반");
    when(enrollmentRepository.saveAndFlush(any(Enrollment.class))).thenThrow(other);

    assertThatThrownBy(() -> service.enroll(7L, 1001L)).isSameAs(other);
  }
}
