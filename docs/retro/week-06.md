# 6주차 회고 메모

근거: `docs/retro/week-06-gitlog.txt`(최근 7일 git log, 병합 제외), GitHub 병합 PR 목록, 2026-12-03 main(10e4ccc) 테스트 실행 결과.
리포트: `docs/reports/week-06.html`, 아티팩트 https://claude.ai/artifact/WVFFCoXK9DCNSQ7yh8Xegm (비공개, 공유는 페이지의 Share 메뉴에서)

## 숫자 (2026-12-03 기준)
| 항목 | 값 | 근거 |
|---|---|---|
| 완료된 FR | 9 / 9 | `docs/requirements.md` FR-01~09, main 병합 |
| 이번 주 병합 PR | 5 (#1~#5) | `gh pr list --state merged` |
| 백엔드 테스트 | 118 통과 / 실패 0 | `./gradlew test` (build/test-results) |
| 프론트 테스트 | 50 통과 / 실패 0 | `npm test` (api-client 4, course-mfe 30, enrollment-mfe 12, shell 4) |

## 사용량 (/usage에서 확인)
| 팀원 | 이번 주 | 지난주 | 비고 |
|---|---|---|---|
| A | 자료 없음 | 자료 없음 | 1인 진행. /usage 값은 직접 확인해 채운다 |

## 직접 고친 것 / Claude에게 맡긴 것
- 직접: gh 로그인, 로컬 PostgreSQL 서비스 시작(관리자 권한), 병합 방식·공개 범위 결정(GitHub는 본인 계정만, 팀 마켓플레이스는 로컬 전용)
- Claude: 5회차 훅·MCP 병합, FR-09 알림, MFE 분리(shell + course-mfe + enrollment-mfe), 한 주소 배포 구성, 팀 플러그인 1.0.0

## 이번 주 결정 사항
- D-19: 알림은 커밋 후 이벤트로만 연결 (course·enrollment → notification 직접 의존 금지)
- D-20: 프론트는 백엔드 한 주소(8080)에서 `run/web` 폴더로 서비스, 폴더 교체로 배포·롤백
- 팀 플러그인 `eduhub-team-kit` 1.0.0은 로컬 마켓플레이스(`E:\eduhub-team1-plugins`)에만 두고 `settings.local.json`으로 켠다. 원격 저장소 없음
  - 그래서 EduHub `.claude/`의 원본 스킬·에이전트·포맷 훅은 지우지 않는다 (다른 PC·CI에서 플러그인을 받을 수 없으므로)

## 토큰을 아낀 방법
- 커리큘럼 문서를 한 번 내려받아 필요한 줄 범위만 읽음
- DB 조회는 건수만 요청, 테스트 결과는 XML 집계 한 줄로 요약

## 다음 주 계획 (7회차)
- CI(`ci.yml`) + 커버리지, 필수 검사
- 환경별 프로필(staging/prod)과 설정 권한 규칙
- 스테이징 배포 워크플로, `docs/runbook.md`
- `libs/corp-common` + `CorpRulesTest`, 토큰 사용 보고서
