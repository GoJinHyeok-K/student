package com.example.eduhub.notification.service;

import com.example.eduhub.enrollment.domain.EnrollmentConfirmedEvent;
import com.example.eduhub.notification.domain.Notification;
import com.example.eduhub.notification.domain.NotificationType;
import com.example.eduhub.notification.repository.NotificationRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 신청 확정 이벤트를 받아 알림을 기록한다 (FR-09, D-19).
 *
 * <p>AFTER_COMMIT: 신청 트랜잭션이 커밋된 뒤에만 실행하므로 롤백된 신청에는 알림이 남지 않고, 회차 락 구간도 늘리지 않는다. 커밋 후에는 원래 트랜잭션에 쓸 수
 * 없으므로 REQUIRES_NEW로 새 트랜잭션에서 저장한다. 여기서 난 예외는 스프링이 로그만 남기고 신청 쪽으로 전파하지 않는다(신청은 이미 커밋됨).
 */
@Service
public class NotificationListener {

  private static final Logger log = LoggerFactory.getLogger(NotificationListener.class);

  private final NotificationRepository notificationRepository;
  private final Clock clock;

  public NotificationListener(NotificationRepository notificationRepository, Clock clock) {
    this.notificationRepository = notificationRepository;
    this.clock = clock;
  }

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void on(EnrollmentConfirmedEvent event) {
    NotificationType type =
        switch (event.reason()) {
          case APPLIED -> NotificationType.ENROLLMENT_CONFIRMED;
          case PROMOTED -> NotificationType.WAITING_PROMOTED;
        };
    Notification notification =
        notificationRepository.save(
            Notification.of(
                event.employeeId(), event.enrollmentId(), type, OffsetDateTime.now(clock)));
    // 개인정보(이름·연락처)는 로그에 남기지 않고 id만 남긴다
    log.info(
        "알림 기록: notificationId={}, type={}, enrollmentId={}, employeeId={}, sessionId={}",
        notification.getId(),
        type,
        event.enrollmentId(),
        event.employeeId(),
        event.sessionId());
  }
}
