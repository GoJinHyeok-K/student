#!/usr/bin/env bash
# .claude/hooks/session-context.sh — SessionStart: stdout이 세션 컨텍스트로 들어간다 (5회차 7-3). 짧게 유지한다
cd "${CLAUDE_PROJECT_DIR:-.}" || exit 0
echo "현재 브랜치: $(git branch --show-current 2>/dev/null)"
echo "최근 커밋:"; git log --oneline -5 2>/dev/null
WT=$(git worktree list 2>/dev/null | tail -n +2 | awk '{print $NF}' | paste -sd' ' -)
[ -n "$WT" ] && echo "작업 중인 워크트리 브랜치: $WT"
exit 0
