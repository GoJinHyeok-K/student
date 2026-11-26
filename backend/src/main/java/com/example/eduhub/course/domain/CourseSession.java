package com.example.eduhub.course.domain;

import com.example.eduhub.common.exception.ConflictException;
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
import java.time.LocalDate;
import java.util.Objects;

/**
 * 교육과정의 회차 (FR-02, FR-03). {@link Course#addSession}으로만 만든다.
 *
 * <p>setter를 두지 않는다. 상태는 {@link #close()}로, 확정 인원은 {@link #reserveSeat()}로만 바꾼다.
 */
@Entity
@Table(name = "course_session")
// NFR-01: 수정·종료가 confirmed_count를 덮어쓰지 않게 바뀐 컬럼만 UPDATE
@org.hibernate.annotations.DynamicUpdate
public class CourseSession {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  // NFR-02: N:1은 지연 로딩
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "course_id", nullable = false)
  private Course course;

  @Column(name = "start_date", nullable = false)
  private LocalDate startDate;

  @Column(nullable = false, length = 100)
  private String place;

  @Column(nullable = false)
  private int capacity;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private CourseSessionStatus status;

  @Column(name = "confirmed_count", nullable = false)
  private int confirmedCount;

  protected CourseSession() {}

  CourseSession(Course course, LocalDate startDate, String place, int capacity) {
    this.course = Objects.requireNonNull(course, "course");
    apply(startDate, place, capacity);
    this.status = CourseSessionStatus.OPEN;
  }

  /**
   * 시작일·장소·정원을 바꾼다 (FR-03). 종료된 회차는 바꿀 수 없다 (D-10).
   *
   * <p>확정 인원(FR-04)보다 정원을 줄일 수 없다. 최신 확정 인원으로 검사하려면 회차 행 락({@code
   * CourseSessionRepository.findByIdForUpdate})을 잡은 트랜잭션에서 부른다 (NFR-01).
   */
  public void update(LocalDate startDate, String place, int capacity) {
    if (status == CourseSessionStatus.CLOSED) {
      throw new ConflictException("종료된 회차는 바꿀 수 없습니다: id=" + id);
    }
    if (capacity < confirmedCount) {
      throw new ConflictException("정원을 확정 인원(" + confirmedCount + "명)보다 줄일 수 없습니다: id=" + id);
    }
    apply(startDate, place, capacity);
  }

  /**
   * 좌석 하나를 예약한다 (FR-04). 종료된 회차면 {@code SESSION_CLOSED}, 정원이 찼으면 {@code SESSION_FULL} 409.
   *
   * <p>회차 행 락({@code CourseSessionRepository.findByIdForUpdate})을 잡은 트랜잭션에서만 부른다 (NFR-01).
   */
  public void reserveSeat() {
    if (status == CourseSessionStatus.CLOSED) {
      throw new ConflictException(
          CourseSessionErrorCode.SESSION_CLOSED, "종료된 회차에는 신청할 수 없습니다: id=" + id);
    }
    if (confirmedCount >= capacity) {
      throw new ConflictException(CourseSessionErrorCode.SESSION_FULL, "정원이 찼습니다: sessionId=" + id);
    }
    confirmedCount++;
  }

  /**
   * 확정 취소로 좌석 하나를 돌려준다 (FR-06). 대기자가 있으면 좌석을 돌려주지 않고 대기자를 확정한다.
   *
   * <p>회차 행 락을 잡은 트랜잭션에서만 부른다 (NFR-01).
   */
  public void releaseSeat() {
    if (confirmedCount <= 0) {
      throw new IllegalStateException("확정 인원이 0인 회차의 좌석을 돌려줄 수 없습니다: id=" + id);
    }
    confirmedCount--;
  }

  /** 대기 인원 상한 = 정원의 50%, 소수점 올림 (D-02, D-18). 정원 1명이면 대기 1명 */
  public int getWaitlistLimit() {
    return (capacity + 1) / 2;
  }

  /** 시작일 전날까지만 신청할 수 있다 (D-13). */
  public boolean isEnrollableOn(LocalDate today) {
    return today.isBefore(startDate);
  }

  /** 회차를 종료한다 (FR-03). 이미 종료됐으면 아무것도 하지 않는다. */
  public void close() {
    this.status = CourseSessionStatus.CLOSED;
  }

  private void apply(LocalDate startDate, String place, int capacity) {
    if (capacity <= 0) {
      throw new IllegalArgumentException("정원은 1명 이상이어야 한다: " + capacity);
    }
    this.startDate = Objects.requireNonNull(startDate, "startDate");
    this.place = Objects.requireNonNull(place, "place");
    this.capacity = capacity;
  }

  public Long getId() {
    return id;
  }

  public Course getCourse() {
    return course;
  }

  public LocalDate getStartDate() {
    return startDate;
  }

  public String getPlace() {
    return place;
  }

  public int getCapacity() {
    return capacity;
  }

  public CourseSessionStatus getStatus() {
    return status;
  }

  public int getConfirmedCount() {
    return confirmedCount;
  }

  /** 남은 자리 = 정원 - 확정 인원 (D-07). */
  public int getRemainingSeats() {
    return capacity - confirmedCount;
  }
}
