#!/usr/bin/env bash
# Deterministic migration rules check (grep based, no dependencies, no network).
# Usage: scripts/check-schema-rules.sh            check every migration in src/main/resources/db/migration
#        scripts/check-schema-rules.sh <file>...  check only the given .sql files
# Prints one VIOLATION line per problem and exits 1 if there is any, 0 otherwise.
# Backs the `data-schema` skill. Run by .claude/hooks/api-rules.sh after each edit and by CI.
# Convention it relies on: every constraint sits on ONE line, so its name is visible.
set -u

cd "$(dirname "$0")/.." || exit 1
dir=src/main/resources/db/migration

if [ $# -gt 0 ]; then
  files=("$@")
else
  [ -d "$dir" ] || { echo "OK: no migrations yet"; exit 0; }
  files=()
  while IFS= read -r f; do files+=("$f"); done < <(find "$dir" -name '*.sql' | sort)
fi

violations=0
checked=0
fail() { echo "VIOLATION $1:$2: $3"; violations=$((violations + 1)); }

for f in "${files[@]}"; do
  [ -f "$f" ] || continue
  n="$(printf '%s' "$f" | sed 's#\\#/#g')"
  case "$n" in *db/migration/*.sql) ;; *) continue ;; esac
  name="$(basename "$n")"
  rel="$dir/$name"
  checked=$((checked + 1))

  # R__ repeatable migrations are exempt from the version-number rule only
  if ! printf '%s' "$name" | grep -Eq '^(V[0-9]{3}__[a-z0-9_]+|R__[a-z0-9_]+)\.sql$'; then
    fail "$rel" 0 "file name must be V<NNN>__<snake_case>.sql"
  fi

  lineno=0
  while IFS= read -r line || [ -n "$line" ]; do
    lineno=$((lineno + 1))
    # strip trailing comment for matching, keep original for the allow marker
    code="$(printf '%s' "$line" | sed -E 's/--.*$//')"
    [ -z "$(printf '%s' "$code" | tr -d '[:space:]')" ] && continue
    up="$(printf '%s' "$code" | tr '[:lower:]' '[:upper:]')"

    # destructive statements need an explicit marker
    if printf '%s' "$up" | grep -Eq 'DROP[[:space:]]+(TABLE|COLUMN|SCHEMA)|TRUNCATE'; then
      printf '%s' "$line" | grep -q -- '-- allow-destructive:' \
        || fail "$rel" "$lineno" "destructive statement needs '-- allow-destructive: <reason>' on the same line"
    fi

    # floating point types
    printf '%s' "$up" | grep -Eq '\b(FLOAT|REAL|DOUBLE[[:space:]]+PRECISION)\b' \
      && fail "$rel" "$lineno" "no floating point columns; money is NUMERIC(10,2)"

    # timestamps must carry a zone
    if printf '%s' "$up" | grep -Eq '\bTIMESTAMP\b' \
       && ! printf '%s' "$up" | grep -Eq 'TIMESTAMP[[:space:]]+WITH[[:space:]]+TIME[[:space:]]+ZONE'; then
      fail "$rel" "$lineno" "use TIMESTAMPTZ, not TIMESTAMP"
    fi

    # tables: snake_case plural
    if printf '%s' "$up" | grep -Eq 'CREATE[[:space:]]+TABLE'; then
      tname="$(printf '%s' "$code" | sed -nE 's/.*[Cc][Rr][Ee][Aa][Tt][Ee][[:space:]]+[Tt][Aa][Bb][Ll][Ee][[:space:]]+([Ii][Ff][[:space:]]+[Nn][Oo][Tt][[:space:]]+[Ee][Xx][Ii][Ss][Tt][Ss][[:space:]]+)?([A-Za-z0-9_."]+).*/\2/p')"
      printf '%s' "$tname" | grep -Eq '^[a-z][a-z0-9_]*s$' \
        || fail "$rel" "$lineno" "table '$tname' must be snake_case and plural"
    fi

    # money columns
    if printf '%s' "$code" | grep -Eq '^[[:space:]]*[a-z_]*(price|amount|total|cost|fee|discount)[a-z_]*[[:space:]]+[A-Za-z]'; then
      printf '%s' "$up" | grep -Eq 'NUMERIC[[:space:]]*\(10,[[:space:]]*2\)' \
        || fail "$rel" "$lineno" "money columns must be NUMERIC(10,2)"
    fi

    # constraints must be named, and named by prefix
    if printf '%s' "$up" | grep -Eq 'PRIMARY[[:space:]]+KEY|REFERENCES|[[:space:]]UNIQUE([[:space:]]|\()|[[:space:]]CHECK[[:space:]]*\('; then
      if ! printf '%s' "$up" | grep -Eq 'CREATE[[:space:]]+(UNIQUE[[:space:]]+)?INDEX'; then
        if ! printf '%s' "$up" | grep -Eq 'CONSTRAINT'; then
          fail "$rel" "$lineno" "constraint must be named: CONSTRAINT pk_/fk_/uq_/ck_<...> on one line"
        fi
      fi
    fi
    if printf '%s' "$up" | grep -Eq '\bCONSTRAINT[[:space:]]+[A-Z]'; then
      cname="$(printf '%s' "$code" | sed -nE 's/.*[Cc][Oo][Nn][Ss][Tt][Rr][Aa][Ii][Nn][Tt][[:space:]]+([A-Za-z0-9_]+).*/\1/p')"
      printf '%s' "$cname" | grep -Eq '^(pk|fk|uq|ck)_[a-z0-9_]+$' \
        || fail "$rel" "$lineno" "constraint '$cname' must start with pk_, fk_, uq_ or ck_ (lowercase)"
    fi

    # indexes must be named idx_ / uq_
    if printf '%s' "$up" | grep -Eq 'CREATE[[:space:]]+(UNIQUE[[:space:]]+)?INDEX'; then
      printf '%s' "$code" | grep -Eqi 'create[[:space:]]+(unique[[:space:]]+)?index[[:space:]]+(if[[:space:]]+not[[:space:]]+exists[[:space:]]+)?(idx|uq)_[a-z0-9_]+' \
        || fail "$rel" "$lineno" "index must be named idx_<table>_<columns> (uq_ for unique)"
    fi
  done < "$f"
done

if [ "$violations" -gt 0 ]; then
  echo "FAILED: $violations violation(s) in $checked file(s). See the data-schema skill."
  exit 1
fi
echo "OK: $checked migration(s) checked, no violations"
