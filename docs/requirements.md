# EduHub 요구사항

## 개요
임직원이 사내 교육과정을 조회·신청하고, 정원이 차면 대기자로 등록되는 시스템.
- 사용자: 임직원(수강생), 교육 담당자(관리자)

## 기술 스택
- 백엔드: Java 21, Spring Boot 3, Spring Data JPA, Flyway, springdoc-openapi, PostgreSQL
- 프론트엔드: React 18 + TypeScript, Module Federation(shell, course-mfe, enrollment-mfe), MUI, Axios
- 빌드: Gradle(Kotlin DSL), npm workspaces

## 3-3. 기능 요구사항

| ID | 요구사항 | 사용자 | 우선순위 | 주차 |
|---|---|---|---|---|
| FR-01 | 교육과정 목록을 조회하고 제목·분류로 검색한다 (페이지 단위) | 임직원 | 필수 | 2 |
| FR-02 | 과정 상세와 회차(일정, 장소, 정원, 남은 자리)를 조회한다 | 임직원 | 필수 | 2 |
| FR-03 | 관리자는 과정과 회차를 등록·수정·종료한다 | 관리자 | 필수 | 2 |
| FR-04 | 회차에 수강 신청한다. 같은 회차에 중복 신청할 수 없다 | 임직원 | 필수 | 3 |
| FR-05 | 정원이 차면 대기자로 등록되고 대기 순번을 알려 준다 | 임직원 | 필수 | 3 |
| FR-06 | 신청을 취소하면 대기 1순위가 자동으로 신청 확정된다 | 임직원 | 필수 | 3 |
| FR-07 | 내 신청 내역(확정, 대기, 취소, 수료)을 조회한다 | 임직원 | 필수 | 4 |
| FR-08 | 관리자는 회차별 신청자·대기자 명단을 보고 수료 처리한다 | 관리자 | 보통 | 4 |
| FR-09 | 신청 확정·대기 승급 시 알림을 남긴다 (처음에는 로그·DB 기록) | 임직원 | 선택 | 5 |

---

## 3-4. 비기능 요구사항

| ID | 분류 | 요구사항 | 확인 방법 |
|---|---|---|---|
| NFR-01 | **정합성** | 동시에 100명이 마지막 1자리에 신청해도 정원을 넘지 않는다 | 동시성 테스트 |
| NFR-02 | **성능** | 과정 목록 API는 데이터 1만 건에서 응답 300ms 이내, N+1 쿼리 없음 | 쿼리 로그, 성능 테스트 |
| NFR-03 | **보안** | 로그인한 사용자만 신청 가능, 본인 신청만 취소 가능, 비밀 정보는 저장소에 두지 않음 | 테스트, 비밀 검사 |
| NFR-04 | **API 계약** | 모든 API는 OpenAPI 문서가 있고, 프론트 클라이언트는 스펙에서 생성한다 | Swagger UI, 생성 스크립트 |
| NFR-05 | **품질** | 서비스 계층 테스트 커버리지 70% 이상, CI에서 빌드·테스트·포맷 검사 | CI 결과 |
| NFR-06 | **운영성** | 개발·테스트·운영 설정 분리, 사람이 직접 실행할 수 있는 빌드·배포·롤백 절차 문서 | 런북, 핫픽스 훈련 |
| NFR-07 | **유지보수성** | 도메인별 패키지(course, enrollment), 계층 규칙 준수, 화면은 MFE로 분리 | 리뷰, 아키텍처 테스트 |
| NFR-08 | **이해도** | 팀원 누구나 AI 없이 구조와 핵심 파일의 역할을 설명할 수 있다 | 발표 시 확인 |

## 결정 사항
- D-01: 신청 취소는 회차 시작 1일 전까지 가능하다 (FR-06)
- D-02: 대기 인원은 정원의 50%까지 받는다 (FR-05)
- D-03: 수료 처리는 관리자만 한다 (FR-08)
- D-04: 인증은 자체 로그인(아이디·비밀번호) + 서버 세션 쿠키 방식, 역할은 USER/ADMIN 두 가지. 회원가입은 범위 밖이며 계정은 시드 데이터로 넣는다. 사내 SSO 도입 시 OIDC로 교체할 수 있게 인증 설정을 분리한다 (NFR-03)
- D-05: 개발 DB 접속 정보는 `.env`의 `POSTGRES_USER`/`POSTGRES_PASSWORD`/`POSTGRES_DB`이고 `localhost:5432`에 붙는다. 로컬 PostgreSQL이나 `docker-compose.yml`의 postgres:16 중 하나를 쓴다. 테스트 DB는 Testcontainers 대신 로컬 PostgreSQL의 테스트용 DB(`TEST_DB_*`)를 쓴다 (NFR-06)
- D-06: 과정과 회차의 상태는 `OPEN`(모집 중), `CLOSED`(종료) 두 가지다. 상태는 엔티티의 `close()` 같은 메서드로만 바꾼다 (FR-03)
- D-07: 과정 목록은 기본 20건씩 `id` 내림차순으로 돌려주고, `CLOSED` 과정과 회차도 포함해 `status`로 구분한다. 남은 자리는 정원 - 확정 인원(`confirmed_count`)이다 (FR-04에서 갱신) (FR-01, FR-02)
- D-08: 프론트 개발 서버(3001)는 CORS 설정 대신 Vite 프록시로 `/api` 요청을 백엔드(8080)에 넘긴다. 운영 배포 방식은 6주차 MFE 구성 때 다시 정한다. 과정 목록의 분류 선택지는 분류 API가 생기기 전까지 화면에 고정한다 (FR-01, NFR-04)
- D-09: course-mfe 안의 화면 전환(목록 → 상세)은 라우터 없이 선택한 과정 id 상태로 한다. 목록은 숨기기만 하므로 상세에서 돌아와도 검색어·분류·페이지가 유지된다. URL 라우팅은 6주차 shell 구성 때 shell 라우터와 함께 정한다. 상세의 회차는 시작일 순으로 보여 주고, 모집 중인데 남은 자리가 0이면 '마감'으로 표시한다 (FR-02, NFR-07)
- D-10: 관리자 API는 `/api/v1/admin/courses` 아래에 두고(등록 `POST`, 수정 `PUT`, 종료 `POST .../close`), 목록·상세 조회는 임직원 API를 같이 쓴다. 과정을 종료하면 모집 중인 회차도 함께 종료된다. 종료된 과정·회차는 수정하거나 회차를 추가할 수 없고 다시 열 수 없다(409 ProblemDetail). 이미 종료된 것을 다시 종료해도 오류가 아니다. 회차 정원은 1~1000명이다. ADMIN 권한 검사(D-04)는 인증을 붙일 때 `/api/v1/admin/**` 경로 규칙으로 걸고, 그 전까지 관리 화면은 course-mfe의 '과정 관리' 탭으로 누구나 열 수 있다 (FR-03, NFR-03)
- D-11: Claude Code 팀 권한은 `.claude/settings.json`으로 공유한다 (JSON이라 주석을 달 수 없어 근거는 여기에 둔다).
  - allow: 테스트·검사·포맷·빌드(`./gradlew test|check|spotlessApply|spotlessCheck|build`, `npm test`, `npm run test|typecheck|build|lint`), API 클라이언트 생성(`npm run generate:api`), 읽기 전용 git(`status`, `diff`, `log`, `show`)
  - ask: `git push`, `npm install`, `docker`
  - deny: `.env`와 `.env.*`의 읽기·수정(하위 폴더와 워크트리 사본 포함, `.env.example`은 `!` 예외로 허용), `~/.ssh`, 운영 설정 `application-prod.yml` 읽기, 강제 푸시(`--force`, `-f`가 어느 위치에 있든), `main` 직접 푸시, DB 초기화·삭제(`./gradlew flywayClean`, `docker compose down -v`, `docker volume rm`), 원격 접속(`ssh`), DB 직접 접속(`psql`)
  - `psql`을 막으므로 로컬 DB 준비(`psql -U postgres -f scripts/init-local-db.sql`)와 DB 직접 조회는 사람이 한다
  - Windows에서는 Bash 규칙이 PowerShell 도구에 적용되지 않으므로 같은 규칙을 `PowerShell(...)`로도 둔다 (Gradle은 `.\gradlew`)
  - 개인 설정(기본 모드, 로컬 서버 명령)은 `.claude/settings.local.json`, 워크트리(`.claude/worktrees/`)와 개인 경로가 들어가는 `.claude/launch.json`은 커밋하지 않는다
  - 회사 공통 금지(bypass 모드 금지 등)는 관리 설정 몫이며 이 저장소에서 정하지 않는다 (NFR-03)
- D-12: 동시성 테스트(NFR-01)도 Testcontainers 대신 D-05의 로컬 PostgreSQL 테스트 DB(`TEST_DB_*`)에서 돌린다. 실제 PostgreSQL이라 행 잠금·격리 수준 동작은 같고, 개발 PC에 Docker가 없어도 된다. 4회차 자료의 "Docker Desktop + Testcontainers" 준비는 이 저장소에서는 따르지 않는다.
  - 동시성 테스트는 여러 스레드가 같은 데이터를 봐야 하므로 `@DataJpaTest`의 테스트 트랜잭션 롤백을 쓸 수 없다. 데이터를 커밋해서 준비하고, 테스트가 끝나면 직접 지운다 (다른 테스트와 겹치지 않게 테스트 전용 제목·id로 구분)
  - 커넥션 풀이 동시 요청 수보다 작으면 대기만 길어지고 경합이 약해지므로, 테스트는 풀 크기와 스레드 수를 함께 정한다
  - CI를 붙일 때는 CI의 PostgreSQL 서비스 컨테이너를 테스트 DB로 쓴다. 그때 Testcontainers로 바꿀지 다시 정한다 (NFR-01, NFR-05, NFR-06)
- D-13: 수강 신청 정책. 시작일 전날까지 신청할 수 있고(`CourseSession.isEnrollableOn`, 기준 시각은 `ClockConfig`의 `Asia/Seoul` Clock), 정원이 차면 지금은 409 `SESSION_FULL`로 거절한다(FR-05에서 대기 저장). 확정 인원은 `course_session.confirmed_count`로 세고 회차 행 비관적 락 안에서만 바꾼다. 락 대기는 hikari `connection-init-sql: SET lock_timeout = '3s'`로 3초로 제한하고, 초과하면 503 `LOCK_TIMEOUT`이다. 중복 방지는 `(session_id, employee_id)` 부분 유일 인덱스(`CONFIRMED`, `WAITING`)로 보장하며 중복이면 409 `ALREADY_ENROLLED`이다. 409 ProblemDetail에는 `code` 속성(`SESSION_CLOSED`, `ENROLLMENT_CLOSED`, `ALREADY_ENROLLED`, `SESSION_FULL`)을 담는다 (FR-04, NFR-01)
- D-14: 인증 전 임시로 `X-Employee-Id` 헤더로 신청자를 받는다. 누구나 남의 id로 신청할 수 있으므로 운영 배포 전에 반드시 인증으로 바꾼다 (NFR-03)
- D-15: 인증은 D-04의 서버 세션 쿠키 대신 **JWT(Bearer) + 상태 없는 서버(STATELESS)**로 바꾼다. 6주차에 여러 앱(MFE)이 같은 API를 부르므로 요청마다 `Authorization` 헤더 하나로 확인한다. 역할은 `EMPLOYEE`/`ADMIN`(D-04의 USER는 EMPLOYEE). D-14의 임시 헤더 `X-Employee-Id`는 없앤다 (NFR-03)
  - 로그인: `POST /api/auth/login {employeeNo, password}` → `{accessToken, expiresIn, user}`. 사번이 없든 비밀번호가 틀리든 같은 401(같은 메시지, 없는 사번도 해시 비교). 비밀번호는 BCrypt. 현재 사용자는 `GET /api/me`. 회원가입·비밀번호 변경·리프레시 토큰은 범위 밖(만료되면 다시 로그인)
  - 토큰: HS256, 만료 60분, `sub`=사원 id, `role` 클레임. 비밀키는 환경 변수 `EDUHUB_JWT_SECRET`(32바이트 이상, 짧으면 기동 실패)로만 받고 저장소에 두지 않는다. 테스트 프로필만 테스트 전용 값을 `application-test.yml`에 둔다
  - 발급·검증은 Spring Security 리소스 서버(`JwtEncoder`/`JwtDecoder`)를 쓰고 토큰을 직접 파싱하는 필터를 만들지 않는다. 컨트롤러는 사용자를 `CurrentUser.from(jwt)`로만 꺼낸다(요청 값의 사원 id를 믿지 않는다)
  - 권한(`SecurityConfig`): 공개 = 로그인, `GET /api/v1/courses/**`, `GET /api/health`, OpenAPI 문서. ADMIN = `/api/v1/admin/**`(FR-03, D-10), GET 외 `/api/v1/courses/**`, `/api/admin/**`(FR-08). 나머지는 로그인 필요. CSRF 끔(쿠키를 쓰지 않음), 401·403도 ProblemDetail
  - 계정 테이블은 `employee`(V3). dev 프로필에서만 개발용 계정 3개(E1001 김사원, E1002 이사원, A0001 박관리)를 만들고, 공통 비밀번호는 환경 변수 `EDUHUB_DEV_PASSWORD`(비우면 만들지 않음). `enrollment.employee_id` FK는 인증 전 임시 id 데이터 때문에 아직 걸지 않는다
  - 남의 신청 취소는 404(존재를 숨김)로 한다 (D-18에서 구현)
- D-16: 수료 처리 규칙 (FR-08, D-03). 회차 시작일(서울 날짜) 당일부터 처리할 수 있고 그 전이면 409 `SESSION_NOT_STARTED`. 여러 명을 한 번에 처리할 때 확정(`CONFIRMED`)인 사람만 수료(`COMPLETED`)로 바꾸고, 나머지는 처리하지 않고 사유(대기 중·취소됨·이미 수료·신청 없음)를 돌려준다(일부 실패도 200). 빈 목록은 400. 명단은 확정자(수료 포함, 신청순)와 대기자(대기 순번 순)를 사번·이름·부서와 함께 보여 준다. 내 신청 내역(FR-07)은 페이지 없이 최근 신청순 전체이며, 대기 순번은 저장하지 않고 조회 때 계산한다
- D-17: 5주차 화면은 course-mfe 하나의 앱에 로그인과 나머지 화면을 붙이고, 화면 전환은 D-09의 상태 방식 대신 React Router 경로로 한다 (`/login`, `/courses`, `/courses/:courseId`, `/my/enrollments`, `/admin/courses`, `/admin/sessions/:sessionId/roster`). 6주차 분리를 위해 폴더를 갈 곳별로 나눈다(`auth/`→shell, `pages/`→course-mfe, `enrollment/`→enrollment-mfe). 과정 상세는 신청을 직접 알지 않고 `sessionAction`으로 신청 버튼·명단 링크를 받는다 (NFR-03, NFR-07)
  - 토큰 처리는 `src/api/http.ts`의 Axios 인스턴스 하나에서 한다. 토큰은 localStorage(`eduhub.accessToken`, `eduhub.user`)에 두고, 요청마다 Bearer를 붙인다. 401이면 토큰을 지우고 `eduhub:unauthorized` 신호를 보내 로그인 화면으로 보낸다(로그인 요청 자체의 401은 제외, 이미 로그인 화면이면 원래 가려던 곳을 덮지 않음). 403은 로그아웃하지 않는다
  - 생성된 `*Api`는 `src/api`에서만 `new XxxApi(configuration, undefined, http)`로 만들고, 화면은 훅(`src/hooks`)을 거친다. 화면의 권한 검사(`RequireAuth`)는 안내용이고 실제 권한은 백엔드가 막는다
  - 목록으로 돌아오면 검색어·페이지가 초기화된다(D-09의 유지 동작은 6주차 shell 라우팅 때 다시 정한다). 테스트는 3회차 결정대로 Jest를 쓴다. `npm run preview`도 `/api` 프록시를 쓴다
  - 내 신청 내역의 확정·대기 줄에는 취소 버튼(확인 후 취소)이 있고, 신청 결과는 "대기 N번으로 등록되었습니다"로 안내한다 (D-18)
- D-18: 대기와 취소 (FR-05, FR-06, D-01, D-02). D-13의 "정원이 차면 409 SESSION_FULL"을 바꾼다
  - 정원이 차면 대기(`WAITING`)로 받는다. 대기 상한은 정원의 50%이고 소수점은 올림이다(정원 1명이면 대기 1명, 3명이면 2명). 대기 인원은 회차 행 락 안에서 세므로 동시에 와도 넘지 않는다. 대기까지 차면 409 `SESSION_FULL`(code는 그대로, 뜻은 "정원과 대기 모두 참"). 신청 응답에 `waitingNo`를 준다
  - 취소는 `DELETE /api/v1/enrollments/{id}`(204). 본인 신청만 취소할 수 있고 남의 신청·없는 신청은 404(D-15). 회차 시작일 전날까지만 취소할 수 있고(409 `CANCEL_CLOSED`), 이미 취소·수료한 신청은 409 `NOT_CANCELLABLE`
  - 확정을 취소하면 대기 1순위(먼저 신청한 순, 같은 시각이면 id 순)가 자동으로 확정되고 좌석 수는 그대로다. 대기자가 없으면 좌석을 돌려준다. 신청과 같은 순서로 회차 행 락을 먼저 잡는다 (NFR-01)
  - 대기 순번은 저장하지 않고 조회 때 계산한다(D-16). 취소 후 같은 회차에 다시 신청할 수 있다(부분 유일 인덱스, D-13)
- D-19: 알림 기록 (FR-09). 신청이 바로 확정되거나 대기자가 확정으로 승급하면(D-18) 알림을 `notification` 테이블(V4)과 INFO 로그로 남긴다. 대기 등록은 알리지 않는다. 메일·메신저 발송은 범위 밖이다
  - 신청 서비스는 `EnrollmentConfirmedEvent(enrollmentId, employeeId, sessionId, reason=APPLIED|PROMOTED)`만 발행하고, `notification` 패키지의 리스너가 `@TransactionalEventListener(AFTER_COMMIT)` + `@Transactional(REQUIRES_NEW)`로 커밋 뒤 새 트랜잭션에서 기록한다. 롤백된 신청에는 알림이 남지 않고, 회차 락 구간(NFR-01)도 늘지 않는다
  - 알림 실패는 신청에 영향을 주지 않는다. 신청은 이미 커밋됐고 리스너 예외는 스프링이 로그만 남긴다(알림 유실 가능, 재시도는 발송 기능을 붙일 때 정한다)
  - 로그와 알림 행에는 id만 남기고 이름·연락처는 넣지 않는다. 의존 방향은 notification → enrollment(이벤트)뿐이고 course·enrollment는 notification을 참조하지 않는다(ArchUnit)
- D-20: 한 주소 배포 구성 (6주차 Step 4). 세 MFE의 빌드 결과는 jar 밖 화면 폴더에 앱별로 둔다: `shell/`, `mfe/course/`, `mfe/enrollment/`. 같은 주소 아래 `/`·`/assets`는 shell, `/mfe/<이름>/`은 remote, `/api`는 백엔드
  - 운영은 웹 서버(nginx 등)가 화면 폴더와 `/api` 전달을 맡는다. 실습·스테이징은 Spring Boot가 `eduhub.web-root`(기본 `../run/web`, 환경 변수 `EDUHUB_WEB_ROOT`, 빈 값이면 끔)를 서비스한다(`common.web.FrontendResourceConfig`, 새로고침은 `SpaForwardController`). 화면 파일은 jar에 넣지 않는다
  - 캐시: `index.html`·`remoteEntry.js`는 `no-cache`, 해시 이름의 `assets/`는 1년 `immutable`. 화면 파일은 로그인 없이 받고, 보호는 `/api`에서 한다
  - 빌드는 `npm run build:deploy`(`--mode deploy`: remote `base`가 `/mfe/<이름>/`, shell은 remote를 같은 서버 경로에서 받음). 배포·롤백은 `scripts/deploy-frontend.ps1`(`.sh`): 옆 폴더(`.new`)에 복사한 뒤 이름만 바꿔 교체하고 직전 버전은 `.prev`로 한 단계 보관. 앱마다 따로 배포한다
- D-21: 스테이징 배포는 사람 승인 뒤에만 한다 (7주차 Step 7). `main` 병합(또는 수동 실행)이면 GitHub 클라우드 러너(`ubuntu-latest`)에서 **한 번만 빌드**해 결과물(`eduhub-<커밋 SHA 12자리>.jar`, `frontend-<앱>`, 30일)로 올리고, 배포 잡은 GitHub Environment `staging`(필수 승인자, 비밀 값)의 승인을 받은 뒤 스테이징 PC의 self-hosted runner(이름표 `eduhub-staging`)에서만 돈다 (NFR-03, NFR-05, NFR-06)
  - 워크플로우: `deploy-backend.yml`(`backend/**`), `deploy-frontend.yml`(`frontend/**`, 바뀐 앱만, remote 먼저 shell 마지막, 공통 파일이 바뀌면 셋 다), `runner-check.yml`(수동, 러너 준비 확인). 권한은 `contents: read`, `concurrency`로 한 번에 하나(중간 취소 없음), `pull_request` 트리거 없음. 입력·비밀 값은 `run:`에 직접 넣지 않고 `env`로 넘기며 `run:` 안의 문자열은 영어로 쓴다(Windows PowerShell 5.1)
  - 백엔드는 작업 스케줄러 작업 `EduHubBackend`(`scripts/register-backend-task.ps1`로 사람이 한 번 등록)가 `<BACKEND_ROOT>\current.jar`를 staging 프로필로 실행한다. `scripts/deploy-backend.ps1`(`.sh`는 같은 순서의 시험판)은 `releases\`에 최근 5개(+현재·직전)를 보관하고, `/api/health`가 응답하지 않으면 이전 jar와 이전 설정으로 자동 복구한다. 롤백은 한 단계(`-Rollback`), 더 이전은 `-Version`이며 둘 다 다시 빌드하지 않는다
  - staging 시크릿(`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `EDUHUB_JWT_SECRET`)과 `EDUHUB_WEB_ROOT`는 배포 스크립트가 스테이징 PC의 `<BACKEND_ROOT>\config\application.properties`(BOM 없는 UTF-8)로 쓴다. JWT 키는 `scripts/new-jwt-secret.ps1`로 새로 만든 값만 쓴다. 한글이 든 `.ps1`은 BOM 있는 UTF-8로 저장하고 실행 메시지는 영어로 쓴다
  - 운영(production) 배포, Docker는 범위 밖이다. 배포·롤백 절차는 `docs/runbook.md`이며, 워크플로우·스크립트를 바꾸는 PR에서 런북도 같이 고친다. Claude Code는 배포·롤백을 실행하지 않는다(`.claude/settings.json`의 deny 규칙과 승인 게이트)
- D-22: 사내 공통 모듈 corp-common 적용 (7주차). `libs/corp-common`을 Gradle composite build(`includeBuild`)로 연결하고 `CurrentUser`는 공통 모듈 것을 쓴다. 새 API는 `ApiResponse`·`BizException(ErrorCode)`를 쓰고 `CorpRulesTest`(ArchUnit)가 강제한다. 기존 API는 프론트 계약(MFE가 읽는 JSON)과 NFR-04의 ProblemDetail 오류 형식을 바꾸게 되므로 `FreezingArchRule`로 위반을 동결하고, 전환은 백엔드·api-client 재생성·화면 수정을 함께 하는 별도 PR로 한다
