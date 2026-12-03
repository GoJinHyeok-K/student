package com.example.eduhub.enrollment.dto;

import com.example.eduhub.enrollment.domain.EnrollmentStatus;

/** 회차 명단 한 줄 (FR-08). 관리자가 알아볼 수 있게 사번·이름을 함께 준다. waitingNo는 대기자에게만. */
public record RosterEntry(
    Long enrollmentId,
    Long employeeId,
    String employeeNo,
    String name,
    String department,
    EnrollmentStatus status,
    Integer waitingNo) {

  /** JPQL 생성자 표현식용 */
  public RosterEntry(
      Long enrollmentId,
      Long employeeId,
      String employeeNo,
      String name,
      String department,
      EnrollmentStatus status) {
    this(enrollmentId, employeeId, employeeNo, name, department, status, null);
  }

  public RosterEntry withWaitingNo(int waitingNo) {
    return new RosterEntry(
        enrollmentId, employeeId, employeeNo, name, department, status, waitingNo);
  }
}
