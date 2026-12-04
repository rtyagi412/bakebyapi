#!/usr/bin/env bash
# Shared helpers for Bakeby Claude Code hooks. Deterministic, no network.

# json_field <json> <field>: value of a top-level string field inside "tool_input".
# Uses jq when available; otherwise a sed fallback (jq is often missing in Git Bash on Windows).
json_field() {
  local json="$1" field="$2"
  if command -v jq >/dev/null 2>&1; then
    printf '%s' "$json" | jq -r --arg f "$field" '.tool_input[$f] // empty'
  else
    printf '%s' "$json" | tr -d '\n' \
      | sed -nE 's/.*"'"$field"'"[[:space:]]*:[[:space:]]*"((\\.|[^"\\])*)".*/\1/p' \
      | sed -E 's/\\"/"/g'
  fi
}

# json_top <json> <field>: value of a top-level string field (e.g. agent_type, set inside subagents).
json_top() {
  local json="$1" field="$2"
  if command -v jq >/dev/null 2>&1; then
    printf '%s' "$json" | jq -r --arg f "$field" '.[$f] // empty'
  else
    printf '%s' "$json" | tr -d '\n' \
      | sed -nE 's/.*"'"$field"'"[[:space:]]*:[[:space:]]*"([^"\\]*)".*/\1/p'
  fi
}

# to_slashes <path>: Windows backslashes (escaped or not) -> forward slashes.
to_slashes() {
  printf '%s' "$1" | sed 's#\\\\#/#g; s#\\#/#g'
}

# pick_mvn: prints ./mvnw if present, else mvn if installed, else nothing.
pick_mvn() {
  if [ -x ./mvnw ]; then echo ./mvnw
  elif command -v mvn >/dev/null 2>&1; then echo mvn
  fi
}
