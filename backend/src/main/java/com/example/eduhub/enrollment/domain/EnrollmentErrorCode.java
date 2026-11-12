package com.example.eduhub.enrollment.domain;

/** 수강 신청 규칙 위반 409 응답의 code 값 (FR-04). 회차 규칙의 code는 CourseSessionErrorCode에 있다. */
public final class EnrollmentErrorCode {

  public static final String ENROLLMENT_CLOSED = "ENROLLMENT_CLOSED";
  public static final String ALREADY_ENROLLED = "ALREADY_ENROLLED";

  private EnrollmentErrorCode() {}
}
