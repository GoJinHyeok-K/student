package com.example.eduhub.enrollment.domain;

import com.example.eduhub.course.domain.CourseSession;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.Objects;

/**
 * 수강 신청 (FR-04). {@link #confirm}으로만 만든다.
 *
 * <p>setter를 두지 않는다. 상태는 {@link #complete} 같은 메서드로만 바꾼다. employeeId에는 아직 FK가 없다 (V3 주석).
 */
@Entity
@Table(name = "enrollment")
public class Enrollment {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  // NFR-02: N:1은 지연 로딩
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "session_id", nullable = false)
  private CourseSession session;

  @Column(name = "employee_id", nullable = false)
  private Long employeeId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private EnrollmentStatus status;

  @Column(name = "enrolled_at", nullable = false)
  private OffsetDateTime enrolledAt;

  protected Enrollment() {}

  private Enrollment(
      CourseSession session, Long employeeId, EnrollmentStatus status, OffsetDateTime enrolledAt) {
    this.session = Objects.requireNonNull(session, "session");
    this.employeeId = Objects.requireNonNull(employeeId, "employeeId");
    this.status = status;
    this.enrolledAt = Objects.requireNonNull(enrolledAt, "enrolledAt");
  }

  /** 자리를 확정받은(CONFIRMED) 신청을 만든다. 좌석 예약은 호출자가 먼저 한다. */
  public static Enrollment confirm(CourseSession session, Long employeeId, OffsetDateTime now) {
    return new Enrollment(session, employeeId, EnrollmentStatus.CONFIRMED, now);
  }

  /** 정원이 차서 기다리는(WAITING) 신청을 만든다 (FR-05). 대기 상한 검사는 호출자가 회차 락 안에서 한다. */
  public static Enrollment waiting(CourseSession session, Long employeeId, OffsetDateTime now) {
    return new Enrollment(session, employeeId, EnrollmentStatus.WAITING, now);
  }

  /** 진행 중인 신청(확정·대기)인지. 취소할 수 있는 상태다 */
  public boolean isActive() {
    return status == EnrollmentStatus.CONFIRMED || status == EnrollmentStatus.WAITING;
  }

  /** 신청을 취소한다 (FR-06). 좌석 반납·대기자 승급은 호출자(EnrollmentCommandService)가 회차 락 안에서 한다 */
  public void cancel() {
    if (!isActive()) {
      throw new IllegalStateException("진행 중인 신청만 취소할 수 있습니다: status=" + status);
    }
    this.status = EnrollmentStatus.CANCELLED;
  }

  /** 대기자를 확정으로 올린다 (FR-06 자동 승급). 취소된 좌석을 그대로 이어받는다 */
  public void promote() {
    if (status != EnrollmentStatus.WAITING) {
      throw new IllegalStateException("대기 중인 신청만 확정할 수 있습니다: status=" + status);
    }
    this.status = EnrollmentStatus.CONFIRMED;
  }

  /** 수료 처리 (FR-08). 확정(CONFIRMED)만 수료할 수 있다. 시작일 검사는 호출자(RosterService)가 한다 */
  public void complete() {
    if (status != EnrollmentStatus.CONFIRMED) {
      throw new IllegalStateException("확정된 신청만 수료 처리할 수 있습니다: status=" + status);
    }
    this.status = EnrollmentStatus.COMPLETED;
  }

  public Long getId() {
    return id;
  }

  /** 지연 로딩되므로 트랜잭션 안에서만 읽는다 (NFR-02). */
  public CourseSession getSession() {
    return session;
  }

  public Long getEmployeeId() {
    return employeeId;
  }

  public EnrollmentStatus getStatus() {
    return status;
  }

  public OffsetDateTime getEnrolledAt() {
    return enrolledAt;
  }
}
