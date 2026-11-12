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
// D-12: 풀과 스레드를 함께 정한다. 스레드 100개가 풀 30개를 나눠 쓰며, PostgreSQL max_connections(100) 이하로 유지한다
@TestPropertySource(properties = "spring.datasource.hikari.maximum-pool-size=30")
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
    jdbcTemplate.update(
        "delete from enrollment where session_id in (select id from course_session where course_id = ?)",
        courseId);
    jdbcTemplate.update("delete from course_session where course_id = ?", courseId);
    jdbcTemplate.update("delete from course where id = ?", courseId);
  }

  @Test
  @DisplayName("T1 정원 1에 서로 다른 100명이 동시에 신청하면 1명만 성공하고 99명은 SESSION_FULL이다")
  void capacityOne_hundredDifferentEmployees() {
    prepareSession(1);

    Map<String, Integer> result =
        runConcurrently(100, i -> () -> enrollmentCommandService.enroll(sessionId, 1000L + i));

    assertThat(result).containsOnly(Map.entry(SUCCESS, 1), Map.entry(SESSION_FULL, 99));
    assertThat(confirmedCount()).isEqualTo(1);
    assertThat(confirmedRows()).isEqualTo(1);
  }

  @Test
  @DisplayName("T2 정원 10에 서로 다른 100명이 동시에 신청하면 10명만 성공하고 90명은 SESSION_FULL이다")
  void capacityTen_hundredDifferentEmployees() {
    prepareSession(10);

    Map<String, Integer> result =
        runConcurrently(100, i -> () -> enrollmentCommandService.enroll(sessionId, 1000L + i));

    assertThat(result).containsOnly(Map.entry(SUCCESS, 10), Map.entry(SESSION_FULL, 90));
    assertThat(confirmedCount()).isEqualTo(10);
    assertThat(confirmedRows()).isEqualTo(10);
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

    // 관리자 작업 성공도 SUCCESS로 집계되므로 신청 성공 1 + 관리자 성공 1 = 2
    assertThat(result).containsOnlyKeys(SUCCESS, SESSION_FULL);
    assertThat(result.get(SUCCESS)).isEqualTo(2);
    assertThat(result.get(SESSION_FULL)).isEqualTo(99);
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
