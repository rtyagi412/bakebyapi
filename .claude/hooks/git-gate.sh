#!/usr/bin/env bash
# PreToolUse hook (Bash). Approval gates around git and GitHub; the agent acts up to the gate, not past it.
#   gh pr merge                 blocked: a human merges. (BAKEBY_ALLOW_MERGE=1)
#   push to main                blocked: changes reach main through a PR. (BAKEBY_ALLOW_PUSH_MAIN=1)
#   git commit on feat/*        blocked when src/main changes but plan.md does not, because the code and
#                               plan.md must move together. (BAKEBY_SKIP_PLAN_SYNC=1)
#   git push / gh pr create     runs `./mvnw -B verify` first and blocks on failure, so nothing unverified
#                               is published. A passing run on a clean HEAD is cached. (BAKEBY_SKIP_VERIFY=1)
# Every block says why and how to get approval.
set -u
. "$(dirname "$0")/lib.sh"

input="$(cat)"
cmd="$(json_field "$input" "command")"
[ -z "${cmd:-}" ] && exit 0

# Command-position match, so a commit message that merely mentions "git push" is not a push.
has() { printf '%s' "$cmd" | grep -Eq "(^|[;&|(]|&&|\|\|)[[:space:]]*$1"; }

is_merge=0; is_push=0; is_commit=0; is_pr=0
has 'gh[[:space:]]+pr[[:space:]]+merge' && is_merge=1
has 'git[[:space:]]+push' && is_push=1
has 'git[[:space:]]+commit' && is_commit=1
has 'gh[[:space:]]+pr[[:space:]]+create' && is_pr=1
[ $((is_merge + is_push + is_commit + is_pr)) -eq 0 ] && exit 0

cd "${CLAUDE_PROJECT_DIR:-.}" 2>/dev/null || exit 0
git rev-parse --git-dir >/dev/null 2>&1 || exit 0
branch="$(git rev-parse --abbrev-ref HEAD 2>/dev/null || echo)"

deny() {
  {
    echo "Blocked: $1"
    echo "Route: $2"
  } >&2
  exit 2
}

# 1. Merging is a human decision.
if [ "$is_merge" = 1 ] && [ "${BAKEBY_ALLOW_MERGE:-0}" != "1" ]; then
  deny "merging a pull request is the user's call, not the agent's." \
    "tell the user the PR is ready; they merge it (or rerun with BAKEBY_ALLOW_MERGE=1)."
fi

# 2. No pushes to main.
if [ "$is_push" = 1 ] && [ "${BAKEBY_ALLOW_PUSH_MAIN:-0}" != "1" ]; then
  if [ "$branch" = "main" ] || printf '%s' "$cmd" | grep -Eq 'git[[:space:]]+push[^;&|]*[[:space:]:/]main([[:space:]]|$)'; then
    deny "pushing to main is not allowed; changes reach main through a pull request." \
      "work on a feat/<NNN>-<slug> branch and open a PR (BAKEBY_ALLOW_PUSH_MAIN=1 to override)."
  fi
fi

# 3. Plan sync: src/main and plan.md move in the same commit on feature branches.
if [ "$is_commit" = 1 ] && [ "${BAKEBY_SKIP_PLAN_SYNC:-0}" != "1" ]; then
  case "$branch" in
    feat/*)
      pending="$(git status --porcelain -uall 2>/dev/null | cut -c4-)"
      if printf '%s\n' "$pending" | grep -q 'src/main/' \
        && ! printf '%s\n' "$pending" | grep -Eq 'docs/features/[^/]+/plan\.md'; then
        deny "src/main changes without a docs/features/<NNN>-<slug>/plan.md update in the same commit." \
          "update plan.md (block status, Files that change, or note the deviation), then commit again. If the code truly matches the plan, set BAKEBY_SKIP_PLAN_SYNC=1."
      fi
      ;;
  esac
fi

# 4. Verify before publishing.
if { [ "$is_push" = 1 ] || [ "$is_pr" = 1 ]; } && [ "${BAKEBY_SKIP_VERIFY:-0}" != "1" ]; then
  [ -f pom.xml ] || exit 0
  mvn="$(pick_mvn)"; [ -z "$mvn" ] && exit 0

  head_sha="$(git rev-parse HEAD 2>/dev/null || echo)"
  marker="$(git rev-parse --git-dir)/bakeby-verified"
  clean=0; [ -z "$(git status --porcelain 2>/dev/null)" ] && clean=1

  if [ "$clean" = 1 ] && [ -f "$marker" ] && [ "$(cat "$marker" 2>/dev/null)" = "$head_sha" ]; then
    exit 0
  fi

  log="$(mktemp 2>/dev/null || echo "${TMPDIR:-/tmp}/bakeby-verify.log")"
  if ! $mvn -B verify >"$log" 2>&1; then
    {
      echo "Blocked: '$mvn -B verify' failed, so this is not ready to publish."
      grep -E '\[ERROR\]|Tests run:.*(Failures: [1-9]|Errors: [1-9])' "$log" | head -40
      echo "Route: fix the code (never the test), run $mvn verify until it is green, then retry. Docker must be running for Testcontainers."
    } >&2
    rm -f "$log"
    exit 2
  fi
  grep -E 'Tests run:.*Fail' "$log" | tail -1 >&2 || true
  rm -f "$log"
  [ "$clean" = 1 ] && printf '%s' "$head_sha" >"$marker"
fi

exit 0
