package com.example.eduhub.enrollment.domain;

/** 수강 신청 규칙 위반 409 응답의 code 값 (FR-04). 회차 규칙의 code는 CourseSessionErrorCode에 있다. */
public final class EnrollmentErrorCode {

  public static final String ENROLLMENT_CLOSED = "ENROLLMENT_CLOSED";
  public static final String ALREADY_ENROLLED = "ALREADY_ENROLLED";

  /** 취소 기한(시작일 전날)이 지났다 (FR-06, D-01) */
  public static final String CANCEL_CLOSED = "CANCEL_CLOSED";

  /** 이미 취소했거나 수료한 신청은 취소할 수 없다 (FR-06) */
  public static final String NOT_CANCELLABLE = "NOT_CANCELLABLE";

  /** 회차 시작일 전에는 수료 처리할 수 없다 (FR-08, D-16) */
  public static final String SESSION_NOT_STARTED = "SESSION_NOT_STARTED";

  private EnrollmentErrorCode() {}
}
