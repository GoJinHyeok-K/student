package com.example.eduhub.course.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.eduhub.course.domain.Course;
import com.example.eduhub.course.domain.CourseSession;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

// 로컬 PostgreSQL 테스트 DB에 Flyway(V2 포함)를 적용해 돌린다 (FR-04, NFR-01)
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class CourseSessionRepositoryTest {

  @Autowired private CourseSessionRepository courseSessionRepository;
  @Autowired private EntityManager em;

  private CourseSession persistSession(int capacity) {
    Course course = Course.create("락 테스트", "개발", "설명");
    CourseSession session = course.addSession(LocalDate.of(2026, 12, 1), "본사", capacity);
    em.persist(course);
    em.flush();
    return session;
  }

  @Test
  @DisplayName("findByIdForUpdate는 회차를 돌려주고 없는 id는 빈 값이다")
  void findByIdForUpdate() {
    CourseSession session = persistSession(3);
    em.clear();

    assertThat(courseSessionRepository.findByIdForUpdate(session.getId()))
        .get()
        .extracting(CourseSession::getCapacity, CourseSession::getConfirmedCount)
        .containsExactly(3, 0);
    assertThat(courseSessionRepository.findByIdForUpdate(-1L)).isEmpty();
  }

  @Test
  @DisplayName("커넥션의 lock_timeout이 3초로 설정돼 있다 (NFR-01)")
  void lockTimeoutIsThreeSeconds() {
    Object timeout =
        em.createNativeQuery("select current_setting('lock_timeout')").getSingleResult();

    assertThat(timeout).isEqualTo("3s");
  }

  @Test
  @DisplayName("S12: confirmed_count가 정원을 넘으면 DB CHECK 제약이 막는다")
  void checkConstraintRejectsOverCapacity() {
    CourseSession session = persistSession(2);

    assertThatThrownBy(
            () ->
                em.createNativeQuery(
                        "update course_session set confirmed_count = capacity + 1 where id = ?1")
                    .setParameter(1, session.getId())
                    .executeUpdate())
        .isInstanceOf(PersistenceException.class)
        .rootCause()
        .hasMessageContaining("ck_course_session_confirmed_count");
  }
}
