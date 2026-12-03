package com.example.eduhub.course.repository;

import com.example.eduhub.course.domain.CourseSession;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CourseSessionRepository extends JpaRepository<CourseSession, Long> {

  /**
   * NFR-01: 회차 행을 SELECT ... FOR UPDATE로 잠근다. 3초 타임아웃은 커넥션 설정(application.yml)으로 건다. 넘으면
   * PessimisticLockingFailureException
   */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select s from CourseSession s where s.id = :id")
  Optional<CourseSession> findByIdForUpdate(@Param("id") Long id);
}
