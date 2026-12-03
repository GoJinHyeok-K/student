package com.example.eduhub.enrollment.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.eduhub.course.domain.Course;
import com.example.eduhub.course.domain.CourseSession;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EnrollmentTest {

  @Test
  @DisplayName("confirm: 확정 상태, 신청자, 시각, 회차를 채운다")
  void confirmFillsFields() {
    CourseSession session =
        Course.create("JPA 기초", "개발", null).addSession(LocalDate.of(2026, 12, 1), "A동", 10);
    OffsetDateTime now = OffsetDateTime.of(2026, 11, 12, 0, 0, 0, 0, ZoneOffset.ofHours(9));

    Enrollment enrollment = Enrollment.confirm(session, 1001L, now);

    assertThat(enrollment.getStatus()).isEqualTo(EnrollmentStatus.CONFIRMED);
    assertThat(enrollment.getEmployeeId()).isEqualTo(1001L);
    assertThat(enrollment.getEnrolledAt()).isEqualTo(now);
    assertThat(enrollment.getSession()).isSameAs(session);
  }
}
