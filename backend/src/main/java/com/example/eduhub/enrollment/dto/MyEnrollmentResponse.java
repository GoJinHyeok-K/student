package com.example.eduhub.enrollment.dto;

import com.example.eduhub.enrollment.domain.EnrollmentStatus;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/** 내 신청 내역 한 줄 (FR-07). waitingNo는 대기(WAITING)일 때만 있고, 저장하지 않고 조회 때 계산한다. */
public record MyEnrollmentResponse(
    Long enrollmentId,
    Long sessionId,
    Long courseId,
    String courseTitle,
    LocalDate startDate,
    String place,
    EnrollmentStatus status,
    Integer waitingNo,
    OffsetDateTime enrolledAt) {

  /** JPQL 생성자 표현식용. 대기 순번(rank)은 쿼리에서 함께 세고, 대기가 아니면 null로 둔다 */
  public MyEnrollmentResponse(
      Long enrollmentId,
      Long sessionId,
      Long courseId,
      String courseTitle,
      LocalDate startDate,
      String place,
      EnrollmentStatus status,
      Long waitingRank,
      OffsetDateTime enrolledAt) {
    this(
        enrollmentId,
        sessionId,
        courseId,
        courseTitle,
        startDate,
        place,
        status,
        status == EnrollmentStatus.WAITING && waitingRank != null ? waitingRank.intValue() : null,
        enrolledAt);
  }
}
