# frontend/CLAUDE.md

React 18 + TypeScript + Vite, Module Federation(`@module-federation/vite`) 프론트엔드. 저장소 공통 규칙은 루트 `CLAUDE.md`를 따른다.

## 구조 (6주차 MFE 분리)
- `apps/shell` (host, 3000): 레이아웃, MUI 테마, 라우팅, 로그인 상태(`AuthContext`, `RequireAuth`, `LoginPage`). 업무 화면을 직접 만들지 않고 remote를 `React.lazy`로 불러와 조립한다
- `apps/course-mfe` (remote, 3001): 과정 목록·상세·관리 (FR-01~03). 노출: `CourseListPage`, `CourseDetailPage`, `AdminCoursePage`
- `apps/enrollment-mfe` (remote, 3002): 신청 버튼, 내 신청 내역, 명단·수료 (FR-04~08). 노출: `EnrollButton`, `MyEnrollmentsPage`, `RosterPage`
- `packages/api-client`: `src/generated/`(OpenAPI 생성 코드, 직접 고치지 않음) + `src/auth.ts`(토큰 보관·첨부, 401 처리) + `src/index.ts`(API 인스턴스)
- `mf-shared.ts`: 모든 앱이 같이 쓰는 Federation `shared` 설정과 `/api` 프록시

## 반드시 지키는 경계 4가지
1. **공유 의존성**: react, react-dom, react-router-dom, @mui/material, @emotion/react, @eduhub/api-client는 `mf-shared.ts`의 singleton 설정만 쓴다. 앱마다 따로 적거나 버전 범위를 다르게 두지 않는다
2. **테마**: 테마(`ThemeProvider`, `CssBaseline`)는 shell의 `theme.ts` 한 곳에서만. remote는 `ThemeProvider`를 만들지 않는다
3. **API 계약**: 모든 API 호출은 `@eduhub/api-client`의 인스턴스로. URL·`localhost:8080`을 코드에 직접 쓰지 않는다. `generated/`는 `npm run generate:api`로만 바꾼다
4. **모듈 경계**: remote끼리 직접 import하지 않고, remote는 shell 파일(`AuthContext` 등)을 import하지 않는다. 두 remote를 한 화면에 함께 쓰면 shell이 슬롯(prop)으로 조립한다 (예: `CourseDetailPage`의 `sessionAction`에 `EnrollButton`). remote의 로그인 여부는 `tokenStore`로 본다

remote의 노출 모듈이나 props를 바꾸면 `apps/shell/src/remotes.d.ts`도 함께 고친다.

## 코드 규칙
- UI 컴포넌트는 MUI를 쓴다
- 서버 데이터 조회는 커스텀 훅(`src/hooks/useXxx.ts`)으로 감싼다. 화면 컴포넌트는 API를 직접 부르지 않는다
- 테스트는 Jest + React Testing Library. API는 mock한다 (`jest.mock('../api/clients')` 또는 `@eduhub/api-client`를 `requireActual`로 일부만)

## 실행 (`frontend/`에서)
- 설치: `npm install`
- 개발 서버: `npm run dev:course`(3001), `npm run dev:enrollment`(3002), `npm run dev:shell`(3000) → http://localhost:3000
- 테스트·타입 검사·빌드: `npm test`, `npm run typecheck`, `npm run build`
- API 클라이언트 다시 만들기: 백엔드를 띄운 뒤 `npm run generate:api`
