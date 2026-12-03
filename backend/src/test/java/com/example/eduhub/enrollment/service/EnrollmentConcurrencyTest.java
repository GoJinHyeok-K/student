package com.example.eduhub.enrollment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.fail;

import com.example.eduhub.common.exception.ConflictException;
import com.example.eduhub.course.domain.Course;
import com.example.eduhub.course.dto.SessionRequest;
import com.example.eduhub.course.repository.CourseRepository;
import com.example.eduhub.course.service.CourseCommandService;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.IntFunction;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 동시 신청 정합성 테스트 (FR-04, NFR-01). 실제 커밋이 필요하므로 클래스에 @Transactional을 쓰지 않고, 데이터는 @AfterEach에서 직접 지운다.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("test")
// D-12: 풀과 스레드를 함께 정한다. 이 컨텍스트의 풀(20)이 다른 테스트 컨텍스트의 풀과 합쳐서도
// PostgreSQL max_connections(100) 이하가 되도록 20으로 둔다. 스레드 100개는 풀을 나눠 쓴다
@TestPropertySource(properties = "spring.datasource.hikari.maximum-pool-size=20")
class EnrollmentConcurrencyTest {

  private static final String SUCCESS = "SUCCESS";
  private static final String SESSION_FULL = "SESSION_FULL";
  private static final String ALREADY_ENROLLED = "ALREADY_ENROLLED";

  @Autowired private EnrollmentCommandService enrollmentCommandService;
  @Autowired private CourseCommandService courseCommandService;
  @Autowired private CourseRepository courseRepository;
  @Autowired private TransactionTemplate transactionTemplate;
  @Autowired private JdbcTemplate jdbcTemplate;

  private Long courseId;
  private Long sessionId;
  private LocalDate startDate;

  @AfterEach
  void cleanUp() {
    if (courseId == null) {
      return;
    }
    // 하나가 실패해도 나머지를 실행하고, 실패는 모아서 마지막에 다시 던진다
    AssertionError failure = null;
    // FR-09: 확정 신청마다 커밋 후 알림 행이 생기므로 신청보다 먼저 지운다 (notification.enrollment_id FK)
    String[] statements = {
      "delete from notification where enrollment_id in (select e.id from enrollment e"
          + " join course_session s on s.id = e.session_id where s.course_id = ?)",
      "delete from enrollment where session_id in (select id from course_session where course_id = ?)",
      "delete from course_session where course_id = ?",
      "delete from course where id = ?"
    };
    for (String sql : statements) {
      try {
        jdbcTemplate.update(sql, courseId);
      } catch (RuntimeException e) {
        if (failure == null) {
          failure = new AssertionError("동시성 테스트 데이터 정리 실패: courseId=" + courseId);
        }
        failure.addSuppressed(e);
      }
    }
    if (failure != null) {
      throw failure;
    }
  }

  @Test
  @DisplayName("T1 정원 1에 서로 다른 100명이 동시에 신청하면 확정 1명, 대기 1명이고 98명은 SESSION_FULL이다")
  void capacityOne_hundredDifferentEmployees() {
    prepareSession(1);

    Map<String, Integer> result =
        runConcurrently(100, i -> () -> enrollmentCommandService.enroll(sessionId, 1000L + i));

    assertThat(result).containsOnly(Map.entry(SUCCESS, 2), Map.entry(SESSION_FULL, 98));
    assertThat(confirmedCount()).isEqualTo(1);
    assertThat(confirmedRows()).isEqualTo(1);
    assertThat(waitingRows()).isEqualTo(1);
  }

  @Test
  @DisplayName("T2 정원 10에 서로 다른 100명이 동시에 신청하면 확정 10명, 대기 5명이고 85명은 SESSION_FULL이다")
  void capacityTen_hundredDifferentEmployees() {
    prepareSession(10);

    Map<String, Integer> result =
        runConcurrently(100, i -> () -> enrollmentCommandService.enroll(sessionId, 1000L + i));

    assertThat(result).containsOnly(Map.entry(SUCCESS, 15), Map.entry(SESSION_FULL, 85));
    assertThat(confirmedCount()).isEqualTo(10);
    assertThat(confirmedRows()).isEqualTo(10);
    assertThat(waitingRows()).isEqualTo(5);
  }

  @Test
  @DisplayName("T3 같은 사람이 20번 동시에 신청하면 1번만 성공하고 19번은 ALREADY_ENROLLED이다")
  void sameEmployee_twentyThreads() {
    prepareSession(10);

    Map<String, Integer> result =
        runConcurrently(20, i -> () -> enrollmentCommandService.enroll(sessionId, 7777L));

    assertThat(result).containsOnly(Map.entry(SUCCESS, 1), Map.entry(ALREADY_ENROLLED, 19));
    assertThat(confirmedRows()).isEqualTo(1);
    assertThat(confirmedCount()).isEqualTo(1);
  }

  @Test
  @DisplayName("T4 신청 100건과 관리자 회차 수정이 동시에 와도 확정 인원과 신청 행 수가 일치한다")
  void enrollmentsWithConcurrentAdminUpdate() {
    prepareSession(1);

    // 인덱스 0은 관리자 수정(장소만 변경), 1~100은 신청
    Map<String, Integer> result =
        runConcurrently(
            101,
            i ->
                i == 0
                    ? () ->
                        courseCommandService.updateSession(
                            courseId, sessionId, new SessionRequest(startDate, "변경된 장소", 1))
                    : () -> enrollmentCommandService.enroll(sessionId, 2000L + i));

    // 관리자 작업 성공도 SUCCESS로 집계되므로 확정 1 + 대기 1 + 관리자 성공 1 = 3
    assertThat(result).containsOnlyKeys(SUCCESS, SESSION_FULL);
    assertThat(result.get(SUCCESS)).isEqualTo(3);
    assertThat(result.get(SESSION_FULL)).isEqualTo(98);
    assertThat(confirmedCount()).isEqualTo(confirmedRows()).isEqualTo(1);
  }

  private void prepareSession(int capacity) {
    startDate = LocalDate.now().plusYears(1); // 운영 Clock은 서울 시간이므로 여유를 둔다
    transactionTemplate.executeWithoutResult(
        status -> {
          Course course =
              Course.create("CONCURRENCY-TEST-" + UUID.randomUUID(), "TEST", "동시성 테스트용");
          course.addSession(startDate, "테스트 장소", capacity);
          courseRepository.saveAndFlush(course);
          courseId = course.getId();
          sessionId = course.getSessions().get(0).getId();
        });
  }

  private int confirmedCount() {
    return jdbcTemplate.queryForObject(
        "select confirmed_count from course_session where id = ?", Integer.class, sessionId);
  }

  private int waitingRows() {
    return jdbcTemplate.queryForObject(
        "select count(*) from enrollment where session_id = ? and status = 'WAITING'",
        Integer.class,
        sessionId);
  }

  private int confirmedRows() {
    return jdbcTemplate.queryForObject(
        "select count(*) from enrollment where session_id = ? and status = 'CONFIRMED'",
        Integer.class,
        sessionId);
  }

  /** 모든 스레드가 준비된 뒤 한꺼번에 출발시키고, 결과 종류별 횟수를 센다. */
  private Map<String, Integer> runConcurrently(int threads, IntFunction<Runnable> task) {
    Map<String, Integer> results = new ConcurrentHashMap<>();
    CountDownLatch ready = new CountDownLatch(threads);
    CountDownLatch start = new CountDownLatch(1);
    CountDownLatch done = new CountDownLatch(threads);
    ExecutorService executor = Executors.newFixedThreadPool(threads);
    try {
      for (int i = 0; i < threads; i++) {
        Runnable work = task.apply(i);
        executor.execute(
            () -> {
              ready.countDown();
              try {
                start.await();
                work.run();
                results.merge(SUCCESS, 1, Integer::sum);
              } catch (ConflictException e) {
                // code 없는 409는 "null" 키로 집계되어 containsOnlyKeys가 잡는다
                results.merge(String.valueOf(e.getCode()), 1, Integer::sum);
              } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                results.merge(e.getClass().getSimpleName(), 1, Integer::sum);
              } catch (Throwable e) {
                results.merge(e.getClass().getSimpleName(), 1, Integer::sum);
              } finally {
                done.countDown();
              }
            });
      }
      awaitOrFail(ready, "스레드 준비");
      start.countDown();
      awaitOrFail(done, "작업 완료");
    } finally {
      executor.shutdownNow();
      try {
        // 락을 쥔 스레드가 끝난 뒤에 정리되도록 기다린다
        executor.awaitTermination(5, TimeUnit.SECONDS);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      }
    }
    return results;
  }

  private static void awaitOrFail(CountDownLatch latch, String what) {
    try {
      if (!latch.await(30, TimeUnit.SECONDS)) {
        fail(what + " 대기가 30초를 넘었다");
      }
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      fail(what + " 대기 중 인터럽트");
    }
  }
}
