#!/usr/bin/env bash
# PreToolUse hook (Edit|MultiEdit|Write).
# Blocks changes to Flyway migrations that already exist on main, because they
# have been applied somewhere and editing them breaks Flyway's checksum validation.
# New migration files, and migrations that only exist on your branch, are allowed.
# Override for a deliberate local reset: BAKEBY_ALLOW_MIGRATION_EDIT=1
set -u
. "$(dirname "$0")/lib.sh"

input="$(cat)"

file_path="$(json_field "$input" "file_path")"

[ -z "${file_path:-}" ] && exit 0
[ "${BAKEBY_ALLOW_MIGRATION_EDIT:-0}" = "1" ] && exit 0

# Normalise Windows paths (C:\\a\\b or C:\a\b) to forward slashes.
norm="$(to_slashes "$file_path")"

marker="src/main/resources/db/migration/"
case "$norm" in
  *"$marker"*) ;;
  *) exit 0 ;;
esac

rel="${marker}${norm##*"$marker"}"
name="$(basename "$rel")"

# Only versioned migrations are immutable. Repeatable (R__) ones may change.
case "$name" in
  V*__*.sql) ;;
  *) exit 0 ;;
esac

cd "${CLAUDE_PROJECT_DIR:-.}" 2>/dev/null || exit 0
git rev-parse --git-dir >/dev/null 2>&1 || exit 0

for ref in origin/main main; do
  if git rev-parse --verify --quiet "$ref" >/dev/null; then
    if git cat-file -e "$ref:$rel" 2>/dev/null; then
      cat >&2 <<MSG
Blocked: $rel is already on $ref, so it has been applied to databases.
Editing it would break Flyway checksum validation.
Create a new migration instead, e.g. the next V<NNN>__... file.
If you really need to change it for a local reset, ask the user to rerun with BAKEBY_ALLOW_MIGRATION_EDIT=1.
MSG
      exit 2
    fi
    break
  fi
done

exit 0
