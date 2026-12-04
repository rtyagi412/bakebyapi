#!/usr/bin/env bash
# PreToolUse hook (Read|Edit|MultiEdit|Write|NotebookEdit|Grep|Glob|Bash).
# Blocks Claude from reading or writing well-known secret files in a Java/Spring project.
# Deterministic: a fixed list of file name patterns, checked against the tool's path or shell command.
# Exit 2 = block (stderr is shown to Claude). Exit 0 = allow.
set -u
. "$(dirname "$0")/lib.sh"

input="$(cat)"

# Returns 0 if the given path/name is a known secret file.
is_secret() {
  local p name lower
  p="$(to_slashes "$1")"
  name="${p##*/}"
  lower="$(printf '%s' "$name" | tr '[:upper:]' '[:lower:]')"
  local lp; lp="$(printf '%s' "$p" | tr '[:upper:]' '[:lower:]')"

  # Templates are fine to read.
  case "$lower" in
    *.example|*.sample|*.template|*.dist) return 1 ;;
  esac

  case "$lower" in
    # dotenv files
    .env|.env.*|*.env) return 0 ;;
    # Spring profiles that hold real credentials (use env vars instead)
    application-local.properties|application-local.yml|application-local.yaml) return 0 ;;
    application-prod.properties|application-prod.yml|application-prod.yaml) return 0 ;;
    application-production.properties|application-production.yml|application-production.yaml) return 0 ;;
    application-secret*.properties|application-secret*.yml|application-secret*.yaml) return 0 ;;
    secrets.properties|secrets.yml|secrets.yaml|secrets.json|secret.properties) return 0 ;;
    # keys, keystores and certificates with private material
    *.jks|*.keystore|*.p12|*.pfx|*.pem|*.key|*.der|*.ppk|*.asc|*.gpg) return 0 ;;
    id_rsa*|id_dsa*|id_ecdsa*|id_ed25519*) return 0 ;;
    # Maven / build / tool credentials
    settings-security.xml|.netrc|_netrc|.pgpass|pgpass.conf|.npmrc|.pypirc) return 0 ;;
    gradle.properties) return 0 ;;
    # cloud credentials
    credentials|credentials.json|*-credentials.json|service-account*.json|*.tfvars|*.tfstate) return 0 ;;
  esac

  # Path-based rules
  case "$lp" in
    */.m2/settings.xml|.m2/settings.xml) return 0 ;;
    */.aws/*|*/.ssh/*|*/.gnupg/*|*/.docker/config.json|*/.kube/config) return 0 ;;
  esac
  return 1
}

block() {
  cat >&2 <<MSG
Blocked by .claude/hooks/block-secrets.sh: '$1' is a secret file (credentials, keys or local config).
Claude must not read or write secret files. Use a template instead (e.g. .env.example) and
reference secrets through environment variables (\${DB_PASSWORD}) in application.yml.
If you need a value from it, ask the user.
MSG
  exit 2
}

for field in file_path notebook_path path; do
  v="$(json_field "$input" "$field")"
  [ -n "$v" ] && is_secret "$v" && block "$v"
done

# Glob/Grep patterns that target secret files directly (e.g. "**/.env", "*.pem").
for field in pattern glob; do
  v="$(json_field "$input" "$field")"
  if [ -n "$v" ]; then
    base="${v##*/}"
    case "$base" in *'*'*|*'?'*|*'{'*) ;; *) is_secret "$base" && block "$v" ;; esac
    case "$v" in *.env|*.env.*|*.pem|*.key|*.jks|*.p12|*.pfx|*.keystore|*id_rsa*) block "$v" ;; esac
  fi
done

# Bash: check every word of the command that looks like a file.
set -f  # no glob expansion of command words
cmd="$(json_field "$input" "command")"
if [ -n "$cmd" ]; then
  # split on whitespace and shell punctuation, strip quotes
  for tok in $(printf '%s' "$cmd" | tr "\"'\`;|&<>()=" '          '); do
    is_secret "$tok" && block "$tok"
  done
  # commands that dump the whole environment
  if printf '%s' "$cmd" | grep -Eq '(^|[;&|[:space:]])(printenv|env)([[:space:]]*($|[;&|]))'; then
    block "environment variables (printenv/env)"
  fi
fi

exit 0
