package com.example.eduhub.notification.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.eduhub.course.domain.Course;
import com.example.eduhub.course.repository.CourseRepository;
import com.example.eduhub.enrollment.domain.EnrollmentConfirmedEvent;
import com.example.eduhub.enrollment.domain.EnrollmentConfirmedEvent.Reason;
import com.example.eduhub.enrollment.domain.EnrollmentStatus;
import com.example.eduhub.enrollment.dto.EnrollmentResponse;
import com.example.eduhub.enrollment.service.EnrollmentCommandService;
import com.example.eduhub.notification.domain.Notification;
import com.example.eduhub.notification.domain.NotificationType;
import com.example.eduhub.notification.repository.NotificationRepository;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 신청 확정 알림 기록 (FR-09, D-19). AFTER_COMMIT 리스너는 실제 커밋이 있어야 돌므로 클래스에 @Transactional을 쓰지 않고, 데이터는 커밋해서
 * 준비한 뒤 @AfterEach에서 직접 지운다 (D-12와 같은 방식).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("test")
// EnrollmentConcurrencyTest와 설정을 같게 두어 테스트 컨텍스트(커넥션 풀)를 함께 쓴다
@TestPropertySource(properties = "spring.datasource.hikari.maximum-pool-size=20")
class NotificationListenerTest {

  private static final Long KIM = 9101L;
  private static final Long LEE = 9102L;

  @Autowired private EnrollmentCommandService enrollmentCommandService;
  @Autowired private CourseRepository courseRepository;
  @Autowired private NotificationRepository notificationRepository;
  @Autowired private ApplicationEventPublisher eventPublisher;
  @Autowired private TransactionTemplate transactionTemplate;
  @Autowired private JdbcTemplate jdbcTemplate;

  private Long courseId;
  private Long sessionId;

  @AfterEach
  void cleanUp() {
    if (courseId == null) {
      return;
    }
    jdbcTemplate.update(
        "delete from notification where enrollment_id in (select e.id from enrollment e"
            + " join course_session s on s.id = e.session_id where s.course_id = ?)",
        courseId);
    jdbcTemplate.update(
        "delete from enrollment where session_id in"
            + " (select id from course_session where course_id = ?)",
        courseId);
    jdbcTemplate.update("delete from course_session where course_id = ?", courseId);
    jdbcTemplate.update("delete from course where id = ?", courseId);
  }

  private void prepareSession(int capacity) {
    LocalDate startDate = LocalDate.now(ZoneId.of("Asia/Seoul")).plusYears(1);
    transactionTemplate.executeWithoutResult(
        status -> {
          Course course =
              Course.create("NOTIFICATION-TEST-" + UUID.randomUUID(), "TEST", "알림 테스트용");
          course.addSession(startDate, "테스트 장소", capacity);
          courseRepository.saveAndFlush(course);
          courseId = course.getId();
          sessionId = course.getSessions().get(0).getId();
        });
  }

  private List<Notification> notificationsOf(Long enrollmentId) {
    return notificationRepository.findByEnrollmentIdOrderByIdAsc(enrollmentId);
  }

  @Test
  @DisplayName("신청이 확정되어 커밋되면 알림이 정확히 1건 저장된다")
  void confirmedEnrollmentSavesOneNotification() {
    prepareSession(10);

    EnrollmentResponse response = enrollmentCommandService.enroll(sessionId, KIM);

    assertThat(response.status()).isEqualTo(EnrollmentStatus.CONFIRMED);
    List<Notification> notifications = notificationsOf(response.id());
    assertThat(notifications).hasSize(1);
    Notification notification = notifications.get(0);
    assertThat(notification.getEmployeeId()).isEqualTo(KIM);
    assertThat(notification.getType()).isEqualTo(NotificationType.ENROLLMENT_CONFIRMED);
    assertThat(notification.getMessage()).isEqualTo("수강 신청이 확정되었습니다");
    assertThat(notification.getCreatedAt()).isNotNull();
  }

  @Test
  @DisplayName("대기 등록에는 알림이 없고, 앞사람이 취소해 승급하면 WAITING_PROMOTED 알림이 1건 저장된다")
  void promotionOnCancelSavesPromotedNotification() {
    prepareSession(1);
    EnrollmentResponse kim = enrollmentCommandService.enroll(sessionId, KIM);
    EnrollmentResponse lee = enrollmentCommandService.enroll(sessionId, LEE);
    assertThat(lee.status()).isEqualTo(EnrollmentStatus.WAITING);
    assertThat(notificationsOf(lee.id())).isEmpty();

    enrollmentCommandService.cancel(kim.id(), KIM);

    List<Notification> notifications = notificationsOf(lee.id());
    assertThat(notifications).hasSize(1);
    assertThat(notifications.get(0).getEmployeeId()).isEqualTo(LEE);
    assertThat(notifications.get(0).getType()).isEqualTo(NotificationType.WAITING_PROMOTED);
    assertThat(notifications.get(0).getMessage()).isEqualTo("대기 중이던 수강 신청이 확정되었습니다");
    // 취소한 사람의 알림은 신청 때 1건뿐이다
    assertThat(notificationsOf(kim.id()))
        .extracting(Notification::getType)
        .containsExactly(NotificationType.ENROLLMENT_CONFIRMED);
  }

  @Test
  @DisplayName("신청 트랜잭션이 롤백되면 이벤트는 발행되어도 알림이 저장되지 않는다")
  void rolledBackEnrollmentSavesNoNotification() {
    prepareSession(10);

    // 바깥 트랜잭션에 참여시켜 신청(이벤트 발행 포함)을 마친 뒤 롤백한다
    Long enrollmentId =
        transactionTemplate.execute(
            status -> {
              EnrollmentResponse response = enrollmentCommandService.enroll(sessionId, KIM);
              assertThat(response.status()).isEqualTo(EnrollmentStatus.CONFIRMED);
              status.setRollbackOnly();
              return response.id();
            });

    // 실제로 롤백됐는지: 신청 행과 확정 인원이 남지 않았다
    assertThat(
            jdbcTemplate.queryForObject(
                "select count(*) from enrollment where id = ?", Integer.class, enrollmentId))
        .isZero();
    assertThat(
            jdbcTemplate.queryForObject(
                "select confirmed_count from course_session where id = ?",
                Integer.class,
                sessionId))
        .isZero();
    assertThat(notificationsOf(enrollmentId)).isEmpty();
  }

  @Test
  @DisplayName("알림 저장이 실패해도 신청은 커밋되고 호출자에게 예외가 전달되지 않는다")
  void notificationFailureDoesNotAffectEnrollment() {
    prepareSession(10);

    // 없는 신청 id로 이벤트를 하나 더 발행해 알림 저장을 FK 위반으로 실패시킨다
    Long enrollmentId =
        transactionTemplate.execute(
            status -> {
              EnrollmentResponse response = enrollmentCommandService.enroll(sessionId, KIM);
              eventPublisher.publishEvent(
                  new EnrollmentConfirmedEvent(-1L, KIM, sessionId, Reason.APPLIED));
              return response.id();
            });

    assertThat(
            jdbcTemplate.queryForObject(
                "select status from enrollment where id = ?", String.class, enrollmentId))
        .isEqualTo("CONFIRMED");
    assertThat(notificationsOf(enrollmentId)).hasSize(1);
    assertThat(notificationsOf(-1L)).isEmpty();
  }
}
