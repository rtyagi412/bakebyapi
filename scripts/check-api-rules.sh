#!/usr/bin/env bash
# Deterministic API/architecture rules check (grep based, no dependencies, no network).
# Usage: scripts/check-api-rules.sh            check every file under src/main/java
#        scripts/check-api-rules.sh <file>...  check only the given files
# Prints one VIOLATION line per problem and exits 1 if there is any, 0 otherwise.
# Backs the `api-endpoint` skill. Run by .claude/hooks/api-rules.sh after each edit and by CI.
set -u

cd "$(dirname "$0")/.." || exit 1

if [ $# -gt 0 ]; then
  files=("$@")
else
  [ -d src/main/java ] || { echo "OK: no src/main/java yet"; exit 0; }
  files=()
  while IFS= read -r f; do files+=("$f"); done < <(find src/main/java -name '*.java' | sort)
fi

violations=0
checked=0

fail() { # fail <file> <rule>
  echo "VIOLATION $1: $2"
  violations=$((violations + 1))
}

# has <regex> <file>: file contains a match
has() { grep -Eq -- "$1" "$2"; }

for f in "${files[@]}"; do
  [ -f "$f" ] || continue
  n="$(printf '%s' "$f" | sed 's#\\#/#g')"
  case "$n" in *src/main/java/*.java) ;; *) continue ;; esac
  name="$(basename "$n")"
  [ "$name" = "package-info.java" ] && continue
  checked=$((checked + 1))
  rel="src/main/java/${n##*src/main/java/}"

  # --- module boundaries ---------------------------------------------------------------------
  case "$rel" in
    */common/*)
      has 'import com\.techspree\.bakebyapi\.(catalog|customer)\.' "$f" \
        && fail "$rel" "common must not depend on catalog or customer" ;;
    */catalog/*)
      has 'import com\.techspree\.bakebyapi\.customer\.' "$f" \
        && fail "$rel" "catalog must not depend on customer" ;;
    */customer/*)
      has 'import com\.techspree\.bakebyapi\.catalog\.(controller|repository|entity|mapper)\.' "$f" \
        && fail "$rel" "customer may use catalog only via catalog.service and catalog.dto" ;;
  esac

  # --- ErrorDetails is built in one place only -------------------------------------------------
  case "$rel" in
    */common/exception/*) ;;
    *) has 'ProblemDetail|new[[:space:]]+ErrorDetails[[:space:]]*\(' "$f" \
         && fail "$rel" "only GlobalExceptionHandler builds ErrorDetails (and ProblemDetail is not used); throw a typed exception" ;;
  esac

  # --- auth and security (auth-security skill) -------------------------------------------------
  has 'NoOpPasswordEncoder|MessageDigest\.getInstance\([[:space:]]*"(MD5|SHA-?1)"' "$f" \
    && fail "$rel" "weak password hashing; use the delegating encoder (BCrypt or Argon2)"
  has 'SignatureAlgorithm\.NONE|Algorithm\.none\(|"alg"[[:space:]]*:[[:space:]]*"none"' "$f" \
    && fail "$rel" "unsigned JWTs (alg none) are forbidden"
  has '(new[[:space:]]+(java\.util\.)?Random[[:space:]]*\(|Math\.random\(\))' "$f" \
    && fail "$rel" "use SecureRandom for anything that must be unguessable"
  grep -Ei '(secret|signingkey|jwtkey|privatekey|apikey)[A-Za-z_]*[[:space:]]*=[[:space:]]*"[^"]{8,}"' "$f" \
    | grep -Evq '\$\{|@Value' \
    && fail "$rel" "hard-coded secret; read it from an environment variable"
  grep -Ei '\blog(ger)?\.(trace|debug|info|warn|error)\(' "$f" \
    | grep -Eiq 'password|passwd|token|authorization|secret' \
    && fail "$rel" "log line mentions a password, token, authorization header or secret; log ids and codes only"

  # --- layer rules -----------------------------------------------------------------------------
  case "$rel" in
    */controller/*)
      has 'import com\.techspree\.bakebyapi\.[a-z]+\.(repository|entity)\.' "$f" \
        && fail "$rel" "controller must not use repositories or entities (controller -> service -> repository)"
      has '\bcatch[[:space:]]*\(' "$f" \
        && fail "$rel" "controller must not catch exceptions; throw typed exceptions, GlobalExceptionHandler responds"
      has '\bnew[[:space:]]+[A-Z][A-Za-z0-9]*Response[[:space:]]*\(' "$f" \
        && fail "$rel" "map with a MapStruct mapper, do not build response DTOs by hand"
      grep -E '@RequestBody' "$f" | grep -Evq '@Valid' \
        && fail "$rel" "@RequestBody must be @Valid"
      grep -E '@(RequestParam|PathVariable|RequestHeader)' "$f" | grep -E '\bString\b' \
        | grep -Evq '@(SafeText|Pattern|Email)' \
        && fail "$rel" "String @RequestParam/@PathVariable/@RequestHeader needs @SafeText (or @Pattern) and @Size"
      grep -E '@(RequestParam|PathVariable)' "$f" | grep -Eq '\b(customerId|userId)\b' \
        && fail "$rel" "the customer comes from the JWT, never from a parameter"
      grep -E 'Mapping\(' "$f" | grep -Eq '"/api' \
        && fail "$rel" "use ApiPaths.V1 + \"/...\" instead of a hard-coded /api path" ;;
    */service/*)
      has 'import com\.techspree\.bakebyapi\.[a-z]+\.controller\.' "$f" \
        && fail "$rel" "service must not depend on controllers"
      has '\bnew[[:space:]]+[A-Z][A-Za-z0-9]*Response[[:space:]]*\(' "$f" \
        && fail "$rel" "map with a MapStruct mapper, do not build response DTOs by hand" ;;
    */dto/*)
      has 'import com\.techspree\.bakebyapi\.[a-z]+\.entity\.' "$f" \
        && fail "$rel" "DTOs must not reference entities" ;;
    */entity/*)
      has '^[[:space:]]*@(Data|EqualsAndHashCode|ToString)\b|import lombok\.(Data|EqualsAndHashCode|ToString);' "$f" \
        && fail "$rel" "no @Data, @EqualsAndHashCode or @ToString on entities" ;;
    */mapper/*)
      has 'config[[:space:]]*=[[:space:]]*CentralMapperConfig\.class' "$f" \
        || fail "$rel" "mapper must be @Mapper(config = CentralMapperConfig.class)" ;;
  esac

  # --- DTO naming rules ------------------------------------------------------------------------
  case "$rel" in
    */dto/*Response.java)
      grep -Eiq 'password|passwd|secret|hash|salt|apikey|api_key|private_?key' "$f" \
        && fail "$rel" "response DTO has a sensitive-looking field (password, secret, hash, salt, key)" ;;
    */dto/*Request.java)
      has '\b(customerId|userId)\b' "$f" \
        && fail "$rel" "the customer comes from the JWT, never from a request field"
      if has 'String[[:space:]]+[a-z][A-Za-z0-9]*[[:space:]]*[,)]' "$f" && ! has '@(SafeText|Pattern|Email)' "$f"; then
        fail "$rel" "String fields in a request record need @SafeText (or @Pattern/@Email) and @Size"
      fi ;;
  esac
done

if [ "$violations" -gt 0 ]; then
  echo "FAILED: $violations violation(s) in $checked file(s). See the api-endpoint and auth-security skills."
  exit 1
fi
echo "OK: $checked file(s) checked, no violations"
