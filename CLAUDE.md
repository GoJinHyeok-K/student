# CLAUDE.md

이 파일은 저장소 전체에 적용되는 Claude Code(claude.ai/code) 작업 규칙이다. 폴더별 규칙은 `backend/CLAUDE.md`, `frontend/CLAUDE.md`에 있다.

# EduHub 작업 규칙

사내 교육과정 조회·수강 신청 시스템.
백엔드는 Spring Boot 3.5(Java 21), 프론트엔드는 React + Module Federation(shell + remote 2개).

## 디렉터리 지도
- `backend/`: Spring Boot API 서버 (규칙: `backend/CLAUDE.md`)
- `frontend/`: React 프론트엔드, npm workspaces (규칙: `frontend/CLAUDE.md`)
  - `frontend/packages/api-client`: OpenAPI 생성 클라이언트(`src/generated`, 직접 고치지 않는다) + 토큰 처리·API 인스턴스
  - `frontend/apps/shell`: host, 레이아웃·로그인·라우팅, 포트 3000
  - `frontend/apps/course-mfe`: remote, 과정 화면, 포트 3001
  - `frontend/apps/enrollment-mfe`: remote, 신청 화면, 포트 3002
- `docs/requirements.md`: 요구사항(FR-xx, NFR-xx)과 결정 사항(D-xx)
- `scripts/init-local-db.sql`: 로컬 DB 준비 스크립트
- `docker-compose.yml`: 개발용 PostgreSQL 16
- `.env.example`: 환경 변수 이름 목록 (실제 값은 `.env`)

## 실행 명령
Gradle 명령은 `backend/`에서 실행한다 (PowerShell은 `.\gradlew`).
- 로컬 DB 준비: `psql -U postgres -f scripts/init-local-db.sql` (eduhub 계정, eduhub / eduhub_test DB 생성)
- Docker로 개발 DB 실행: 저장소 루트에서 `docker compose up -d` (로컬 PostgreSQL과 같은 5432 포트, D-05)
- 빌드·테스트: `./gradlew test`
- 전체 검사(포맷, 커버리지 포함): `./gradlew check`
- 실행: `./gradlew bootRun` (기본 프로필 dev) → `http://localhost:8080/api/health`, `/swagger-ui.html`, `/api-docs`
- 프론트(`frontend/`에서): `npm install`, `npm run generate:api`(백엔드를 띄운 상태에서), `npm run dev:course`·`dev:enrollment`·`dev:shell` → `http://localhost:3000`, `npm test`

## 공통 규칙
### 기준 문서
- 요구사항은 `docs/requirements.md`를 기준으로 한다 (FR-xx, NFR-xx, 결정 사항 D-xx)
- 새로 정한 규칙이나 정책은 `docs/requirements.md`의 결정 사항에 D-xx로 추가한다
- 설정·빌드 파일의 주석은 관련 NFR 번호를 단다 (예: `# NFR-02: ...`). 새 설정도 같은 방식을 따른다

### 커밋
- 커밋 메시지는 Conventional Commits 형식을 쓴다 (예: `feat(backend): ...`, `docs: ...`, `build(backend): ...`)
### 브랜치
- `main`에 직접 커밋하지 않는다. 작업 브랜치에서 커밋하고 PR로 합친다
- 브랜치 이름은 `<종류>/<설명>` 형식이다 (예: `feature/week1-skeleton`, `chore/claude-md-split`)

### 비밀 정보
- 비밀 정보는 코드와 설정 파일에 쓰지 않는다. 환경 변수와 `.env`(커밋 금지)만 사용한다
- 새 환경 변수를 추가하면 `.env.example`에 이름만 추가한다

## 개발 진행 절차 (기능 단위)
1. 시작: /fr-start <요구사항ID> → 설계명세(docs/design/) → 개발자 승인 → 구현계획(docs/plans/) → 개발자 승인
2. 구현: 계획의 작업마다 implementer에게 맡기고, 끝나면 reviewer로 검토한다
   - 심각·경고는 implementer에게 수정시킨다. 수정·재검토는 최대 2회, 넘으면 개발자에게 보고한다
3. 최종 검토: 모든 작업이 끝나면 critical-reviewer에게 설계명세 + 전체 diff + 1차 검토 결과를 넘긴다
4. 서브에이전트를 호출할 때 model은 지정하지 않는다 (정의 파일의 model을 따른다)
5. 3개 이상 파일·여러 계층에 걸친 작업이나 diff 1,000줄 이상은 개발자에게 알리고 지시를 받는다
6. 수량 변경(정원, 대기 순번)에는 반드시 락, 중복 방지는 DB 유일 제약으로 보장한다

### 공정 문구
- 내가 "총" 이라고 하면 "멍"이라고 답변한다.

## 자동화 (훅)
- 파일 수정 시 자동 포맷, 보호 파일·위험 명령은 훅이 차단한다. 차단 메시지의 안내를 따른다
- `*Controller.java`를 고쳤을 때 @Operation이 빠진 API 메서드가 있으면 훅이 알려 준다. 알려 준 메서드에 @Operation을 단다 (NFR-04)
- 세션을 시작하면 훅이 현재 브랜치·최근 커밋·워크트리를 알려 준다

## MCP
- `eduhub-db`: 개발 DB 범용 조회(읽기 전용 계정). 결과는 "건수만", "5건만"처럼 작게 요청한다
- `eduhub-tools`(`tools/eduhub-mcp`): 회차 현황, 사원별 신청 내역처럼 정해진 질문만 답하는 전용 도구. 가능하면 이쪽을 먼저 쓴다
