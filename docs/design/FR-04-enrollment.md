# 설계명세: FR-04 수강 신청 (중복 방지) + NFR-01 동시 신청 정합성

- 상태: 초안 (개발자 승인 대기)
- 관련: FR-04, NFR-01, NFR-03, NFR-04, NFR-07, D-04, D-05, D-07, D-09, D-10, D-12
- 이후 기능과의 경계: FR-05(대기 순번), FR-06(취소·승급), FR-07(내 신청 내역)은 이번에 구현하지 않는다. 확장할 자리만 남긴다.

## 1. 요구사항 정리

| ID | 내용 | 이번 설계에서 |
|---|---|---|
| FR-04 | 회차에 수강 신청한다. 같은 회차에 중복 신청할 수 없다 | 신청 API, 중복 방지(DB 부분 유일 인덱스) |
| NFR-01 | 동시에 100명이 마지막 1자리에 신청해도 정원을 넘지 않는다 | 회차 행 비관적 락 + DB CHECK, 동시성 테스트 |
| NFR-03 | 로그인한 사용자만 신청 | 인증 전이라 임시 헤더로 받는다. Controller에 `TODO(NFR-03)` |
| NFR-04 | OpenAPI 문서, 클라이언트 생성 | `@Tag`/`@Operation`/`@ApiResponse`, `npm run generate:api` |
| NFR-07 | 도메인별 패키지, 계층 규칙 | `enrollment` 패키지. enrollment → course 참조만, 반대 금지 |
| D-07 | 남은 자리는 FR-04 전까지 정원과 같다 | 이제 `capacity - confirmedCount`로 바뀐다 (D-07 갱신) |

### 질문과 결정 (2026-11-12 개발자 답변)

| # | 질문 | 결정 | 기록 |
|---|---|---|---|
| Q1 | 정원이 찬 회차에 신청하면? | 지금은 **409 `SESSION_FULL`**. `status` CHECK에는 `WAITING`을 미리 넣고, FR-05에서 이 분기를 WAITING 저장으로 바꾼다 | D-13 |
| Q2 | 확정 인원을 어떻게 세나? | **`course_session.confirmed_count` 카운터 컬럼**. 회차 행 락 안에서 `CourseSession.reserveSeat()`로 올린다 | D-13 |
| Q3 | 인증 전 employeeId 전달 | **임시 헤더 `X-Employee-Id`**. 서비스는 `employeeId` 인자로 받는다 | D-14 |
| Q4 | 신청 기한 | **시작일 전날까지**. 시작일 당일·이후는 409 `ENROLLMENT_CLOSED` | D-13 |

### 설계자가 정한 것 (승인 때 함께 확인)
- 부분 유일 인덱스 조건은 `status IN ('CONFIRMED', 'WAITING')`. 취소(`CANCELLED`)한 회차는 FR-06 이후 다시 신청할 수 있다.
- 409 오류를 화면에서 구분할 수 있게 ProblemDetail에 `code` 속성을 더한다 (아래 3.3).
- 직원 테이블이 아직 없으므로(D-04 계정 시드는 인증 작업 때) `employee_id`에는 FK를 걸지 않는다.
- 관리자의 회차 수정(FR-03)이 신청과 동시에 일어날 때 카운터를 잃지 않도록 course 쪽도 조금 바꾼다 (5.3). **course 패키지 변경이 포함된다.**

## 2. 범위

포함
- `POST /api/v1/sessions/{sessionId}/enrollments` 신청 API
- `enrollment` 테이블, `course_session.confirmed_count` 컬럼 (Flyway V2)
- `CourseSession`의 좌석 예약 메서드, 정원 축소 검사, 남은 자리 계산 변경
- 동시성 테스트(NFR-01)

제외
- 대기 순번 부여·D-02 대기 상한(FR-05), 취소·자동 승급(FR-06), 신청 내역 조회(FR-07), 알림(FR-09)
- 인증·인가(NFR-03, D-04): 헤더 임시 처리만
- 프론트 신청 화면: API 클라이언트 재생성까지만 한다. 화면은 별도 작업

## 3. API

### 3.1 수강 신청

```
POST /api/v1/sessions/{sessionId}/enrollments
X-Employee-Id: 1001        # 임시. TODO(NFR-03): 인증 붙이면 세션 사용자로 교체하고 헤더 제거
(본문 없음)
```

- 태그: `@Tag(name = "Enrollment", description = "수강 신청")`
- `@Operation(operationId = "enroll", summary = "회차에 수강 신청한다")`
- 헤더: `@RequestHeader("X-Employee-Id") @Positive Long employeeId`, `@Parameter(description = "임시 신청자 id (NFR-03 인증 전까지)", example = "1001")`
- 헤더 검증은 Spring 6.1+ 내장 메서드 검증(`HandlerMethodValidationException` → 400)에 맡긴다. 클래스에 `@Validated`를 달지 않는다
  - W5에서 확인: `@Validated`를 달면 AOP 프록시가 `jakarta.validation.ConstraintViolationException`을 던져 500이 된다

성공: `201 Created`
- `Location: /api/v1/enrollments/{id}` (조회 API는 FR-07에서 만든다. 지금은 위치만 정해 둔다)
- 본문 `EnrollmentResponse`

```json
{
  "id": 42,
  "sessionId": 7,
  "courseId": 3,
  "employeeId": 1001,
  "status": "CONFIRMED",
  "enrolledAt": "2026-11-12T10:15:30+09:00"
}
```

```java
public record EnrollmentResponse(
    Long id, Long sessionId, Long courseId, Long employeeId,
    EnrollmentStatus status, OffsetDateTime enrolledAt) {
  public static EnrollmentResponse from(Enrollment e) { ... } // 트랜잭션 안에서 호출 (session.course 지연 로딩)
}
```
FR-05에서 `waitingNumber`(nullable)를 응답에 더한다.

### 3.2 오류

모두 ProblemDetail(`application/problem+json`). 컨트롤러에 `@ApiResponse`로 문서화한다.

| 상태 | code | 조건 | detail 예시 |
|---|---|---|---|
| 400 | (스프링 기본) | `X-Employee-Id` 없음·숫자 아님·1 미만, `sessionId` 숫자 아님 | — |
| 404 | — | 회차 없음 | `회차를 찾을 수 없습니다: id=7` |
| 409 | `SESSION_CLOSED` | 회차가 `CLOSED` (과정 종료 시 회차도 종료됨, D-10) | `종료된 회차에는 신청할 수 없습니다: id=7` |
| 409 | `ENROLLMENT_CLOSED` | 오늘 ≥ 회차 시작일 (D-13) | `신청 기간이 지났습니다: 시작일=2026-11-12` |
| 409 | `ALREADY_ENROLLED` | 같은 회차에 `CONFIRMED`/`WAITING` 신청이 있음 | `이미 신청한 회차입니다: sessionId=7` |
| 409 | `SESSION_FULL` | `confirmedCount == capacity` (FR-05에서 WAITING 저장으로 바뀜) | `정원이 찼습니다: sessionId=7` |
| 503 | `LOCK_TIMEOUT` | 회차 행 락을 3초 안에 못 얻음 (5.2) | `요청이 몰려 처리하지 못했습니다. 잠시 후 다시 시도하세요` |

검사 순서는 위 표 순서(404 → 닫힘 → 기한 → 중복 → 정원). 이미 신청한 사람이 정원 마감 회차에 다시 신청하면 `ALREADY_ENROLLED`를 받는다.

### 3.3 ProblemDetail `code` 속성 (common 변경)

- `ConflictException`에 `String code` 필드와 생성자 `ConflictException(String code, String message)` 추가. 기존 생성자 `(message)`는 유지(code 없음 → 속성 생략). 기존 course 코드는 그대로 둔다.
- `GlobalExceptionHandler.handleConflict`: `code`가 있으면 `problem.setProperty("code", code)`.
- 새 예외 `common.exception.LockTimeoutException`은 만들지 않고, 스프링의 `PessimisticLockingFailureException`(하위 `CannotAcquireLockException` 포함)을 핸들러에서 503 + `code=LOCK_TIMEOUT`으로 바꾼다.
- code 값은 enrollment 쪽 상수로 둔다 (`enrollment.domain.EnrollmentErrorCode` 문자열 상수). common은 도메인을 모르므로 문자열만 다룬다. 단, `SESSION_FULL`·`SESSION_CLOSED`는 `CourseSession`이 던지므로 course 쪽에 둔다 (`course.domain.CourseSessionErrorCode`).

## 4. 스키마 변경 (Flyway `V2__create_enrollment.sql`)

```sql
-- FR-04, NFR-01, D-13: 수강 신청과 회차 확정 인원

-- NFR-01: 확정 인원은 회차 행 락 안에서만 바꾼다. CHECK로 정원 초과를 DB가 한 번 더 막는다
ALTER TABLE course_session
    ADD COLUMN confirmed_count INT NOT NULL DEFAULT 0,
    ADD CONSTRAINT ck_course_session_confirmed_count
        CHECK (confirmed_count >= 0 AND confirmed_count <= capacity);

-- 상태는 FR-05~08까지 쓸 값을 미리 둔다 (CONFIRMED 확정, WAITING 대기, CANCELLED 취소, COMPLETED 수료)
CREATE TABLE enrollment (
    id          BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    session_id  BIGINT      NOT NULL REFERENCES course_session (id),
    employee_id BIGINT      NOT NULL,  -- 직원 테이블은 인증 작업(D-04) 때 생긴다. FK 없음
    status      VARCHAR(20) NOT NULL,
    enrolled_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_enrollment_status
        CHECK (status IN ('CONFIRMED', 'WAITING', 'CANCELLED', 'COMPLETED'))
);

-- FR-04: 같은 회차에 진행 중인 신청은 한 사람당 하나. 취소 후 재신청은 허용
CREATE UNIQUE INDEX uk_enrollment_session_employee_active
    ON enrollment (session_id, employee_id)
    WHERE status IN ('CONFIRMED', 'WAITING');

-- NFR-02: 내 신청 내역(FR-07) 조회
CREATE INDEX idx_enrollment_employee_id ON enrollment (employee_id);
```

- 기존 회차는 신청이 없으므로 `DEFAULT 0`으로 맞다.
- 이미 적용된 `V1`은 고치지 않는다.
- FR-05의 대기 순번 컬럼(`waiting_number` 등)은 그때 V3로 더한다.

## 5. 도메인·계층 설계

### 5.1 엔티티

`course.domain.CourseSession` (변경)
- 필드 `@Column(name = "confirmed_count", nullable = false) private int confirmedCount;`
- 클래스에 `@org.hibernate.annotations.DynamicUpdate` — 변경된 컬럼만 UPDATE (5.3)
- `public void reserveSeat()`: `CLOSED`면 409 `SESSION_CLOSED`, `confirmedCount >= capacity`면 409 `SESSION_FULL`, 아니면 `confirmedCount++`.
  - 회차 행 락을 잡은 상태에서만 부른다고 Javadoc에 적는다.
- `public boolean isEnrollableOn(LocalDate today)` = `today.isBefore(startDate)` (D-13).
- `public int getRemainingSeats()` = `capacity - confirmedCount`.
- `update(...)`: `capacity < confirmedCount`면 409 (`정원을 확정 인원(n명)보다 줄일 수 없습니다`). 기존 Javadoc의 FR-04 TODO 문구를 이 동작 설명으로 바꾼다.
- FR-06에서 `releaseSeat()`를 더한다 (이번에는 만들지 않음).

`enrollment.domain.Enrollment` (신규)
- `id`, `@ManyToOne(fetch = LAZY, optional = false) @JoinColumn(name = "session_id") CourseSession session`, `Long employeeId`, `@Enumerated(STRING) EnrollmentStatus status`, `OffsetDateTime enrolledAt`
- setter 없음. 정적 팩토리 `Enrollment.confirm(CourseSession session, Long employeeId, OffsetDateTime now)` → `CONFIRMED`
- FR-05에서 `Enrollment.waiting(...)`을 더한다.

`enrollment.domain.EnrollmentStatus` (신규): `CONFIRMED, WAITING, CANCELLED, COMPLETED`

### 5.2 Repository

`course.repository.CourseSessionRepository` (신규, course 패키지)
```java
public interface CourseSessionRepository extends JpaRepository<CourseSession, Long> {
  /** NFR-01: 회차 행을 SELECT ... FOR NO KEY UPDATE로 잠근다. 3초 안에 못 얻으면 PessimisticLockingFailureException */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select s from CourseSession s where s.id = :id")
  Optional<CourseSession> findByIdForUpdate(@Param("id") Long id);
}
```
- enrollment 서비스가 이 저장소를 쓴다 (enrollment → course 참조는 허용).
- 3초 락 대기 제한은 커넥션 설정으로 건다: `spring.datasource.hikari.connection-init-sql: SET lock_timeout = '3s'` (application.yml).
  - W2 구현 중 확인 결과, JPA 힌트 `jakarta.persistence.lock.timeout`은 PostgreSQL에 적용되지 않았다 (`current_setting('lock_timeout')` = 0). 2026-11-12 개발자 결정으로 커넥션 설정으로 바꿨다 (위험 R2 해소).
  - 모든 쿼리(Flyway 포함)의 락 대기가 3초로 제한된다.

`enrollment.repository.EnrollmentRepository` (신규)
- `boolean existsBySessionIdAndEmployeeIdAndStatusIn(Long sessionId, Long employeeId, Collection<EnrollmentStatus> statuses)`

### 5.3 관리자 회차 수정과의 경합 (course 변경)

문제: `CourseCommandService`의 회차 수정은 락 없이 과정·회차를 읽는다. Hibernate 기본 UPDATE는 모든 컬럼을 쓰므로, 수정 트랜잭션이 읽은 오래된 `confirmed_count`로 신청 결과를 덮어쓸 수 있다(갱신 분실). 정원 축소 검사도 오래된 값으로 한다.

대책
1. `CourseSession`에 `@DynamicUpdate` → 수정·종료는 `confirmed_count`를 UPDATE 문에 넣지 않는다.
2. `CourseCommandService.updateSession`은 수정 전에 `courseSessionRepository.findByIdForUpdate(sessionId)`로 같은 행을 잠근 뒤 검사·수정한다 (락을 잡으면 PostgreSQL이 최신 행을 다시 읽는다).
3. 과정 종료(`close`)는 `status`만 쓰므로 락 없이 둔다. 종료 직전에 커밋된 신청은 유효하다.
4. DB CHECK `confirmed_count <= capacity`가 마지막 방어선이다.

### 5.4 Service: `enrollment.service.EnrollmentCommandService` (신규)

```java
@Service
@Transactional
public class EnrollmentCommandService {
  // CourseSessionRepository, EnrollmentRepository, Clock

  public EnrollmentResponse enroll(Long sessionId, Long employeeId) { ... }
}
```

처리 순서 (한 트랜잭션, 기본 격리 수준 READ COMMITTED)
1. `courseSessionRepository.findByIdForUpdate(sessionId)` — **트랜잭션의 첫 쿼리로 락을 잡는다.** 없으면 404.
2. `session.getStatus() == CLOSED` → 409 `SESSION_CLOSED` (`reserveSeat`보다 먼저 명시적으로 검사해 순서를 보장)
3. `!session.isEnrollableOn(LocalDate.now(clock))` → 409 `ENROLLMENT_CLOSED`
4. `existsBySessionIdAndEmployeeIdAndStatusIn(..., [CONFIRMED, WAITING])` → 409 `ALREADY_ENROLLED`
5. `session.reserveSeat()` — 정원 초과면 409 `SESSION_FULL` (FR-05: 여기서 WAITING 분기)
6. `enrollmentRepository.saveAndFlush(Enrollment.confirm(session, employeeId, OffsetDateTime.now(clock)))`
   - 유일 인덱스 위반 `DataIntegrityViolationException`은 잡아서 409 `ALREADY_ENROLLED`로 바꾼다. 락이 같은 회차 요청을 줄 세우므로 정상 흐름에서는 4에서 걸러지고, 이건 안전망이다.
7. `EnrollmentResponse.from(enrollment)` — 트랜잭션 안에서 변환
8. 커밋 시 `course_session.confirmed_count` UPDATE + `enrollment` INSERT가 함께 반영되고 락이 풀린다.

트랜잭션 경계
- 경계는 `enroll` 메서드 하나. 락은 1에서 잡아 커밋·롤백까지 유지한다. 예외(409 등)는 런타임 예외라 롤백되고 락도 풀린다.
- 락 구간에 외부 호출·알림(FR-09)을 넣지 않는다. 알림은 FR-09에서 커밋 후 이벤트로 분리한다.
- 락 순서: 신청은 회차 행 하나만 잠그므로 교착 위험이 없다. 회차 수정(5.3)도 같은 행 하나만 잠근다.

`Clock` 빈
- `common.config.ClockConfig`에 `@Bean Clock clock()` = `Clock.system(ZoneId.of("Asia/Seoul"))`. 테스트는 `Clock.fixed`로 바꿔 넣는다.
- 시간대를 서울로 고정하는 것은 D-13에 적는다.

`course.dto.SessionResponse`: `remainingSeats`를 `session.getRemainingSeats()`로 바꾸고 Javadoc의 FR-04 문구를 갱신한다. 과정 상세는 이미 회차를 같이 불러오므로 추가 쿼리가 없다 (NFR-02).

### 5.5 Controller: `enrollment.controller.EnrollmentController` (신규)

```java
@Tag(name = "Enrollment", description = "수강 신청")
@RestController
@RequestMapping("/api/v1/sessions/{sessionId}/enrollments")
public class EnrollmentController {
  @Operation(operationId = "enroll", summary = "회차에 수강 신청한다")
  @PostMapping
  public ResponseEntity<EnrollmentResponse> enroll(
      @PathVariable Long sessionId,
      // TODO(NFR-03): 인증(D-04)을 붙이면 로그인 사용자 id로 바꾸고 이 헤더를 없앤다
      @RequestHeader("X-Employee-Id") @Positive Long employeeId) { ... 201 + Location }
}
```

### 5.6 문서 갱신 (`docs/requirements.md`)
- **D-13**: 신청 정책. 시작일 전날까지 신청(서울 시간), 정원이 차면 지금은 409 `SESSION_FULL`(FR-05에서 대기 저장), 확정 인원은 `course_session.confirmed_count`로 세고 회차 행 비관적 락(커넥션 `lock_timeout` 3초, 초과 시 503) 안에서만 바꾼다, 중복 방지는 `(session_id, employee_id)` 부분 유일 인덱스(`CONFIRMED`, `WAITING`), 409 ProblemDetail의 `code` 속성 (FR-04, NFR-01)
- **D-14**: 인증 전 임시로 `X-Employee-Id` 헤더로 신청자를 받는다. 누구나 남의 id로 신청할 수 있으므로 운영 배포 전에 반드시 인증으로 바꾼다 (NFR-03)
- **D-07** 끝 문장 갱신: 남은 자리는 `정원 - 확정 인원`

## 6. 테스트 시나리오

DB 테스트는 로컬 PostgreSQL 테스트 DB(D-05, D-12). `@DisplayName`은 한국어.

### 6.1 엔티티 단위 (`CourseSessionTest` 신규, DB 없음)
| # | 시나리오 | 기대 |
|---|---|---|
| U1 | 빈 회차에 `reserveSeat()` | `confirmedCount` 1, 남은 자리 `capacity-1` |
| U2 | 정원만큼 예약 후 한 번 더 | 409 `SESSION_FULL`, 카운트 변화 없음 |
| U3 | 종료된 회차에 예약 | 409 `SESSION_CLOSED` |
| U4 | 확정 2명인 회차 정원을 1로 수정 | 409, 정원 그대로 |
| U5 | 확정 2명인 회차 정원을 2로 수정 | 성공 |
| U6 | `isEnrollableOn`: 시작일 전날 true, 당일 false, 다음날 false | |

`EnrollmentTest`: `confirm`이 `CONFIRMED`·시각·신청자를 채우는지.

### 6.2 서비스 (`EnrollmentCommandServiceTest` 신규, `@DataJpaTest` + `replace = NONE` + `@ActiveProfiles("test")`, 고정 `Clock` 주입)
| # | 시나리오 | 기대 |
|---|---|---|
| S1 | 열린 회차에 신청 | `CONFIRMED` 저장, `em.clear()` 후 회차 `confirmedCount` 1 |
| S2 | 없는 회차 | 404 |
| S3 | 종료된 회차 | 409 `SESSION_CLOSED`, 신청 행 없음 |
| S4 | 오늘 = 시작일 / 오늘 = 시작일 다음날 | 409 `ENROLLMENT_CLOSED` |
| S5 | 오늘 = 시작일 전날 | 성공 |
| S6 | 같은 사람이 같은 회차에 두 번 | 두 번째 409 `ALREADY_ENROLLED`, 카운트 1 |
| S7 | 같은 사람이 같은 과정의 다른 회차에 신청 | 성공 (중복 기준은 회차) |
| S8 | 정원 1 회차에 두 사람 | 두 번째 409 `SESSION_FULL` |
| S9 | 정원 마감 + 이미 신청한 사람이 다시 신청 | 409 `ALREADY_ENROLLED` (검사 순서) |
| S10 | `CANCELLED` 행을 직접 넣어 둔 뒤 같은 사람이 신청 | 성공 (부분 인덱스 조건) |
| S11 | 같은 회차·사람의 `CONFIRMED` 행 두 개를 `em.persist` + `flush` | 유일 인덱스 위반 예외 (DB 제약 자체 검증) |
| S12 | `confirmed_count > capacity`가 되도록 네이티브 UPDATE | CHECK 위반 예외 |

### 6.3 컨트롤러 (`EnrollmentControllerTest` 신규, `@WebMvcTest` + `MockMvcTester` + `@MockitoBean`)
| # | 시나리오 | 기대 |
|---|---|---|
| C1 | 정상 | 201, `Location`, JSON 필드 |
| C2 | `X-Employee-Id` 없음 / `abc` / `0` | 400 ProblemDetail, `verifyNoInteractions(service)` |
| C3 | 서비스가 `NotFoundException` | 404 ProblemDetail |
| C4 | 서비스가 `ConflictException("SESSION_FULL", ...)` | 409, 본문 `code`=`SESSION_FULL` |
| C5 | 서비스가 `CannotAcquireLockException` | 503, `code`=`LOCK_TIMEOUT` |

`GlobalExceptionHandler`: code 없는 기존 `ConflictException`은 `code` 속성이 없는지 (기존 `CourseAdminControllerTest`가 깨지지 않는지 포함).

### 6.4 course 회귀
- `CourseQueryServiceTest`: 확정 1명인 회차의 상세 `remainingSeats` = `capacity - 1`
- `CourseCommandServiceTest`: 확정 인원보다 정원을 줄이면 409, 수정 후 `confirmed_count`가 바뀌지 않음

### 6.5 동시성 (`EnrollmentConcurrencyTest` 신규, NFR-01)

환경 (D-12)
- `@SpringBootTest(webEnvironment = NONE)` + `@ActiveProfiles("test")`. 테스트 트랜잭션 롤백을 쓰지 않는다.
- 준비 데이터는 `TransactionTemplate`으로 커밋한다. 과정 제목을 `CONCURRENCY-TEST-<UUID>`로 구분하고 `@AfterEach`에서 그 과정의 enrollment → session → course 순으로 지운다.
- `@TestPropertySource(properties = "spring.datasource.hikari.maximum-pool-size=30")`. 스레드 100, 풀 30. PostgreSQL 기본 `max_connections`(100)를 넘지 않게 한다. 락 대기는 최대 29개라 3초 타임아웃에 걸리지 않는 것을 확인한다.
- `ExecutorService`(100) + `CountDownLatch ready/start/done`로 동시에 출발시킨다. 각 결과(성공 / code별 409 / 그 외 예외)를 `ConcurrentHashMap`으로 센다. `done.await(30, SECONDS)` 타임아웃은 실패로 본다.

| # | 시나리오 | 기대 |
|---|---|---|
| T1 | 정원 1, 서로 다른 100명 동시 신청 | 성공 1, `SESSION_FULL` 99, 그 외 예외 0. DB: `confirmed_count` 1, `CONFIRMED` 행 1 |
| T2 | 정원 10, 서로 다른 100명 | 성공 10, `SESSION_FULL` 90, `confirmed_count` 10, 행 10 |
| T3 | 정원 10, **같은 사람** 20스레드 | 성공 1, `ALREADY_ENROLLED` 19, 행 1, 카운트 1 |
| T4 (회귀 확인용) | 정원 1, 100명 동시 신청 중 관리자가 같은 회차 장소를 수정 | 끝난 뒤 `confirmed_count` = `CONFIRMED` 행 수 (갱신 분실 없음) |

- 락이 실제로 효과가 있는지 보기 위해, 구현 중 한 번 `findByIdForUpdate`를 일반 `findById`로 바꿔 T1이 실패(정원 초과 또는 CHECK 위반)하는 것을 확인하고 되돌린다. 이 확인은 PR 설명에 적는다 (커밋하지 않음).

### 6.6 기타
- `ArchitectureTest`는 그대로 통과해야 한다 (enrollment → course 허용, course → enrollment 없음).
- `./gradlew check`: 서비스 패키지 커버리지 70%(`enrollment.service` 포함).

## 7. 위험

| ID | 위험 | 대응 |
|---|---|---|
| R1 | 카운터와 실제 `CONFIRMED` 행 수가 어긋남 | 카운터는 `reserveSeat()`(FR-06에서 `releaseSeat()`)로만 바꾸고 항상 신청 행 변경과 같은 트랜잭션. T1~T4에서 둘을 비교 |
| R2 | 락 타임아웃 힌트가 PostgreSQL에서 적용되지 않음 | **확인됨(W2).** Hikari `connection-init-sql: SET lock_timeout = '3s'`로 바꿨고 `current_setting('lock_timeout')` 테스트로 검증한다 |
| R3 | 관리자 수정이 카운터를 덮어씀 | 5.3 (`@DynamicUpdate` + 수정 시 락) + DB CHECK, T4 |
| R4 | 인기 회차에 요청이 몰리면 한 행 락에 줄을 섬 | 락 구간을 짧게(외부 호출 없음). 3초 넘으면 503. 사내 규모에서는 충분하다고 보고, 문제가 되면 원자적 `UPDATE ... SET confirmed_count = confirmed_count + 1 WHERE confirmed_count < capacity`로 바꾼다 |
| R5 | `X-Employee-Id`로 남의 이름으로 신청 가능 | D-14에 명시, Controller TODO(NFR-03). 운영 배포 전 인증 필수 |
| R6 | 동시성 테스트 데이터가 다른 테스트와 섞임 | 전용 제목 + `@AfterEach` 정리 (D-12) |

## 8. 변경 파일 예상 (구현계획에서 작업 단위로 나눈다)

- 신규: `V2__create_enrollment.sql`, `enrollment/{domain/Enrollment, EnrollmentStatus, EnrollmentErrorCode}`, `enrollment/repository/EnrollmentRepository`, `enrollment/service/EnrollmentCommandService`, `enrollment/dto/EnrollmentResponse`, `enrollment/controller/EnrollmentController`, `course/repository/CourseSessionRepository`, `course/domain/CourseSessionErrorCode`, `common/config/ClockConfig`, 테스트 6개
- 변경: `CourseSession`, `CourseCommandService`, `SessionResponse`, `ConflictException`, `GlobalExceptionHandler`, `docs/requirements.md`(D-07, D-13, D-14)
- 프론트: `npm run generate:api`로 `packages/api-client` 재생성 (화면 변경 없음)

여러 계층·10개 넘는 파일에 걸치므로 (CLAUDE.md 절차 5) 구현계획 승인 때 작업 분할을 함께 확인받는다.
