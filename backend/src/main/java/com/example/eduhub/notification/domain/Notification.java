package com.example.eduhub.notification.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.Objects;

/**
 * 사원에게 남기는 알림 기록 (FR-09). {@link #of}로만 만들고 만든 뒤에는 바꾸지 않는다.
 *
 * <p>employeeId에는 FK가 없다 (V4 주석).
 */
@Entity
@Table(name = "notification")
public class Notification {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "employee_id", nullable = false)
  private Long employeeId;

  /** 알림의 원인이 된 신청. 연관관계 대신 id만 둔다(notification은 enrollment 엔티티를 몰라도 된다) */
  @Column(name = "enrollment_id", nullable = false)
  private Long enrollmentId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private NotificationType type;

  @Column(nullable = false, length = 200)
  private String message;

  @Column(name = "created_at", nullable = false)
  private OffsetDateTime createdAt;

  protected Notification() {}

  private Notification(
      Long employeeId, Long enrollmentId, NotificationType type, OffsetDateTime createdAt) {
    this.employeeId = Objects.requireNonNull(employeeId, "employeeId");
    this.enrollmentId = Objects.requireNonNull(enrollmentId, "enrollmentId");
    this.type = Objects.requireNonNull(type, "type");
    this.message = type.message();
    this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
  }

  /** 종류의 기본 문구로 알림을 만든다 */
  public static Notification of(
      Long employeeId, Long enrollmentId, NotificationType type, OffsetDateTime now) {
    return new Notification(employeeId, enrollmentId, type, now);
  }

  public Long getId() {
    return id;
  }

  public Long getEmployeeId() {
    return employeeId;
  }

  public Long getEnrollmentId() {
    return enrollmentId;
  }

  public NotificationType getType() {
    return type;
  }

  public String getMessage() {
    return message;
  }

  public OffsetDateTime getCreatedAt() {
    return createdAt;
  }
}
