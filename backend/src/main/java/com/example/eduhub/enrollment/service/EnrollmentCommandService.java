package com.example.eduhub.enrollment.service;

import com.example.eduhub.common.exception.ConflictException;
import com.example.eduhub.common.exception.NotFoundException;
import com.example.eduhub.course.domain.CourseSession;
import com.example.eduhub.course.domain.CourseSessionErrorCode;
import com.example.eduhub.course.domain.CourseSessionStatus;
import com.example.eduhub.course.repository.CourseSessionRepository;
import com.example.eduhub.enrollment.domain.Enrollment;
import com.example.eduhub.enrollment.domain.EnrollmentErrorCode;
import com.example.eduhub.enrollment.domain.EnrollmentStatus;
import com.example.eduhub.enrollment.dto.EnrollmentResponse;
import com.example.eduhub.enrollment.repository.EnrollmentRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 수강 신청 (FR-04, NFR-01).
 *
 * <p>트랜잭션 경계는 {@link #enroll} 하나다. 회차 행 락을 첫 쿼리로 잡아 커밋·롤백까지 유지한다. 락 구간에 외부 호출·알림을 넣지 않는다 (FR-09는 커밋
 * 후 이벤트로 분리한다).
 */
@Service
@Transactional
public class EnrollmentCommandService {

  /** 진행 중인 신청 상태. 부분 유일 인덱스 조건과 같다 */
  private static final List<EnrollmentStatus> ACTIVE_STATUSES =
      List.of(EnrollmentStatus.CONFIRMED, EnrollmentStatus.WAITING);

  private final CourseSessionRepository courseSessionRepository;
  private final EnrollmentRepository enrollmentRepository;
  private final Clock clock;

  public EnrollmentCommandService(
      CourseSessionRepository courseSessionRepository,
      EnrollmentRepository enrollmentRepository,
      Clock clock) {
    this.courseSessionRepository = courseSessionRepository;
    this.enrollmentRepository = enrollmentRepository;
    this.clock = clock;
  }

  /**
   * 회차에 신청한다. 검사 순서: 404, 종료, 신청 기한, 중복, 정원.
   *
   * <p>락 조회가 트랜잭션의 첫 쿼리여야 최신 확정 인원을 읽는다 (NFR-01).
   */
  public EnrollmentResponse enroll(Long sessionId, Long employeeId) {
    // NFR-01: 트랜잭션의 첫 쿼리로 회차 행을 잠근다
    CourseSession session =
        courseSessionRepository
            .findByIdForUpdate(sessionId)
            .orElseThrow(() -> new NotFoundException("회차를 찾을 수 없습니다: id=" + sessionId));

    if (session.getStatus() == CourseSessionStatus.CLOSED) {
      throw new ConflictException(
          CourseSessionErrorCode.SESSION_CLOSED, "종료된 회차에는 신청할 수 없습니다: id=" + sessionId);
    }
    if (!session.isEnrollableOn(LocalDate.now(clock))) {
      throw new ConflictException(
          EnrollmentErrorCode.ENROLLMENT_CLOSED, "신청 기간이 지났습니다: 시작일=" + session.getStartDate());
    }
    if (enrollmentRepository.existsBySessionIdAndEmployeeIdAndStatusIn(
        sessionId, employeeId, ACTIVE_STATUSES)) {
      throw alreadyEnrolled(sessionId);
    }

    session.reserveSeat(); // FR-05: 정원이 차면 여기서 WAITING으로 저장한다

    Enrollment enrollment;
    try {
      enrollment =
          enrollmentRepository.saveAndFlush(
              Enrollment.confirm(session, employeeId, OffsetDateTime.now(clock)));
    } catch (DataIntegrityViolationException e) {
      // 락이 같은 회차 요청을 줄 세우므로 정상 흐름에서는 중복 검사에서 걸린다. 유일 인덱스는 안전망
      throw alreadyEnrolled(sessionId);
    }
    return EnrollmentResponse.from(enrollment);
  }

  private static ConflictException alreadyEnrolled(Long sessionId) {
    return new ConflictException(
        EnrollmentErrorCode.ALREADY_ENROLLED, "이미 신청한 회차입니다: sessionId=" + sessionId);
  }
}
