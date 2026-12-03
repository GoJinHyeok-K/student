package com.example.eduhub.course.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.eduhub.common.exception.ConflictException;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

// DB 없이 도는 엔티티 단위 테스트 (FR-04)
class CourseSessionTest {

  private static final LocalDate START = LocalDate.of(2026, 12, 1);

  private CourseSession newSession(int capacity) {
    return Course.create("JPA 기초", "개발", "설명").addSession(START, "본사", capacity);
  }

  @Test
  @DisplayName("U1: 빈 회차에 좌석을 예약하면 확정 인원이 1 늘고 남은 자리가 줄어든다")
  void reserveSeatIncreasesConfirmedCount() {
    CourseSession session = newSession(3);

    session.reserveSeat();

    assertThat(session.getConfirmedCount()).isEqualTo(1);
    assertThat(session.getRemainingSeats()).isEqualTo(2);
  }

  @Test
  @DisplayName("U2: 정원이 찬 회차에 예약하면 409 SESSION_FULL이고 인원은 그대로다")
  void reserveSeatRejectsWhenFull() {
    CourseSession session = newSession(2);
    session.reserveSeat();
    session.reserveSeat();

    assertThatThrownBy(session::reserveSeat)
        .isInstanceOf(ConflictException.class)
        .extracting("code")
        .isEqualTo(CourseSessionErrorCode.SESSION_FULL);
    assertThat(session.getConfirmedCount()).isEqualTo(2);
    assertThat(session.getRemainingSeats()).isZero();
  }

  @Test
  @DisplayName("U3: 종료된 회차에 예약하면 409 SESSION_CLOSED다")
  void reserveSeatRejectsWhenClosed() {
    CourseSession session = newSession(2);
    session.close();

    assertThatThrownBy(session::reserveSeat)
        .isInstanceOf(ConflictException.class)
        .extracting("code")
        .isEqualTo(CourseSessionErrorCode.SESSION_CLOSED);
    assertThat(session.getConfirmedCount()).isZero();
  }

  @Test
  @DisplayName("U4: 확정 인원보다 정원을 줄이면 409이고 정원은 그대로다")
  void updateRejectsCapacityBelowConfirmed() {
    CourseSession session = newSession(5);
    session.reserveSeat();
    session.reserveSeat();

    assertThatThrownBy(() -> session.update(START, "본사", 1))
        .isInstanceOf(ConflictException.class)
        .hasMessageContaining("확정 인원(2명)");
    assertThat(session.getCapacity()).isEqualTo(5);
  }

  @Test
  @DisplayName("U5: 정원을 확정 인원과 같게 줄이는 것은 성공한다")
  void updateAllowsCapacityEqualToConfirmed() {
    CourseSession session = newSession(5);
    session.reserveSeat();
    session.reserveSeat();

    session.update(START, "본사", 2);

    assertThat(session.getCapacity()).isEqualTo(2);
    assertThat(session.getConfirmedCount()).isEqualTo(2);
    assertThat(session.getRemainingSeats()).isZero();
  }

  @Test
  @DisplayName("U6: 시작일 전날까지만 신청할 수 있고 당일과 이후는 안 된다")
  void isEnrollableOnlyBeforeStartDate() {
    CourseSession session = newSession(5);

    assertThat(session.isEnrollableOn(START.minusDays(1))).isTrue();
    assertThat(session.isEnrollableOn(START)).isFalse();
    assertThat(session.isEnrollableOn(START.plusDays(1))).isFalse();
  }
}
