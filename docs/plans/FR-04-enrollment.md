# 구현계획: FR-04 수강 신청 + NFR-01 동시성

- 설계명세: `docs/design/FR-04-enrollment.md` (2026-11-12 승인)
- 브랜치: `feature/fr-04-enrollment` (`style/course-mfe-polish`에서 만든다. `main`에는 아직 초기 커밋만 있어 course 코드가 없다)
- 작업이 끝날 때마다 "작업 / 변경 파일 / 테스트 결과 / 검토 판정"을 한 줄로 개발자에게 알린다
- 진행: 작업마다 implementer → reviewer. 심각·경고는 implementer가 고치고 재검토는 최대 2회. 모든 작업 후 critical-reviewer에 설계명세 + 전체 diff + 1차 검토 결과를 넘긴다
- 공통 규칙: `backend/CLAUDE.md`, `.claude/skills/eduhub-api/SKILL.md`. 커밋은 작업마다 하나, Conventional Commits (`feat(backend): ...`, `test(backend): ...`, `docs: ...`)
- 명령은 모두 `backend/`에서 (PowerShell은 `.\gradlew`). DB 테스트는 로컬 PostgreSQL 테스트 DB(`TEST_DB_*`)가 떠 있어야 한다

## 작업 순서

```
W1 common(code·503·Clock) ─┐
W2 스키마 + CourseSession ──┼─> W4 enrollment 서비스 ─> W5 Controller ─> W6 동시성 테스트 ─> W7 문서·클라이언트
                W2 ─> W3 course 서비스 경합 대책 ─┘(W6의 T4가 W3에 의존)
```
W1과 W2는 서로 독립이지만 순서대로 진행한다(한 브랜치, 한 implementer).

---

## W1. common: 오류 code 속성, 락 타임아웃 503, Clock 빈

변경 파일
- `common/exception/ConflictException.java`
  - 필드 `private final String code` (nullable)
  - 기존 생성자 `ConflictException(String message)` 유지 → `code = null`
  - 새 생성자 `ConflictException(String code, String message)`
  - `public String getCode()`
- `common/exception/GlobalExceptionHandler.java`
  - `handleConflict`: `code != null`이면 `problem.setProperty("code", code)`
  - 새 `@ExceptionHandler(PessimisticLockingFailureException.class) handleLockFailure` → 503, detail `요청이 몰려 처리하지 못했습니다. 잠시 후 다시 시도하세요`, 속성 `code=LOCK_TIMEOUT`. 예외 메시지(SQL 포함)는 응답에 넣지 않는다
- 신규 `common/config/ClockConfig.java`: `@Configuration`, `@Bean Clock clock()` = `Clock.system(ZoneId.of("Asia/Seoul"))`. Javadoc에 `D-13` 근거

테스트
- 신규 `test/.../common/exception/GlobalExceptionHandlerTest.java` (순수 단위, 핸들러를 `new`로 만든다)
  - code 있는 `ConflictException` → 409, `getProperties()`에 `code`
  - code 없는 `ConflictException` → 409, `properties`가 null이거나 `code` 키 없음
  - `CannotAcquireLockException` → 503, `code=LOCK_TIMEOUT`, detail에 원본 메시지 없음

완료 명령
```
./gradlew spotlessApply test --tests "com.example.eduhub.common.*" --tests "com.example.eduhub.course.controller.*"
```
(기존 `CourseAdminControllerTest`의 409 검사가 깨지지 않아야 한다)

리뷰 포인트: 기존 생성자 호환, 503에 내부 정보 노출 없음, common이 도메인을 참조하지 않음

---

## W2. 스키마 V2 + CourseSession 좌석 규칙 + 회차 락 저장소

변경 파일
- 신규 `src/main/resources/db/migration/V2__create_enrollment.sql`: 설계명세 4절 SQL 그대로 (`confirmed_count` 컬럼·CHECK, `enrollment` 테이블·CHECK, 부분 유일 인덱스 `uk_enrollment_session_employee_active`, `idx_enrollment_employee_id`)
- 신규 `course/domain/CourseSessionErrorCode.java`: `final class`, `public static final String SESSION_FULL = "SESSION_FULL"`, `SESSION_CLOSED = "SESSION_CLOSED"`, private 생성자
- `course/domain/CourseSession.java`
  - 클래스에 `@org.hibernate.annotations.DynamicUpdate` (주석: `// NFR-01: 수정·종료가 confirmed_count를 덮어쓰지 않게 바뀐 컬럼만 UPDATE`)
  - 필드 `@Column(name = "confirmed_count", nullable = false) private int confirmedCount;`
  - `public void reserveSeat()`: CLOSED → `ConflictException(SESSION_CLOSED, "종료된 회차에는 신청할 수 없습니다: id=" + id)`, `confirmedCount >= capacity` → `ConflictException(SESSION_FULL, "정원이 찼습니다: sessionId=" + id)`, 아니면 `confirmedCount++`. Javadoc: "회차 행 락(`CourseSessionRepository.findByIdForUpdate`)을 잡은 트랜잭션에서만 부른다 (NFR-01)"
  - `public boolean isEnrollableOn(LocalDate today)` = `today.isBefore(startDate)` (D-13)
  - `public int getConfirmedCount()`, `public int getRemainingSeats()` = `capacity - confirmedCount`
  - `apply(...)` 또는 `update(...)`: `capacity < confirmedCount` → `ConflictException("정원을 확정 인원(" + confirmedCount + "명)보다 줄일 수 없습니다: id=" + id)`. 생성자 경로(신규 회차)는 `confirmedCount = 0`이라 영향 없음. `update` Javadoc의 "FR-04가 생기면..." 문장을 실제 동작 설명으로 바꾼다
- `course/dto/SessionResponse.java`: `remainingSeats`에 `session.getRemainingSeats()`. `@param remainingSeats` 설명을 "정원 - 확정 인원 (D-07)"으로
- 신규 `course/repository/CourseSessionRepository.java`: 설계명세 5.2 그대로 (`@Lock(PESSIMISTIC_WRITE)`, lock timeout 힌트 3000, `findByIdForUpdate`)

테스트
- 신규 `test/.../course/domain/CourseSessionTest.java` (DB 없음, `Course.create(...).addSession(...)`으로 만든다): 설계명세 U1~U6
- `test/.../course/repository/CourseRepositoryTest.java` 또는 신규 `CourseSessionRepositoryTest.java` (`@DataJpaTest`, test 프로필)
  - `findByIdForUpdate`가 회차를 돌려준다 / 없는 id는 empty
  - S12: 네이티브 `update course_session set confirmed_count = capacity + 1 where id = ?` → 예외(CHECK 위반)
- 기존 테스트 회귀: `CourseQueryServiceTest`, `CourseControllerTest`의 `remainingSeats` 기대값이 그대로(확정 0명) 통과

완료 명령
```
./gradlew spotlessApply test --tests "com.example.eduhub.course.*"
```
(Flyway V2가 테스트 DB에 적용되고 `ddl-auto: validate`가 통과해야 한다)

리뷰 포인트: V1 미수정, 컬럼명·NULL 여부와 엔티티 일치, `reserveSeat` 외에 카운트를 바꾸는 경로 없음(setter 없음)

---

## W3. course 서비스: 회차 수정 시 락 (관리자 수정과 신청의 경합)

변경 파일
- `course/service/CourseCommandService.java`
  - 생성자에 `CourseSessionRepository` 추가
  - `updateSession`: **과정·회차를 불러오기 전에** `courseSessionRepository.findByIdForUpdate(sessionId)`로 잠근다. 없으면 404, `session.getCourse().getId()`가 `courseId`와 다르면 기존과 같은 404 메시지. 그다음 `session.update(...)`
    - 이유: 같은 회차가 이미 영속성 컨텍스트에 있으면 락 쿼리가 실행돼도 엔티티 상태를 새로 읽지 않는다. 락을 첫 조회로 둬야 최신 `confirmed_count`로 정원 축소를 검사한다 (주석으로 남긴다)
  - `closeSession`, `closeCourse`, `addSession`, `updateCourse`는 바꾸지 않는다 (`@DynamicUpdate`로 `confirmed_count`를 쓰지 않음)
  - 클래스 Javadoc에 NFR-01 경합 대책 한 줄

테스트 (`@Import`에 저장소는 자동, 서비스만 추가 필요 없음)
- `CourseCommandServiceTest` 추가
  - 확정 2명(`session.reserveSeat()` 두 번 후 `em.flush()`)인 회차의 정원을 1로 수정 → 409, 다시 읽은 정원·확정 인원 그대로
  - 같은 회차의 장소만 수정 → `confirmed_count` 그대로 (재조회 확인)
  - 다른 과정의 회차 id로 수정 → 404
- `CourseQueryServiceTest` 추가: 확정 1명 회차의 상세 `remainingSeats == capacity - 1`

완료 명령
```
./gradlew spotlessApply test --tests "com.example.eduhub.course.*"
```

리뷰 포인트: 락 순서(락 → 과정 조회), 404 메시지 호환, 기존 테스트 무변경 통과

---

## W4. enrollment 도메인·저장소·서비스

변경 파일 (모두 신규, `com.example.eduhub.enrollment`)
- `domain/EnrollmentStatus.java`: `CONFIRMED, WAITING, CANCELLED, COMPLETED` (각 값에 한 줄 주석, WAITING은 FR-05)
- `domain/EnrollmentErrorCode.java`: `ENROLLMENT_CLOSED`, `ALREADY_ENROLLED` 문자열 상수
- `domain/Enrollment.java`: 설계명세 5.1. `@Table(name = "enrollment")`, `session`은 `@ManyToOne(fetch = LAZY, optional = false) @JoinColumn(name = "session_id", nullable = false)`, `employee_id`, `status`(`@Enumerated(STRING)`, length 20), `enrolled_at`(`OffsetDateTime`, `nullable = false`). `protected` 기본 생성자, `public static Enrollment confirm(CourseSession, Long employeeId, OffsetDateTime now)`, getter만
- `repository/EnrollmentRepository.java`: `JpaRepository<Enrollment, Long>`, `existsBySessionIdAndEmployeeIdAndStatusIn(Long, Long, Collection<EnrollmentStatus>)`
- `dto/EnrollmentResponse.java`: 설계명세 3.1 record + `from(Enrollment)`
- `service/EnrollmentCommandService.java`: `@Service @Transactional`, 의존 `CourseSessionRepository`, `EnrollmentRepository`, `Clock`. `enroll(Long sessionId, Long employeeId)`를 설계명세 5.4의 1~7단계 그대로
  - 상수 `ACTIVE_STATUSES = List.of(CONFIRMED, WAITING)`
  - 2단계 CLOSED 검사는 `ConflictException(CourseSessionErrorCode.SESSION_CLOSED, ...)` (reserveSeat와 같은 code·메시지)
  - 5단계 옆에 `// FR-05: 정원이 차면 여기서 WAITING으로 저장한다` 주석
  - 6단계 `saveAndFlush`의 `DataIntegrityViolationException` → `ConflictException(ALREADY_ENROLLED, ...)`
  - 클래스 Javadoc: 트랜잭션 경계와 "락 구간에 외부 호출 금지(FR-09는 커밋 후 이벤트)"

테스트
- 신규 `test/.../enrollment/domain/EnrollmentTest.java`: `confirm`이 상태·신청자·시각·회차를 채운다
- 신규 `test/.../enrollment/service/EnrollmentCommandServiceTest.java`
  - `@DataJpaTest` + `replace = NONE` + `@ActiveProfiles("test")` + `@Import({EnrollmentCommandService.class, EnrollmentCommandServiceTest.FixedClock.class})`
  - 내부 `@TestConfiguration static class FixedClock { @Bean Clock clock() { Clock.fixed(2026-11-12T00:00+09:00, Asia/Seoul) } }`
  - 회차 시작일 기본값 2026-12-01. 데이터는 `em.persist(Course.create(...))` + `addSession` 후 `em.flush()`
  - 설계명세 S1~S11 (S12는 W2에서 함). 409는 `assertThatThrownBy(...).isInstanceOf(ConflictException.class).extracting("code").isEqualTo(...)`
  - S1·S6·S8은 `em.flush(); em.clear();` 후 회차를 다시 읽어 `confirmedCount` 확인
  - S11: 같은 회차·사람의 `Enrollment.confirm` 두 개를 `em.persist` 후 `em.flush()` → `ConstraintViolationException` 계열 예외

완료 명령
```
./gradlew spotlessApply test --tests "com.example.eduhub.enrollment.*" --tests "com.example.eduhub.ArchitectureTest"
./gradlew jacocoTestReport   # enrollment.service 라인 커버리지 70% 이상 확인
```

리뷰 포인트: 락이 트랜잭션 첫 쿼리인지, 검사 순서(404→닫힘→기한→중복→정원), 엔티티 반환 없음, course → enrollment 참조 없음, `LocalDate.now()`·`OffsetDateTime.now()`를 Clock 없이 부르지 않음

---

## W5. EnrollmentController

변경 파일
- 신규 `enrollment/controller/EnrollmentController.java`: 설계명세 5.5
  - `@Tag(name = "Enrollment", description = "수강 신청")`, `@Validated`는 달지 않음(W5에서 500 원인으로 확인, 내장 메서드 검증 사용), `@RequestMapping("/api/v1/sessions/{sessionId}/enrollments")`
  - `@Operation(operationId = "enroll", summary = "회차에 수강 신청한다", description = 검사 순서와 code 목록)`
  - `@ApiResponse` 201(EnrollmentResponse), 400, 404, 409, 503 (오류는 `application/problem+json` + `ProblemDetail`)
  - 헤더 `@RequestHeader("X-Employee-Id") @Positive Long employeeId` + `@Parameter(description = "임시 신청자 id. NFR-03 인증 전까지 (D-14)", example = "1001")`
  - 바로 위에 `// TODO(NFR-03): 인증(D-04)을 붙이면 로그인 사용자 id로 바꾸고 이 헤더를 없앤다`
  - 응답 `ResponseEntity.created(URI.create("/api/v1/enrollments/" + id)).body(response)` (조회 API는 FR-07, 주석으로 남김)

테스트
- 신규 `test/.../enrollment/controller/EnrollmentControllerTest.java` (`@WebMvcTest(EnrollmentController.class)` + `MockMvcTester` + `@MockitoBean EnrollmentCommandService`): 설계명세 C1~C5
  - C2는 헤더 없음 / `abc` / `0` 세 경우. `@Positive` 위반이 400 ProblemDetail로 나오는지 확인한다 (Spring 6.1+ 메서드 검증 → `HandlerMethodValidationException`). 500이 나오면 리뷰에 보고

완료 명령
```
./gradlew spotlessApply test --tests "com.example.eduhub.enrollment.controller.*" --tests "com.example.eduhub.ArchitectureTest"
```

리뷰 포인트: TODO(NFR-03) 위치, OpenAPI 문서(operationId `enroll`), 엔티티 미노출, Controller → Repository 의존 없음

---

## W6. 동시성 테스트 (NFR-01)

변경 파일
- 신규 `test/.../enrollment/service/EnrollmentConcurrencyTest.java` (설계명세 6.5)
  - `@SpringBootTest(webEnvironment = NONE)`, `@ActiveProfiles("test")`, `@TestPropertySource(properties = "spring.datasource.hikari.maximum-pool-size=20")` (주석: D-12, 풀과 스레드를 함께 정한다. W6 검토에서 다른 테스트 컨텍스트 풀과 합친 접속 수 때문에 30 → 20)
  - 의존: `EnrollmentCommandService`, `CourseCommandService`(T4), `TransactionTemplate`, `JdbcTemplate`(정리·검증용)
  - 준비: `TransactionTemplate`으로 `Course.create("CONCURRENCY-TEST-" + UUID, ...)` + 회차 저장 후 커밋
  - 정리: `@AfterEach`에서 `JdbcTemplate`로 해당 과정의 `enrollment` → `course_session` → `course` 삭제
  - 공통 실행 헬퍼 `Map<String, Integer> runConcurrently(int threads, IntFunction<Runnable> task)`: `ExecutorService(threads)`, `CountDownLatch ready/start/done`, 결과 키는 `"SUCCESS"`, ConflictException의 `code`, 그 외는 예외 클래스 이름. `done.await(30, SECONDS)`가 false면 실패
  - 검증은 `JdbcTemplate`으로 `confirmed_count`와 `select count(*) from enrollment where session_id = ? and status = 'CONFIRMED'`를 같이 본다
  - T1 정원 1·100명, T2 정원 10·100명, T3 정원 10·같은 사람 20스레드, T4 정원 1·100명 + 동시에 관리자 `updateSession`(장소만 변경) 1회 → 결과 키에 그 외 예외가 없고 `confirmed_count == CONFIRMED 행 수`
- **implementer는 동시성 테스트를 실행하지 않는다.** 컴파일(`./gradlew compileTestJava`)과 포맷까지만 하고 멈춘다. 실행과 락 효과 확인은 개발자가 직접 한다
- 락 효과 확인(개발자, 커밋하지 않음): `EnrollmentCommandService`의 `findByIdForUpdate`를 잠시 `findById`로 바꿔 T1이 실패하는 것을 보고 되돌린다. 결과를 PR 설명에 적는다

완료 명령 (implementer)
```
./gradlew spotlessApply compileTestJava
```
완료 명령 (개발자가 직접 실행)
```
./gradlew test --tests "com.example.eduhub.enrollment.service.EnrollmentConcurrencyTest"
./gradlew test   # 전체. 동시성 테스트 데이터가 다른 테스트에 남지 않는지
```

리뷰 포인트: 테스트 트랜잭션 롤백 미사용, 정리 누락 없음, 풀 크기·스레드 수, 타임아웃 시 행 걸림 없이 실패

---

## W7. 문서·API 클라이언트·최종 검사

변경 파일
- `docs/requirements.md`
  - D-07 끝 문장: "남은 자리는 정원 - 확정 인원(`confirmed_count`)이다 (FR-04에서 갱신)"
  - D-13, D-14 추가: 설계명세 5.6 문구
- `frontend/packages/api-client/src/**`: 개발자가 백엔드를 띄운 상태에서 `frontend/`에서 `npm run generate:api` (implementer는 서버를 띄우지 않는다. 생성 결과 diff만 리뷰)

완료 명령
```
./gradlew check      # 포맷, ArchUnit, 커버리지
```
`frontend/`에서 (클라이언트 생성 후)
```
npm test
npm run typecheck -w apps/course-mfe
```

---

## 위험 영역 (reviewer·critical-reviewer 집중 확인)

| ID | 영역 | 확인할 것 | 관련 작업 |
|---|---|---|---|
| R1 | 카운터 정합성 | `confirmedCount`를 바꾸는 곳이 `reserveSeat()` 하나뿐인지, 신청 행 저장과 같은 트랜잭션인지 | W2, W4, W6 |
| R2 | 락 타임아웃 | W2에서 힌트 미적용 확인 → Hikari `connection-init-sql: SET lock_timeout = '3s'`로 변경(W2 후속 커밋). `CourseSessionRepositoryTest`의 `current_setting` 테스트로 검증 | W2, W6 |
| R3 | 관리자 수정 경합 | `@DynamicUpdate`, `updateSession`의 락 순서 | W2, W3, W6(T4) |
| R4 | 영속성 컨텍스트 낡은 상태 | 락 조회 전에 같은 회차를 읽는 코드가 없는지 (서비스 두 곳) | W3, W4 |
| R5 | 임시 헤더 보안 | TODO(NFR-03), D-14 기록 | W5, W7 |
| R6 | 테스트 데이터 오염 | 동시성 테스트 정리, 다른 테스트와 id·제목 충돌 없음 | W6 |
| R7 | 오류 응답 정보 노출 | 503·409 detail에 SQL·스택 없음 | W1, W4 |

## 개발자 확인 필요 (CLAUDE.md 절차 5)
- 변경은 신규 약 18개(테스트 포함), 수정 약 8개 파일, 3개 계층과 common·course·enrollment에 걸친다. 위 W1~W7로 나눠 작업마다 커밋·리뷰한다
- course 패키지(W2, W3) 변경이 포함된다
- W7의 클라이언트 생성은 개발자가 백엔드를 띄워 실행한다
