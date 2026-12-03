package com.example.eduhub.enrollment.domain;

/** 수강 신청 상태 (FR-04). 값은 DB CHECK 제약과 같다. */
public enum EnrollmentStatus {
  /** 확정: 자리를 받았다 */
  CONFIRMED,
  /** 대기: 정원이 차서 기다린다 (FR-05) */
  WAITING,
  /** 취소: 신청자가 취소했다 (FR-06) */
  CANCELLED,
  /** 수료: 교육을 마쳤다 */
  COMPLETED
}
