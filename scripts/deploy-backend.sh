#!/usr/bin/env bash
# scripts/deploy-backend.sh — deploy-backend.ps1과 같은 순서의 bash 판 (Linux·macOS에서 배포 순서를 시험할 때, 7주차 Step 7-2, D-21)
# 작업 스케줄러 대신 pid 파일로 백엔드를 멈추고 켠다. 메시지는 ps1과 같은 영어 문구
# 사용: scripts/deploy-backend.sh --jar <eduhub-<버전>.jar> | --rollback | --version <버전>
#       환경 변수 BACKEND_ROOT(기본: 프로젝트 루트의 run/backend), HEALTH_URL, KEEP, SPRING_PROFILE
set -euo pipefail
ROOT="${BACKEND_ROOT:-$(cd "$(dirname "$0")/.." && pwd)/run/backend}"
HEALTH_URL="${HEALTH_URL:-http://localhost:8080/api/health}"
KEEP="${KEEP:-5}"
mkdir -p "$ROOT/releases" "$ROOT/logs" "$ROOT/config"

mode=deploy; jar=""; version=""
case "${1:-}" in
  --jar) jar="${2:-}" ;;
  --rollback) mode=rollback ;;
  --version) mode=version; version="${2:-}" ;;
  *) echo "Usage: $0 --jar <file> | --rollback | --version <version>" >&2; exit 2 ;;
esac

mark() { [ -f "$ROOT/$1" ] && cat "$ROOT/$1" || true; }
set_mark() { if [ -n "$2" ]; then printf '%s\n' "$2" > "$ROOT/$1"; else rm -f "$ROOT/$1"; fi; }
up() { curl -fsS -m 3 "$HEALTH_URL" >/dev/null 2>&1; }
log() { printf '%s %s\n' "$(date '+%F %T')" "$1" >> "$ROOT/deploy-history.log"; echo "$1"; }

CFG="$ROOT/config/application.properties"
SECRET_VARS="DB_URL DB_USERNAME DB_PASSWORD EDUHUB_JWT_SECRET EDUHUB_WEB_ROOT"
write_config() {   # 비밀 값이 넘어오면 설정 파일로 (없으면 기존 파일 그대로). 실패하면 되돌리도록 이전 파일을 남긴다
  [ -n "${EDUHUB_JWT_SECRET:-}" ] || return 0
  [ -f "$CFG" ] && cp "$CFG" "$CFG.prev"
  # application-staging.yml의 ${DB_URL} 같은 변수를 이 파일이 채운다. 넘어온 값만 쓴다
  for k in $SECRET_VARS; do if [ -n "${!k:-}" ]; then printf '%s=%s\n' "$k" "${!k}"; fi; done > "$CFG"
}

stop_backend() {
  if [ -f "$ROOT/backend.pid" ]; then kill "$(cat "$ROOT/backend.pid")" 2>/dev/null || true; rm -f "$ROOT/backend.pid"; fi
  for _ in $(seq 30); do up || return 0; sleep 1; done
  echo "Backend did not stop (check whether another process is using port 8080)" >&2; exit 1
}
start_backend() {   # 작업 폴더를 ROOT로: Spring Boot가 ROOT/config/application.properties를 읽는다
  (cd "$ROOT" || exit 1
   # 배포에 쓴 비밀 값 환경 변수는 넘기지 않는다: 설정 파일만 쓰게 (Windows 작업 스케줄러와 같은 조건)
   # shellcheck disable=SC2046,SC2086
   nohup env $(printf -- '-u %s ' $SECRET_VARS) \
     java -jar current.jar --spring.profiles.active="${SPRING_PROFILE:-staging}" --logging.file.name="$ROOT/logs/eduhub.log" >/dev/null 2>&1 &
   echo $! > "$ROOT/backend.pid")   # java 프로세스의 pid
}
switch_to() {   # 성공하면 0
  local src="$ROOT/releases/eduhub-$1.jar"
  [ -f "$src" ] || { echo "No kept release for this version: $src" >&2; exit 1; }
  stop_backend
  cp "$src" "$ROOT/current.jar"
  start_backend
  for _ in $(seq 120); do
    up && return 0
    kill -0 "$(cat "$ROOT/backend.pid")" 2>/dev/null || return 1   # 프로세스가 이미 죽었으면 바로 실패
    sleep 1
  done
  return 1
}

old="$(mark current.txt)"
case $mode in
  rollback) target="$(mark previous.txt)"
            [ -n "$target" ] || { echo "No previous version to roll back to (rollback goes back one step only; use --version <version> for older ones)" >&2; exit 1; } ;;
  version)  target="$version"
            [ -n "$target" ] || { echo "Usage: $0 --version <version>" >&2; exit 2; } ;;
  deploy)   [ -f "$jar" ] || { echo "Jar to deploy not found: $jar" >&2; exit 1; }
            name="$(basename "$jar")"
            [[ $name =~ ^eduhub-(.+)\.jar$ ]] || { echo "Jar name must be eduhub-<version>.jar: $name" >&2; exit 1; }
            target="${BASH_REMATCH[1]}"
            cp "$jar" "$ROOT/releases/$name" ;;
esac

write_config
if switch_to "$target"; then
  set_mark current.txt "$target"
  if [ $mode = rollback ]; then set_mark previous.txt ""; set_mark broken.txt "$old"
  else set_mark broken.txt ""; if [ -n "$old" ] && [ "$old" != "$target" ]; then set_mark previous.txt "$old"; fi; fi
  log "Deployed: $target (previous: ${old:-none})$([ $mode = rollback ] && echo ' [rollback]' || true)"
else
  set_mark broken.txt "$target"
  if [ -n "$old" ] && [ "$old" != "$target" ]; then
    log "FAILED: $target did not answer $HEALTH_URL, restoring $old. Log: $ROOT/logs/eduhub.log"
    if [ -f "$CFG.prev" ] && [ -n "${EDUHUB_JWT_SECRET:-}" ]; then cp "$CFG.prev" "$CFG"; fi   # 설정도 이전 것으로
    switch_to "$old" || log "Restored $old does not answer either. Follow the manual steps in docs/runbook.md"
  else
    log "FAILED: $target did not answer $HEALTH_URL (no previous version to restore). Log: $ROOT/logs/eduhub.log"
  fi
  exit 1
fi

# 오래된 버전 정리: 최근 KEEP개와 현재·직전 버전은 남긴다
cur="$(mark current.txt)"; prev="$(mark previous.txt)"
ls -t "$ROOT"/releases/eduhub-*.jar | tail -n +$((KEEP + 1)) | while read -r f; do
  case "$(basename "$f")" in "eduhub-$cur.jar"|"eduhub-$prev.jar") ;; *) rm -f "$f" ;; esac
done
