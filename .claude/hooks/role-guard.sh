#!/usr/bin/env bash
# PreToolUse hook (Edit|MultiEdit|Write|NotebookEdit).
# Keeps the build-feature roles separate, so an agent fixing code cannot weaken the check on that code:
#   implementer -> may not edit src/test/**   (tests are the tester's; report a wrong test instead)
#   tester      -> may not edit src/main/**   (production code is the implementer's)
#   reviewer, verifier -> may not edit anything
# In the main session, set BAKEBY_LOCK_TESTS=1 during a bug-fix task to lock src/test/** as well.
# Override (deliberate, human decision): BAKEBY_ALLOW_ROLE_EDIT=1
set -u
. "$(dirname "$0")/lib.sh"

input="$(cat)"

[ "${BAKEBY_ALLOW_ROLE_EDIT:-0}" = "1" ] && exit 0

file_path="$(json_field "$input" "file_path")"
[ -z "${file_path:-}" ] && file_path="$(json_field "$input" "notebook_path")"
[ -z "${file_path:-}" ] && exit 0

agent="$(json_top "$input" "agent_type")"
norm="$(to_slashes "$file_path")"

is_test=0; is_main=0
case "$norm" in */src/test/*|src/test/*) is_test=1 ;; esac
case "$norm" in */src/main/*|src/main/*) is_main=1 ;; esac

block() {
  cat >&2 <<MSG
Blocked: $1
Route: $2
(Deliberate human override only: BAKEBY_ALLOW_ROLE_EDIT=1)
MSG
  exit 2
}

case "$agent" in
  implementer)
    [ "$is_test" = 1 ] && block \
      "the implementer may not edit tests ($norm)." \
      "fix the production code. If a test looks wrong, say so in your report and the tester will fix it."
    ;;
  tester)
    [ "$is_main" = 1 ] && block \
      "the tester may not edit production code ($norm)." \
      "report it as a code bug with the failing test, expected vs actual and the likely cause."
    ;;
  reviewer|verifier)
    block "the $agent is read-only and may not edit files ($norm)." \
      "put the finding or difference in your report instead."
    ;;
  *)
    if [ "${BAKEBY_LOCK_TESTS:-0}" = "1" ] && [ "$is_test" = 1 ]; then
      block "tests are locked for this fix task ($norm)." \
        "fix the code, not the test. The user can unlock by unsetting BAKEBY_LOCK_TESTS."
    fi
    ;;
esac

exit 0
