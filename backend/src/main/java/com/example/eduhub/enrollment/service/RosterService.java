package com.example.eduhub.enrollment.service;

import com.example.eduhub.common.exception.ConflictException;
import com.example.eduhub.common.exception.NotFoundException;
import com.example.eduhub.course.domain.CourseSession;
import com.example.eduhub.course.repository.CourseSessionRepository;
import com.example.eduhub.enrollment.domain.Enrollment;
import com.example.eduhub.enrollment.domain.EnrollmentErrorCode;
import com.example.eduhub.enrollment.domain.EnrollmentStatus;
import com.example.eduhub.enrollment.dto.CompletionResult;
import com.example.eduhub.enrollment.dto.CompletionResult.Failure;
import com.example.eduhub.enrollment.dto.RosterEntry;
import com.example.eduhub.enrollment.dto.RosterResponse;
import com.example.eduhub.enrollment.repository.EnrollmentRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 회차 명단과 수료 처리 (FR-08, D-03, D-16). 관리자 권한은 SecurityConfig의 /api/admin/** 규칙이 검사한다. */
@Service
@Transactional
public class RosterService {

  static final String REASON_ALREADY_COMPLETED = "이미 수료 처리됨";
  static final String REASON_WAITING = "대기 중인 신청";
  static final String REASON_CANCELLED = "취소된 신청";
  static final String REASON_NOT_ENROLLED = "이 회차 신청 내역 없음";

  private static final List<EnrollmentStatus> CONFIRMED_OR_COMPLETED =
      List.of(EnrollmentStatus.CONFIRMED, EnrollmentStatus.COMPLETED);

  private final EnrollmentRepository enrollmentRepository;
  private final CourseSessionRepository courseSessionRepository;
  private final Clock clock;

  public RosterService(
      EnrollmentRepository enrollmentRepository,
      CourseSessionRepository courseSessionRepository,
      Clock clock) {
    this.enrollmentRepository = enrollmentRepository;
    this.courseSessionRepository = courseSessionRepository;
    this.clock = clock;
  }

  /** 확정자(수료 포함, 신청순)와 대기자(대기 순번 순) */
  @Transactional(readOnly = true)
  public RosterResponse roster(Long sessionId) {
    CourseSession session = findSession(sessionId);
    List<RosterEntry> confirmed =
        enrollmentRepository.findRoster(sessionId, CONFIRMED_OR_COMPLETED);
    List<RosterEntry> waiting =
        enrollmentRepository.findRoster(sessionId, List.of(EnrollmentStatus.WAITING));
    return new RosterResponse(
        session.getId(),
        session.getCourse().getId(),
        session.getCourse().getTitle(),
        session.getStartDate(),
        session.getPlace(),
        session.getCapacity(),
        confirmed,
        IntStream.range(0, waiting.size())
            .mapToObj(i -> waiting.get(i).withWaitingNo(i + 1))
            .toList());
  }

  /**
   * 확정(CONFIRMED)만 수료(COMPLETED)로 바꾼다. 나머지는 처리하지 않고 사유를 돌려준다 (D-16).
   *
   * <p>회차 시작일(서울 날짜) 전이면 아무도 처리하지 않고 409 SESSION_NOT_STARTED. 같은 id가 여러 번 오면 한 번만 처리한다.
   */
  public CompletionResult complete(Long sessionId, List<Long> employeeIds) {
    CourseSession session = findSession(sessionId);
    LocalDate today = LocalDate.now(clock);
    if (today.isBefore(session.getStartDate())) {
      throw new ConflictException(
          EnrollmentErrorCode.SESSION_NOT_STARTED,
          "회차 시작일(" + session.getStartDate() + ") 전에는 수료 처리할 수 없습니다");
    }

    Map<Long, List<Enrollment>> byEmployee = new HashMap<>();
    for (Enrollment e :
        enrollmentRepository.findBySessionIdAndEmployeeIdIn(sessionId, employeeIds)) {
      byEmployee.computeIfAbsent(e.getEmployeeId(), k -> new ArrayList<>()).add(e);
    }

    List<Long> completed = new ArrayList<>();
    List<Failure> failed = new ArrayList<>();
    for (Long employeeId : new LinkedHashSet<>(employeeIds)) {
      List<Enrollment> mine = byEmployee.getOrDefault(employeeId, List.of());
      Optional<Enrollment> confirmed =
          mine.stream().filter(e -> e.getStatus() == EnrollmentStatus.CONFIRMED).findFirst();
      if (confirmed.isPresent()) {
        confirmed.get().complete();
        completed.add(employeeId);
      } else {
        failed.add(new Failure(employeeId, reason(mine)));
      }
    }
    return new CompletionResult(completed, failed);
  }

  private static String reason(List<Enrollment> mine) {
    if (mine.stream().anyMatch(e -> e.getStatus() == EnrollmentStatus.COMPLETED)) {
      return REASON_ALREADY_COMPLETED;
    }
    if (mine.stream().anyMatch(e -> e.getStatus() == EnrollmentStatus.WAITING)) {
      return REASON_WAITING;
    }
    if (!mine.isEmpty()) {
      return REASON_CANCELLED;
    }
    return REASON_NOT_ENROLLED;
  }

  private CourseSession findSession(Long sessionId) {
    return courseSessionRepository
        .findById(sessionId)
        .orElseThrow(() -> new NotFoundException("회차를 찾을 수 없습니다: id=" + sessionId));
  }
}
