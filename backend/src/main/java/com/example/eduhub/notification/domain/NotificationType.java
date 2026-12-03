package com.example.eduhub.notification.domain;

/** 알림 종류 (FR-09). V4 마이그레이션의 CHECK 제약과 같다 */
public enum NotificationType {
  /** 신청 즉시 확정 */
  ENROLLMENT_CONFIRMED("수강 신청이 확정되었습니다"),
  /** 대기에서 확정으로 승급 (FR-06) */
  WAITING_PROMOTED("대기 중이던 수강 신청이 확정되었습니다");

  private final String message;

  NotificationType(String message) {
    this.message = message;
  }

  /** 사용자에게 보여 줄 기본 문구. 개인정보를 넣지 않는다 */
  public String message() {
    return message;
  }
}
