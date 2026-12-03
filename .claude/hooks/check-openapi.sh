#!/usr/bin/env bash
# .claude/hooks/check-openapi.sh — PostToolUse(Edit|Write): 컨트롤러 OpenAPI 누락 검사 (NFR-04, 5회차 7-1)
# 매핑 어노테이션(@GetMapping 등) 수보다 @Operation이 적으면 exit 2로 Claude에게 알려 고치게 한다.
# PostToolUse의 exit 2는 수정을 되돌리지 않는다. "존재"만 검사하고 설명의 품질은 리뷰가 맡는다.
command -v jq >/dev/null 2>&1 || exit 0   # 검사 도구가 없으면 알림만 못 할 뿐 작업은 막지 않는다
FILE="$(jq -r '.tool_input.file_path // empty' 2>/dev/null)"
FILE="${FILE//\\//}"   # Windows 경로의 \ 를 / 로
[[ "$FILE" == *Controller.java && -f "$FILE" ]] || exit 0
MAPPINGS=$(grep -cE '^\s*@(Get|Post|Put|Patch|Delete)Mapping' "$FILE")
OPS=$(grep -cE '^\s*@Operation\b' "$FILE")
if [ "$MAPPINGS" -gt "$OPS" ]; then
  MISSING=$(awk '
    /^[[:space:]]*@Operation/ { op = 1 }
    /^[[:space:]]*@(Get|Post|Put|Patch|Delete)Mapping/ { mapping = 1 }
    mapping && /^[[:space:]]*public / {
      if (!op) { sub(/^[[:space:]]*public[[:space:]]+/, ""); sub(/\(.*/, ""); n = split($0, w, " "); print w[n] }
      op = 0; mapping = 0
    }' "$FILE" | paste -sd, -)
  echo "$(basename "$FILE"): API 메서드 ${MAPPINGS}개 중 @Operation이 ${OPS}개입니다. @Operation(operationId, summary)이 없는 메서드: ${MISSING:-확인 필요}. NFR-04: 모든 API에 OpenAPI 설명을 단다." >&2
  exit 2
fi
exit 0
