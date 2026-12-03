# EduHub 런북 (스테이징 배포·롤백·핫픽스)

사람이 **AI 없이** 그대로 따라 하는 운영 절차다 (NFR-06, D-21). 명령은 복사해서 바로 실행한다.
Claude Code는 이 문서의 초안을 쓰고 개선을 제안할 수 있지만, 배포·롤백은 실행하지 않는다 (`.claude/settings.json`의 deny 규칙과 `staging` 승인 게이트).

- 워크플로우·스크립트를 바꾸는 PR에서 이 런북도 **같이** 고친다
- 비밀 값은 여기에 적지 않는다. **어디에 있는지**만 적는다 (6절)
- 이 문서의 PowerShell 명령은 스테이징 PC에서 한 줄씩 실행해 확인해야 완성이다. 확인한 사람·날짜를 맨 아래 "확인 기록"에 남긴다

**공통 전제 (스테이징 PC)**

| 항목 | 값 |
|---|---|
| 저장소를 받아 둔 폴더 (사람이 쓰는 곳, 러너 작업 폴더 아님) | `C:\work\eduhub` |
| 백엔드 폴더 (`BACKEND_ROOT`) | `C:\eduhub-staging\backend` |
| 화면 폴더 (`FRONTEND_WEB_ROOT`) | `C:\eduhub-staging\web` |
| 앱 주소 (`APP_URL`) | `http://localhost:8080` (다른 PC에서는 `http://<스테이징 PC 이름>:8080`) |
| 백엔드를 띄우는 작업 | 작업 스케줄러 `EduHubBackend` (`java -jar current.jar --spring.profiles.active=staging`) |
| 셸 | Windows PowerShell 5.1 (관리자 표시가 있는 절만 관리자로) |

실행 정책 때문에 `.ps1`이 막히면 같은 명령을 `powershell -ExecutionPolicy Bypass -File .\scripts\<스크립트>.ps1 <인자>`로 실행한다.

---

## 0. 증상 → 어느 절로

| 증상 | 갈 곳 |
|---|---|
| 내 PC에서 빌드·테스트가 안 된다 | 1 |
| 백엔드 변경을 스테이징에 내보내야 한다 | 2 |
| 배포 직후 `/api/health` 오류, 주요 API 500, 로그인 불가 | 3 (백엔드 롤백) |
| deploy 잡 로그에 `FAILED: ... restoring ...` | 3-0 (이미 자동 복구됨, 원인 확인) |
| 화면이 안 뜬다, 깨진다, 콘솔에 `remoteEntry.js` 로드 오류 | 4-3 (프론트 롤백) |
| 프론트 deploy 잡의 스모크 테스트 실패 | 4-3 A (바로 롤백) |
| 문구·스타일만 틀렸다 | 롤백하지 않는다. 수정 PR → 평소 배포 (2 또는 4-1) |
| GitHub·러너가 안 되는데 급히 고쳐야 한다 | 5 (수동 핫픽스) + 2-B / 4-3 C |
| deploy 잡이 `Waiting for review`에서 멈춤 | 6 (승인자에게 연락) |
| deploy 잡이 `Waiting for a runner to pick up this job…`에서 멈춤 | 7-3 (러너 상태 확인) |
| `... cannot be loaded because running scripts is disabled on this system` | 7-3의 실행 정책 |
| 처음으로 스테이징을 준비한다 | 7 |

---

## 1. 로컬 빌드·테스트

**언제**: PR 전, 핫픽스 전, 스테이징 배포가 의심될 때 같은 커밋을 내 PC에서 확인할 때.
**누가·어디서**: 개발자 누구나, 내 PC의 저장소 폴더. DB가 필요한 테스트는 `.env`의 `TEST_DB_*`가 있어야 한다 (`scripts/init-local-db.sql`).

```powershell
# 백엔드 (backend 폴더에서)
cd backend
.\gradlew test                 # 빌드·테스트
.\gradlew check                # 포맷·커버리지까지 (CI와 같은 검사)
.\gradlew bootJar              # 실행 jar: build\libs\eduhub-backend-0.0.1-SNAPSHOT.jar
cd ..
```

```powershell
# 프론트 (frontend 폴더에서)
cd frontend
npm ci
npm test
npm run typecheck
npm run build:deploy           # 한 주소 배포용 빌드 (D-20). 앱 하나만: npm run build:deploy --workspace apps/course-mfe
cd ..
```

**확인**: 모두 `BUILD SUCCESSFUL` / 테스트 실패 0. 프론트 빌드 결과는 `frontend\apps\<앱>\dist`.

**실패하면**

| 메시지 | 할 일 |
|---|---|
| 테스트 DB 접속 오류 | `.env`의 `TEST_DB_*` 확인, `psql -U postgres -f scripts/init-local-db.sql` |
| `spotlessCheck` 실패 | `.\gradlew spotlessApply` 후 다시 |
| `npm ci` 실패 | `package-lock.json`이 `package.json`과 어긋남 → `npm install` 후 lock 파일 커밋 |

---

## 2. 백엔드 스테이징 배포

**언제**: `backend/**` 변경이 `main`에 병합되면 자동으로 시작되고, 승인자가 승인하면 나간다.
**누가·어디서**: `staging` 환경의 승인자. 기본은 GitHub 화면, B는 스테이징 PC의 PowerShell (`C:\work\eduhub`).
**걸리는 시간**: 빌드 약 3분 + 배포 약 1~2분

### 2-1. 배포할 버전 확인

버전 = 커밋 SHA 앞 12자리. jar 이름은 `eduhub-<버전>.jar`.

```powershell
git fetch origin
git log --oneline -5 origin/main -- backend     # 이번에 나갈 커밋
```

### 2-2. 배포

- **A. 파이프라인으로 (기본)**: GitHub → **Actions** → **Deploy backend** 실행 기록 → `build` 성공 후 `deploy`가 **Waiting** → **Review deployments** → `staging` 체크 → **Approve and deploy**.
  `main` 병합 없이 다시 내보내려면 **Run workflow** (입력 비움).
- **B. 스테이징 PC에서 직접 (GitHub·러너 장애, 승인자 부재 시)**: jar를 직접 만들어 같은 스크립트로 배포한다.

```powershell
cd C:\work\eduhub
git pull
$ver = (git rev-parse HEAD).Substring(0, 12)
cd backend; .\gradlew bootJar; cd ..
New-Item -ItemType Directory -Force dist | Out-Null
Copy-Item backend\build\libs\eduhub-backend-0.0.1-SNAPSHOT.jar "dist\eduhub-$ver.jar"
.\scripts\deploy-backend.ps1 -Root C:\eduhub-staging\backend -Jar "dist\eduhub-$ver.jar"
```

B는 비밀 값 환경 변수를 넘기지 않으므로 `C:\eduhub-staging\backend\config\application.properties`(이전 배포가 쓴 파일)를 그대로 쓴다. 비밀 값을 바꿔야 하면 A로 한다.

**스크립트가 하는 일**: `releases\`에 jar 보관 → 작업 `EduHubBackend` 중지 → `current.jar` 교체 → 시작 → `/api/health`가 200이 될 때까지 최대 2분 대기. 응답이 없으면 **이전 jar와 이전 설정으로 자동 복구**하고 실패(종료 코드 1)로 끝난다.

**스테이징 PC의 폴더** (`C:\eduhub-staging\backend`)

```text
current.jar                    작업 스케줄러가 실행하는 jar (배포 때 교체)
current.txt                    지금 버전
previous.txt                   직전 버전 (-Rollback이 이리로 간다)
broken.txt                     마지막으로 실패했거나 롤백으로 내린 버전
releases\eduhub-<버전>.jar      최근 5개 (+ 현재·직전은 항상 남김)
config\application.properties  staging 비밀 값 (배포가 쓴다. 저장소에 없음. 열어서 화면 공유·복사 금지)
logs\eduhub.log                백엔드 로그
deploy-history.log             언제 무엇을 배포·롤백했는지 한 줄씩
```

### 확인 방법

```powershell
(Invoke-WebRequest -UseBasicParsing http://localhost:8080/api/health).StatusCode      # 200
(Invoke-WebRequest -UseBasicParsing http://localhost:8080/api/v1/courses).StatusCode  # 200
Get-Content C:\eduhub-staging\backend\current.txt                                    # 이번 버전
Get-Content C:\eduhub-staging\backend\deploy-history.log -Tail 1                     # ... Deployed: <버전> (previous: ...)
```

A는 `deploy` 잡의 `Smoke test` 단계에 `OK /api/health`, `OK /api/v1/courses`, `Current version: <버전>`이 찍힌다.
브라우저에서 강력 새로고침(Ctrl+F5) 후 로그인 → 과정 목록 → 신청까지 한 번.

### 실패하면

| 메시지 | 할 일 |
|---|---|
| `staging environment variable BACKEND_ROOT is not set` (`APP_URL`도 같음) | Settings → Environments → staging → Environment variables에 추가 (7-1) |
| `Backend did not stop (...)` | `Get-NetTCPConnection -LocalPort 8080 -State Listen \| Select-Object OwningProcess` 로 8080을 쓰는 프로세스 확인. 작업 스케줄러가 아닌 프로세스(손으로 띄운 백엔드 등)면 끄고 다시 |
| `FAILED: <버전> did not answer ..., restoring <이전>` | 자동 복구됨. 3-0으로 원인 확인 |
| `FAILED: ... (no previous version to restore)` | 첫 배포 실패. `logs\eduhub.log`의 ERROR 확인 (3-0 표) |
| `Stop-ScheduledTask` / `Start-ScheduledTask`에서 `액세스가 거부되었습니다` | 작업이 러너 계정으로 등록되지 않음 → 7-2로 다시 등록 |
| `Jar name must be eduhub-<version>.jar` | B에서 jar 이름을 `eduhub-<버전>.jar`로 복사했는지 확인 |

---

## 3. 백엔드 롤백 (스테이징)

**언제**: 배포 직후 스모크 테스트 실패, `/api/health` 오류, 주요 화면 500, 로그인 불가.
문구 오류처럼 기능에 영향이 없으면 롤백하지 말고 수정 PR로 고친다.
**누가·어디서**: `staging` 승인자. 3-2 B는 스테이징 PC의 PowerShell, `C:\work\eduhub`에서.
**걸리는 시간**: 약 2분

### 3-0. 자동 복구가 이미 일어났는지

deploy 잡이 `FAILED: ... restoring <이전 버전>`으로 끝났다면 이미 이전 버전이 돌고 있다. 롤백하지 말고 원인을 본다.

```powershell
Get-Content C:\eduhub-staging\backend\deploy-history.log -Tail 5
Select-String -Path C:\eduhub-staging\backend\logs\eduhub.log -Pattern ERROR -Context 0,20 | Select-Object -Last 3
```

| 로그의 원인 | 할 일 |
|---|---|
| `url must start with "jdbc"` 또는 DB 접속 오류 | staging 시크릿 `DB_URL`·`DB_USERNAME`·`DB_PASSWORD` 확인 (이름이 `application-staging.yml`과 같은지) |
| JWT 키 오류 (Base64가 아님, 32바이트 미만) | 7-1의 `new-jwt-secret.ps1`로 새 값을 만들어 `EDUHUB_JWT_SECRET` 교체 후 다시 배포 |
| 그 외 예외 | 코드 문제. revert PR 또는 수정 PR |

### 3-1. 지금 버전과 직전 버전 확인

```powershell
Get-Content C:\eduhub-staging\backend\deploy-history.log -Tail 5
Get-Content C:\eduhub-staging\backend\current.txt
Get-Content C:\eduhub-staging\backend\previous.txt
```

`previous.txt`가 없으면(이미 한 번 롤백했거나 첫 배포) → 3-3으로.

### 3-2. 직전 버전으로 되돌리기

- **A. 파이프라인으로 (기본)**: GitHub → **Actions** → **Deploy backend** → **Run workflow** → `rollback` 체크 → **Run workflow** → 승인.
  명령으로는 `gh workflow run deploy-backend.yml -f rollback=true` (그다음 승인)
- **B. 스테이징 PC에서 직접 (GitHub·러너 장애, 승인자 부재 시)**

```powershell
cd C:\work\eduhub
git pull
.\scripts\deploy-backend.ps1 -Root C:\eduhub-staging\backend -Rollback
```

### 3-3. 두 단계 이상 전으로

```powershell
Get-ChildItem C:\eduhub-staging\backend\releases      # 보관된 버전 (최근 5개 + 현재·직전)
cd C:\work\eduhub
.\scripts\deploy-backend.ps1 -Root C:\eduhub-staging\backend -Version <버전>
```

파이프라인으로는 **Run workflow** → `version`에 `<버전>`(12자리) → 승인. 빌드하지 않고 보관된 jar를 쓴다.
`releases`에 없는 버전이면 2-2 B처럼 그 커밋을 `git switch --detach <커밋>`으로 받아 jar를 만들어 배포한다.

### 확인 방법

```powershell
(Invoke-WebRequest -UseBasicParsing http://localhost:8080/api/health).StatusCode   # 200
Get-Content C:\eduhub-staging\backend\current.txt                                 # 되돌린 버전
Get-Content C:\eduhub-staging\backend\deploy-history.log -Tail 1                  # ... [rollback]
```

브라우저에서 강력 새로고침(Ctrl+F5) 후 로그인 → 과정 목록 → 신청까지 한 번.

### 실패하면

| 메시지 | 할 일 |
|---|---|
| `Backend did not stop (...)` | `Get-NetTCPConnection -LocalPort 8080 -State Listen` 으로 8080을 쓰는 프로세스 확인. 작업 스케줄러가 아닌 프로세스면 그것을 끄고 다시 |
| `... did not answer ...` | `Select-String -Path C:\eduhub-staging\backend\logs\eduhub.log -Pattern ERROR -Context 0,20` 확인 → 6절의 담당자에게 연락 |
| `No previous version to roll back to (...)` | 3-3으로 |
| `No kept release for this version: ...` | 버전 철자(12자리) 확인, `releases` 목록 확인. 없으면 3-3의 마지막 줄 |
| `Restored <버전> does not answer either` | 작업 상태 확인: `Get-ScheduledTask -TaskName EduHubBackend`, `Get-ScheduledTaskInfo -TaskName EduHubBackend` (`LastTaskResult`), 로그의 ERROR → 6절 담당자 |

### 롤백 후 반드시

1. `main`의 문제 커밋을 **revert PR**로 되돌린다 (하지 않으면 다음 `backend/**` 병합 때 문제 코드가 다시 배포된다). 급하면 Actions → **Deploy backend** → ⋯ → **Disable workflow**, 끝나면 **Enable workflow**
2. 팀 채널(또는 PR)에 한 줄 기록: 언제, 무엇을(버전), 왜 되돌렸는지
3. `broken.txt`의 버전 jar는 다음 정리 때 지워질 수 있다. 원인 조사에 필요하면 `releases\eduhub-<버전>.jar`를 다른 폴더로 복사해 둔다

---

## 4. 프론트(화면 폴더) 배포·롤백

화면 파일은 jar 밖 `C:\eduhub-staging\web`에 앱별로 있다 (D-20): `shell\`, `mfe\course\`, `mfe\enrollment\`.
배포는 **바뀐 앱만**, remote 먼저 shell 마지막. 각 앱 폴더 옆에 직전 버전 `.prev`, 롤백으로 내린 버전 `.broken`이 한 단계씩 남는다.

### 4-1. 평소 배포 (자동)

| 순서 | 누가 | 할 일 | 확인 |
|---|---|---|---|
| 1 | 개발자 | `frontend/` 변경 PR을 리뷰 받아 `main`에 병합 | CI 통과 |
| 2 | 파이프라인 | **Deploy frontend**의 `changes` → 바뀐 앱만 `build` | `changes` 잡 로그의 `apps=[…]`가 바꾼 앱과 같은가. `frontend/packages/`, `package.json`, `package-lock.json`, `mf-shared.ts`가 바뀌면 셋 다 |
| 3 | 승인자 | **Review deployments**에서 승인. 사용자가 적은 시간인지, 무엇이 나가는지 PR 목록으로 확인 | 승인 전에 `apps=[…]`를 한 번 더 본다 |
| 4 | 파이프라인 | 스테이징 PC에서 앱마다 폴더 교체 → 스모크 테스트 | `deploy` 잡 초록, 로그에 `배포 완료: <앱> -> …`, `OK /` 등 5줄 |
| 5 | 승인자 | 브라우저에서 `http://<스테이징 PC 이름>:8080`을 **강력 새로고침**(Ctrl+F5) 후 바꾼 화면과 로그인·목록 확인 | 바뀐 화면이 보이고 콘솔 오류 없음 |

### 4-2. 언제 되돌리나

판단은 승인자·당번. 고쳐서 바로 다시 배포할 수 있으면 그쪽이 먼저.

| 상황 | 조치 |
|---|---|
| `deploy` 잡의 **스모크 테스트 실패** | 이미 파일이 교체된 상태. **바로 롤백**(4-3 A) 후 원인 조사 |
| 화면이 깨짐, 로그인·신청이 안 됨, 콘솔에 `remoteEntry.js` 로드 오류 | 롤백(4-3 A) |
| 일부 문구·스타일 문제처럼 기능에 영향이 없음 | 롤백하지 않고 수정 PR로 다시 배포 |

### 4-3. 되돌리는 방법 세 가지

| 방법 | 언제 | 어떻게 |
|---|---|---|
| **A. 직전 버전으로** (가장 빠름) | 방금 배포한 것이 문제 | Actions → **Deploy frontend** → **Run workflow** → app: 문제 앱(공통 변경이면 `all`), rollback 체크 → 승인. `.prev`가 다시 서비스되고 문제 버전은 `.broken`으로 간다 |
| **B. 코드로 되돌리기** (근본 조치) | A를 이미 한 번 했거나, 두 단계 이상 전으로 가야 함 | 문제 커밋을 `git revert`한 PR → 병합 → 평소 배포(4-1). **A를 했더라도 B는 꼭 한다** (4-4) |
| **C. 사람이 직접** (파이프라인·러너가 안 될 때) | GitHub 장애, 러너 꺼짐, 승인자 부재 | 스테이징 PC에서 아래 명령 |

```powershell
# C-1. 직전 버전으로 (스테이징 PC, C:\work\eduhub에서. 러너의 작업 폴더가 아니다)
cd C:\work\eduhub
git pull
.\scripts\deploy-frontend.ps1 -App course-mfe -WebRoot C:\eduhub-staging\web -Rollback
```

```powershell
# C-2. 특정 정상 버전을 다시 빌드해서 배포 (두 단계 이상 전으로 가야 할 때)
cd C:\work\eduhub
git log --oneline -- frontend/apps/course-mfe      # 정상이던 커밋 찾기
git switch --detach <정상이던 커밋>
cd frontend; npm ci; npm run build:deploy --workspace apps/course-mfe; cd ..
.\scripts\deploy-frontend.ps1 -App course-mfe -WebRoot C:\eduhub-staging\web
git switch main
```

`-App`은 `shell`, `course-mfe`, `enrollment-mfe` 중 하나. 여러 앱이면 remote 먼저, shell 마지막.

**롤백이 남기는 폴더**

| 한 일 | 서비스 중 | `.prev` | `.broken` |
|---|---|---|---|
| v1 → v2 → v3 배포 | v3 | v2 | — |
| 롤백 (A 또는 C-1) | **v2** | — | v3 |
| 한 번 더 롤백 | v2 그대로, **`되돌릴 이전 버전이 없습니다`로 실패** | — | v3 |
| v4 배포 | v4 | v2 | v3 |
| 롤백 | v2 | — | **v4** (v3은 지워짐) |

- 롤백은 **한 단계만** 된다. 더 뒤로 가려면 B나 C-2
- `.broken`은 다음 롤백 때 덮어써진다. 원인 조사에 필요하면 **바로 다른 이름으로 복사**해 둔다

### 확인 방법

```powershell
foreach ($p in '/', '/courses', '/mfe/course/remoteEntry.js', '/mfe/enrollment/remoteEntry.js', '/api/v1/courses') {
  "{0} {1}" -f (Invoke-WebRequest -UseBasicParsing "http://localhost:8080$p").StatusCode, $p    # 모두 200
}
Get-ChildItem C:\eduhub-staging\web, C:\eduhub-staging\web\mfe    # .prev / .broken 위치 확인
```

브라우저에서 강력 새로고침(Ctrl+F5) 후 바뀐(되돌린) 화면, 로그인, 과정 목록.

### 실패하면

| 메시지 | 할 일 |
|---|---|
| `staging environment variable FRONTEND_WEB_ROOT is not set` (`APP_URL`도 같음) | Environments → staging → Environment variables에 추가 (7-1) |
| `빌드 결과가 없습니다: artifacts\frontend-…` | 결과물 이름·경로 어긋남 → build의 `name`과 deploy의 `pattern`, 로그의 실제 폴더 확인 |
| `되돌릴 이전 버전이 없습니다` | 이미 한 번 롤백했거나 첫 배포. 4-3 B 또는 C-2 |
| 배포는 성공인데 화면이 그대로 | 브라우저 캐시(Ctrl+F5), 또는 백엔드가 다른 폴더를 서비스 중 (`FRONTEND_WEB_ROOT`가 백엔드 설정의 `EDUHUB_WEB_ROOT`와 다름 → 백엔드를 한 번 다시 배포) |
| 프론트를 고쳤는데 배포가 안 돎 | `frontend/**` 밖만 바뀌었거나 `changes`가 `apps=[]` → changes 잡 로그 확인 |

### 4-4. 롤백한 뒤 반드시

1. **`main`에는 아직 문제 코드가 있다.** 그 앱을 고친 다른 PR이 병합되면 문제 코드가 **다시 배포**된다. 바로 B(revert PR) 또는 수정 PR을 만들고, 그때까지는 그 앱을 건드리는 PR을 병합하지 않는다. 급하면 Actions → **Deploy frontend** → ⋯ → **Disable workflow**, 끝나면 **Enable workflow**
2. **공통 변경(api-client 등)이 들어간 배포를 되돌릴 때**는 그 배포에서 **함께 나간 앱을 모두** 되돌린다 (app: `all`, 또는 앱별로)
3. 반대로 **그 배포에 없던 앱은 되돌리지 않는다.** 롤백은 앱마다 "그 앱의 직전 배포"로 가므로 더 예전 버전이 된다. 어떤 앱이 나갔는지는 그 실행의 `changes` 로그(`apps=[…]`)로 확인
4. 기록: 언제, 무엇을, 왜 되돌렸는지 PR이나 `docs/retro/`에 한 줄

---

## 5. 수동 핫픽스 (AI 없이)

**언제**: 스테이징(또는 운영)에서 기능이 깨졌고, 롤백으로 해결되지 않거나 롤백할 버전이 없을 때.
**누가·어디서**: 개발자 1명 + 리뷰어 1명. 개발자 PC.

```powershell
git switch main
git pull
git switch -c hotfix/<짧은-설명>          # 예: hotfix/course-list-500
```

1. **최소 수정**만 한다 (리팩터링·포맷 정리 섞지 않기)
2. 로컬 빌드·테스트 (1절): 백엔드 `.\gradlew check`, 프론트 `npm test` + `npm run build:deploy --workspace apps/<앱>`
3. 커밋·PR

```powershell
git add <고친 파일>
git commit -m "fix(<backend|frontend>): <무엇을 고쳤는지>"
git push -u origin hotfix/<짧은-설명>
```

4. PR 제목에 `[HOTFIX]`, 리뷰어에게 직접 연락해 **긴급 리뷰** (CI 필수 체크는 건너뛰지 않는다)
5. 병합 → 2절(백엔드) 또는 4-1(프론트)의 평소 배포 → 승인
6. GitHub·러너가 안 되면: 2-2 B(백엔드) 또는 4-3 C-2(프론트)로 스테이징 PC에서 직접 배포. 나중에 같은 커밋이 `main`에 들어갔는지 꼭 확인
7. 기록: `docs/retro/`에 무엇이 깨졌고, 어떻게 고쳤고, 런북에서 막힌 곳이 어디였는지

---

## 6. 권한·승인자·비밀 값 위치·연락처

**권한**

| 하는 일 | 필요한 권한 |
|---|---|
| 배포 승인 (`Review deployments`) | `staging` 환경의 Required reviewers에 등록된 사람 |
| Run workflow (롤백, 특정 버전) | 저장소 Write 이상. 실행 후에도 승인자의 승인이 필요 |
| staging 시크릿·변수 변경 | 저장소 Admin |
| 스테이징 PC에서 직접 실행 (2-2 B, 3-2 B, 4-3 C) | 스테이징 PC 로그인 계정. 작업 `EduHubBackend`를 멈추고 켤 권한(러너 계정 또는 관리자) |
| 러너·작업 등록 (7절) | 스테이징 PC 관리자 |

**비밀 값과 설정이 있는 곳** (값은 여기에 적지 않는다)

| 이름 | 어디에 | 비고 |
|---|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | GitHub → Settings → Environments → `staging` → Environment secrets | 스테이징 DB. `application-staging.yml`의 변수 이름과 같다 |
| `EDUHUB_JWT_SECRET` | 같은 곳 | Base64, 디코드 결과 32바이트 이상. `scripts/new-jwt-secret.ps1`로 만든다 |
| `BACKEND_ROOT`, `FRONTEND_WEB_ROOT`, `APP_URL` | `staging` → Environment variables | 비밀 아님. 공통 전제 표의 값 |
| 배포된 비밀 값 | 스테이징 PC `C:\eduhub-staging\backend\config\application.properties` | 배포 잡이 쓴다. 저장소에 없음. 열어 보거나 복사하지 않는다 |
| 로컬 개발 값 | 각자 PC의 `.env` (커밋 금지) | 이름 목록은 `.env.example` |

**연락처** (팀이 채운다. 이름·채널만 적고 전화번호 같은 개인 정보는 팀 내부 문서에)

| 역할 | 담당 |
|---|---|
| staging 승인자 (정·부) | (팀이 채움) |
| 시크릿 관리자 (저장소 Admin) | (팀이 채움) |
| 스테이징 PC 관리자 | (팀이 채움) |
| 장애 연락 채널 | (팀이 채움) |

---

## 7. 처음 한 번: 사람이 직접 하는 준비

Claude Code는 아래를 하지 않는다 (GitHub 설정, 러너 등록, 작업 등록은 사람만).

### 7-1. GitHub `staging` 환경

1. 저장소가 **Private**인지 확인 (self-hosted runner는 공개 저장소에 쓰지 않는다)
2. **Settings** → **Environments** → **New environment** → `staging`
3. **Required reviewers**에 팀원 1~2명, **Deployment branches**를 `main`으로 제한
4. **Environment secrets**: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `EDUHUB_JWT_SECRET`
   - JWT 키 만들기 (교재에 공개된 예시 값은 쓰지 않는다):

```powershell
cd C:\work\eduhub
.\scripts\new-jwt-secret.ps1 | Set-Clipboard     # 클립보드의 한 줄을 Value에 그대로 (따옴표·공백·줄바꿈 없이)
```

5. **Environment variables**: `BACKEND_ROOT` = `C:\eduhub-staging\backend`, `FRONTEND_WEB_ROOT` = `C:\eduhub-staging\web`, `APP_URL` = `http://localhost:8080`

### 7-2. 스테이징 PC: JDK와 백엔드 작업

1. **JDK 21**을 모든 사용자용으로 설치(시스템 PATH), `java -version` 확인. 6주차에 손으로 띄운 백엔드가 있으면 끈다 (8080)
2. 관리자 PowerShell에서 작업 등록 (`-User`는 7-3의 Runner check에 찍힌 러너 서비스 계정):

```powershell
cd C:\work\eduhub
powershell -ExecutionPolicy Bypass -File .\scripts\register-backend-task.ps1 -Root C:\eduhub-staging\backend -User eduhub-runner
Get-ScheduledTask -TaskName EduHubBackend | Select-Object TaskName, State     # Ready (jar가 없으니 실행 중이 아닌 것이 정상)
```

3. 작업 관리 명령

| 하려는 것 | 명령 |
|---|---|
| 상태 | `Get-ScheduledTask -TaskName EduHubBackend \| Select-Object TaskName, State` |
| 마지막 실행 결과 | `Get-ScheduledTaskInfo -TaskName EduHubBackend` (`LastTaskResult`가 0이 아니면 로그 확인) |
| 시작 / 중지 | `Start-ScheduledTask -TaskName EduHubBackend` / `Stop-ScheduledTask -TaskName EduHubBackend` |
| 다시 등록 | `Stop-ScheduledTask -TaskName EduHubBackend; Unregister-ScheduledTask -TaskName EduHubBackend -Confirm:$false` 후 위 2 |

### 7-3. 스테이징 PC: self-hosted runner

1. **Settings** → **Actions** → **Runners** → **New self-hosted runner** → **Windows**, **x64**, 화면의 명령을 PowerShell에서 실행
   - labels에 **`eduhub-staging`**
   - 서비스로 실행: 예. 계정은 `C:\eduhub-staging` 아래에만 쓰기 권한이 있는 전용 로컬 계정 (예: `eduhub-runner`, 관리자 아님)
2. 관리자 PowerShell에서 실행 정책 (러너의 `shell: powershell` 단계가 막히지 않게):

```powershell
Set-ExecutionPolicy -ExecutionPolicy RemoteSigned -Scope LocalMachine
Get-ExecutionPolicy -List          # LocalMachine = RemoteSigned
Get-Service actions.runner.* | Restart-Service      # JDK를 설치한 뒤에도 한 번 (서비스가 새 PATH를 읽게)
```

3. **Runners** 목록에서 **Idle**(초록) 확인
4. **Actions** → **Runner check** → **Run workflow**. `1. Runner ...`에 PC 이름·계정, `2. Prerequisites ...`에 java 경로와 `EduHubBackend (Ready)`가 나오면 준비 끝
   - `Waiting for a runner to pick up this job…` → 러너가 꺼졌거나 이름표가 `eduhub-staging`이 아님
   - `running scripts is disabled` → 위 2의 실행 정책

### 7-4. 첫 배포

Actions → **Deploy backend** → **Run workflow**(입력 비움) → 승인 → 2절의 확인. 이어서 **Deploy frontend** → **Run workflow**(app `all`) → 승인 → 4절의 확인.

---

## 확인 기록

다른 팀원이 Claude 없이 이 런북만 보고 실행한다: 1절 로컬 빌드, 3-1 버전 찾기, 3-2 B `-Rollback` 후 3-3 `-Version <원래 버전>`으로 복귀. 막힌 곳은 이 문서를 직접 고친다.

| 날짜 | 확인한 사람 | 실행한 절 | 막힌 곳·고친 것 |
|---|---|---|---|
| | | | |
