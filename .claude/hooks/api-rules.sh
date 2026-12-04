#!/usr/bin/env bash
# PostToolUse hook (Edit|MultiEdit|Write).
# Runs the deterministic checks on the file that was just edited and, on a violation, exits 2 so the message
# goes back to Claude to fix:
#   src/main/java/**/*.java                     -> scripts/check-api-rules.sh    (api-endpoint, auth-security)
#   src/main/resources/db/migration/**/*.sql    -> scripts/check-schema-rules.sh (data-schema)
# Scoped to one file, so it stays fast. The same scripts run on the whole tree in CI, so a bypass here is
# still caught there.
set -u
. "$(dirname "$0")/lib.sh"

input="$(cat)"
file_path="$(json_field "$input" "file_path")"
[ -z "${file_path:-}" ] && exit 0

norm="$(to_slashes "$file_path")"
case "$norm" in
  */src/main/java/*.java|src/main/java/*.java)
    script=scripts/check-api-rules.sh
    skill=".claude/skills/api-endpoint/SKILL.md (and auth-security for auth code)" ;;
  */src/main/resources/db/migration/*.sql|src/main/resources/db/migration/*.sql)
    script=scripts/check-schema-rules.sh
    skill=".claude/skills/data-schema/SKILL.md" ;;
  *) exit 0 ;;
esac

cd "${CLAUDE_PROJECT_DIR:-.}" 2>/dev/null || exit 0
[ -f "$script" ] || exit 0

if ! out="$(bash "$script" "$norm" 2>&1)"; then
  {
    echo "$out"
    echo "Fix it to follow $skill"
  } >&2
  exit 2
fi
exit 0
