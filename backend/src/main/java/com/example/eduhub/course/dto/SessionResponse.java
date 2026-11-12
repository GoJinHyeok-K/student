package com.example.eduhub.course.dto;

import com.example.eduhub.course.domain.CourseSession;
import com.example.eduhub.course.domain.CourseSessionStatus;
import java.time.LocalDate;

/**
 * 과정 상세의 회차 (FR-02).
 *
 * @param remainingSeats 남은 자리. 정원 - 확정 인원 (D-07)
 */
public record SessionResponse(
    Long id,
    LocalDate startDate,
    String place,
    int capacity,
    int remainingSeats,
    CourseSessionStatus status) {

  public static SessionResponse from(CourseSession session) {
    return new SessionResponse(
        session.getId(),
        session.getStartDate(),
        session.getPlace(),
        session.getCapacity(),
        session.getRemainingSeats(),
        session.getStatus());
  }
}
