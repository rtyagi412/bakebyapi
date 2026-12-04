#!/usr/bin/env bash
# Stop hook. When a turn changed Java or Maven files:
#   1. require the Spotless plugin in pom.xml (formatting must be enforced by the build),
#   2. run spotless:apply on the whole project (catches files changed through Bash),
#   3. compile.
# Any failure is fed back to Claude (exit 2) so it fixes it before handing back.
set -u
. "$(dirname "$0")/lib.sh"

input="$(cat)"

# Avoid loops: if this Stop was triggered by a previous Stop hook, let it end.
if printf '%s' "$input" | tr -d ' \n' | grep -q '"stop_hook_active":true'; then
  exit 0
fi

cd "${CLAUDE_PROJECT_DIR:-.}" 2>/dev/null || exit 0
[ -f pom.xml ] || exit 0
git rev-parse --git-dir >/dev/null 2>&1 || exit 0

changed="$( { git diff --name-only HEAD 2>/dev/null; git ls-files --others --exclude-standard; } \
  | grep -E '(\.java|pom\.xml)$' || true)"
[ -z "$changed" ] && exit 0

if ! grep -q 'spotless-maven-plugin' pom.xml; then
  echo "pom.xml has no spotless-maven-plugin. Add it exactly as described in CLAUDE.md (Formatting) so formatting is enforced." >&2
  exit 2
fi

mvn="$(pick_mvn)"; [ -z "$mvn" ] && exit 0

log="$(mktemp 2>/dev/null || echo "${TMPDIR:-/tmp}/bakeby-compile.log")"
if ! $mvn -q -B spotless:apply compile >"$log" 2>&1; then
  {
    echo "Format/compile check failed ($mvn spotless:apply compile). Fix these errors:"
    grep -E '\[ERROR\]' "$log" | head -40
  } >&2
  rm -f "$log"
  exit 2
fi
rm -f "$log"
exit 0
