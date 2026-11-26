package com.example.eduhub.enrollment.dto;

import com.example.eduhub.enrollment.domain.Enrollment;
import com.example.eduhub.enrollment.domain.EnrollmentStatus;
import java.time.OffsetDateTime;

/** 수강 신청 결과 (FR-04, FR-05). waitingNo는 대기(WAITING)일 때만 있다. */
public record EnrollmentResponse(
    Long id,
    Long sessionId,
    Long courseId,
    Long employeeId,
    EnrollmentStatus status,
    Integer waitingNo,
    OffsetDateTime enrolledAt) {

  /** session.course를 지연 로딩하므로 서비스 트랜잭션 안에서 부른다. */
  public static EnrollmentResponse from(Enrollment enrollment, Integer waitingNo) {
    return new EnrollmentResponse(
        enrollment.getId(),
        enrollment.getSession().getId(),
        enrollment.getSession().getCourse().getId(),
        enrollment.getEmployeeId(),
        enrollment.getStatus(),
        enrollment.getStatus() == EnrollmentStatus.WAITING ? waitingNo : null,
        enrollment.getEnrolledAt());
  }
}
