package com.example.eduhub.notification.repository;

import com.example.eduhub.notification.domain.Notification;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

  /** 신청 하나에 남은 알림 (idx_notification_enrollment_id) */
  List<Notification> findByEnrollmentIdOrderByIdAsc(Long enrollmentId);
}
