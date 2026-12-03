package com.example.eduhub.enrollment.service;

import com.example.eduhub.common.exception.ConflictException;
import com.example.eduhub.common.exception.NotFoundException;
import com.example.eduhub.course.domain.CourseSession;
import com.example.eduhub.course.domain.CourseSessionErrorCode;
import com.example.eduhub.course.domain.CourseSessionStatus;
import com.example.eduhub.course.repository.CourseSessionRepository;
import com.example.eduhub.enrollment.domain.Enrollment;
import com.example.eduhub.enrollment.domain.EnrollmentConfirmedEvent;
import com.example.eduhub.enrollment.domain.EnrollmentConfirmedEvent.Reason;
import com.example.eduhub.enrollment.domain.EnrollmentErrorCode;
import com.example.eduhub.enrollment.domain.EnrollmentStatus;
import com.example.eduhub.enrollment.dto.EnrollmentResponse;
import com.example.eduhub.enrollment.repository.EnrollmentRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 수강 신청·대기·취소 (FR-04~06, NFR-01).
 *
 * <p>트랜잭션 경계는 {@link #enroll}, {@link #cancel} 각각이다. 회차 행 락을 첫 쿼리로 잡아 커밋·롤백까지 유지한다. 락 구간에 외부 호출·알림을
 * 넣지 않는다. 확정 알림(FR-09)은 {@link EnrollmentConfirmedEvent}만 발행하고, notification 패키지가 커밋 후에 기록한다
 * (D-19).
 */
@Service
@Transactional
public class EnrollmentCommandService {

  /** 진행 중인 신청 상태. 부분 유일 인덱스 조건과 같다 */
  private static final List<EnrollmentStatus> ACTIVE_STATUSES =
      List.of(EnrollmentStatus.CONFIRMED, EnrollmentStatus.WAITING);

  /** V2 마이그레이션의 부분 유일 인덱스 이름 */
  private static final String ACTIVE_UNIQUE_INDEX = "uk_enrollment_session_employee_active";

  private final CourseSessionRepository courseSessionRepository;
  private final EnrollmentRepository enrollmentRepository;
  private final Clock clock;
  private final ApplicationEventPublisher eventPublisher;

  public EnrollmentCommandService(
      CourseSessionRepository courseSessionRepository,
      EnrollmentRepository enrollmentRepository,
      Clock clock,
      ApplicationEventPublisher eventPublisher) {
    this.courseSessionRepository = courseSessionRepository;
    this.enrollmentRepository = enrollmentRepository;
    this.clock = clock;
    this.eventPublisher = eventPublisher;
  }

  /**
   * 회차에 신청한다. 검사 순서: 404, 종료, 신청 기한, 중복, 정원·대기 상한.
   *
   * <p>자리가 있으면 확정(CONFIRMED), 없으면 대기 상한(정원의 50%, D-02·D-18) 안에서 대기(WAITING). 대기도 차면 409
   * SESSION_FULL.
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

    OffsetDateTime now = OffsetDateTime.now(clock);
    Enrollment candidate;
    Integer waitingNo = null;
    if (session.getRemainingSeats() > 0) {
      session.reserveSeat();
      candidate = Enrollment.confirm(session, employeeId, now);
    } else {
      // FR-05: 회차 락 안에서 세므로 동시에 와도 대기 상한을 넘지 않는다
      long waiting =
          enrollmentRepository.countBySessionIdAndStatus(sessionId, EnrollmentStatus.WAITING);
      if (waiting >= session.getWaitlistLimit()) {
        throw new ConflictException(
            CourseSessionErrorCode.SESSION_FULL,
            "정원과 대기 인원(" + session.getWaitlistLimit() + "명)이 모두 찼습니다: sessionId=" + sessionId);
      }
      candidate = Enrollment.waiting(session, employeeId, now);
      waitingNo = (int) waiting + 1;
    }

    Enrollment enrollment;
    try {
      enrollment = enrollmentRepository.saveAndFlush(candidate);
    } catch (DataIntegrityViolationException e) {
      // 락이 같은 회차 요청을 줄 세우므로 정상 흐름에서는 중복 검사에서 걸린다. 유일 인덱스는 안전망.
      // 다른 제약(CHECK, FK) 위반은 중복으로 바꾸지 않고 그대로 던진다
      if (isActiveEnrollmentViolation(e)) {
        throw alreadyEnrolled(sessionId);
      }
      throw e;
    }
    // FR-09: 확정일 때만 알린다(대기 등록은 알리지 않는다). 처리는 커밋 후 (D-19)
    if (enrollment.getStatus() == EnrollmentStatus.CONFIRMED) {
      eventPublisher.publishEvent(
          EnrollmentConfirmedEvent.of(enrollment, sessionId, Reason.APPLIED));
    }
    return EnrollmentResponse.from(enrollment, waitingNo);
  }

  /**
   * 본인 신청을 취소한다 (FR-06, D-01). 남의 신청이나 없는 신청은 404(존재를 숨김, D-15).
   *
   * <p>확정을 취소하면 대기 1순위를 확정으로 올리고, 대기자가 없으면 좌석을 돌려준다. 회차 시작일 전날까지만 취소할 수 있다(409 CANCEL_CLOSED). 이미
   * 취소·수료한 신청은 409 NOT_CANCELLABLE. 신청과 같은 순서로 회차 행 락을 먼저 잡는다 (NFR-01).
   */
  public void cancel(Long enrollmentId, Long employeeId) {
    Long sessionId =
        enrollmentRepository
            .findSessionIdOfOwnEnrollment(enrollmentId, employeeId)
            .orElseThrow(() -> new NotFoundException("신청을 찾을 수 없습니다: id=" + enrollmentId));
    CourseSession session =
        courseSessionRepository
            .findByIdForUpdate(sessionId)
            .orElseThrow(() -> new NotFoundException("회차를 찾을 수 없습니다: id=" + sessionId));
    Enrollment enrollment =
        enrollmentRepository
            .findById(enrollmentId)
            .orElseThrow(() -> new NotFoundException("신청을 찾을 수 없습니다: id=" + enrollmentId));

    if (!enrollment.isActive()) {
      throw new ConflictException(
          EnrollmentErrorCode.NOT_CANCELLABLE, "이미 취소했거나 수료한 신청입니다: id=" + enrollmentId);
    }
    if (!session.isEnrollableOn(LocalDate.now(clock))) {
      throw new ConflictException(
          EnrollmentErrorCode.CANCEL_CLOSED,
          "회차 시작일(" + session.getStartDate() + ") 전날까지만 취소할 수 있습니다");
    }

    boolean wasConfirmed = enrollment.getStatus() == EnrollmentStatus.CONFIRMED;
    enrollment.cancel();
    if (wasConfirmed) {
      enrollmentRepository
          .findFirstBySessionIdAndStatusOrderByEnrolledAtAscIdAsc(
              sessionId, EnrollmentStatus.WAITING)
          .ifPresentOrElse(
              promoted -> {
                promoted.promote();
                // FR-09: 승급한 대기자에게 알린다. 처리는 커밋 후 (D-19)
                eventPublisher.publishEvent(
                    EnrollmentConfirmedEvent.of(promoted, sessionId, Reason.PROMOTED));
              },
              session::releaseSeat);
    }
    enrollmentRepository.flush();
  }

  /**
   * 원인 체인이 부분 유일 인덱스 위반인지 본다. Hibernate는 DB 메시지가 한국어면 제약 이름을 못 뽑아 getConstraintName()이 null이므로(로케일
   * 의존), 원인 메시지에 인덱스 이름이 있는지도 본다.
   */
  private static boolean isActiveEnrollmentViolation(Throwable e) {
    for (Throwable t = e; t != null; t = t.getCause()) {
      if (t instanceof ConstraintViolationException cve
          && ACTIVE_UNIQUE_INDEX.equalsIgnoreCase(cve.getConstraintName())) {
        return true;
      }
      String message = t.getMessage();
      if (message != null && message.toLowerCase(Locale.ROOT).contains(ACTIVE_UNIQUE_INDEX)) {
        return true;
      }
      if (t.getCause() == t) {
        break;
      }
    }
    return false;
  }

  private static ConflictException alreadyEnrolled(Long sessionId) {
    return new ConflictException(
        EnrollmentErrorCode.ALREADY_ENROLLED, "이미 신청한 회차입니다: sessionId=" + sessionId);
  }
}
