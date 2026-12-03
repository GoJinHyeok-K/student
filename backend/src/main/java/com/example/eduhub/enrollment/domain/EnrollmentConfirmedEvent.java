package com.example.eduhub.enrollment.domain;

/**
 * 신청이 확정되었다는 이벤트 (FR-09, D-19). 트랜잭션 안에서 발행하고, 받는 쪽은 커밋 후에 처리한다.
 *
 * <p>개인정보(이름·연락처)는 담지 않고 id만 담는다.
 *
 * @param reason 신청 즉시 확정(APPLIED)인지, 대기에서 승급(PROMOTED)했는지
 */
public record EnrollmentConfirmedEvent(
    Long enrollmentId, Long employeeId, Long sessionId, Reason reason) {

  /** 확정 사유 */
  public enum Reason {
    /** 신청할 때 자리가 있어 바로 확정 (FR-04) */
    APPLIED,
    /** 앞사람이 취소해 대기에서 확정으로 승급 (FR-06) */
    PROMOTED
  }

  /** 확정된 신청으로 이벤트를 만든다. id가 필요하므로 저장(flush) 후에 부른다 */
  public static EnrollmentConfirmedEvent of(Enrollment enrollment, Long sessionId, Reason reason) {
    return new EnrollmentConfirmedEvent(
        enrollment.getId(), enrollment.getEmployeeId(), sessionId, reason);
  }
}
