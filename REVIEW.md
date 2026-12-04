# Review instructions

Review the pull request diff. Run three passes and tag every finding with its pass:
`[Bugs]`, `[Security]` or `[Compliance]`. Read `CLAUDE.md` first; it holds the project conventions.
Report findings only. Never approve or request changes, a human code owner decides.

## Passes

### Bugs
- Logic errors, broken edge cases, off-by-one, null handling, wrong status codes.
- JPA: lazy-loading outside a transaction, N+1 on list endpoints (needs `@EntityGraph` or fetch join),
  `@Data`, `@EqualsAndHashCode` or `@ToString` on an entity.
- Transactions: services own them, reads use `@Transactional(readOnly = true)`.
- Money must be `BigDecimal` / `NUMERIC(10,2)`, time must be `Instant` / `TIMESTAMPTZ`.
- Tests that were weakened, skipped, disabled or deleted to make a change pass.

### Security
- A non-public route without JWT authentication.
- Request bodies without `@Valid` and Bean Validation. Every client-controlled string (body, query, path,
  header) needs `@Size` and `@SafeText` (or `@Pattern`/`@Email`); sort fields need an allow-list; queries
  are parameterized. Bad input must be rejected with 400, not cleaned.
- A response that exposes a password, hash, secret, key, internal field or another user's data.
- Mapping written by hand instead of a MapStruct mapper.
- Secrets, tokens, passwords or PII in code, logs, error bodies or committed config.
- Entities returned from controllers, or error bodies built inside controllers
  (only `GlobalExceptionHandler` builds ErrorDetails).
- Auth (`auth-security` skill): a new public route, weak password hashing, a JWT secret with a default or
  literal value, a customer id taken from the request instead of the token, customer-owned data queried
  without the owner, a 403 where a 404 hides another user's resource, login errors that reveal whether an
  account exists, 401/403 not returned as ErrorDetails.
- A new dependency, admin UI or write API nobody asked for.

### Compliance
- Find the feature folder under `docs/features/<NNN>-<slug>/` that matches the branch or PR. The diff must
  match its `spec.md` (behaviour, acceptance criteria) and `plan.md` (files, order, tests).
  Flag code the plan does not cover and plan items that are missing. If the code departs from the plan,
  `plan.md` must be updated in the same PR.
- Layering: controller -> service -> repository. `customer` uses `catalog` only via `catalog.service` and
  `catalog.dto`. `catalog` never imports `customer`. `common` imports neither.
- Conventions: DTOs are records, MapStruct mappers use `CentralMapperConfig`, errors use
  `ResourceNotFoundException` / `BusinessRuleException` / `ConflictException` with an `ErrorCode`,
  paths use `ApiPaths.V1` with plural kebab-case, responses are wrapped in `ApiResponse`.
- Schema (`data-schema` skill): snake_case plural tables, named constraints (`pk_ fk_ uq_ ck_ idx_`),
  migration named `V<NNN>__<snake_case>.sql` with the next free number, no edit to a migration already on
  `main`, an index on every foreign key and list filter, `VARCHAR(n)` equal to the request `@Size`, seeds
  resolve ids by natural key, no DDL mixed with seed data.
- Tests: every new or changed endpoint has a happy-path and an error-path test, in the package that mirrors
  main. `@DataJpaTest` uses Testcontainers, never H2.
- Commit messages follow Conventional Commits.

## What Important means here
Reserve **Important** for findings that break behaviour, leak data, breach a policy above, or leave a new
endpoint without both tests. Everything else, such as naming, style preferences and small refactors, is a **Nit**.

## Cap the nits
Report at most five nits per review and summarize the rest as a count ("and 4 more nits").

## Do not report
- Formatting and whitespace (Spotless enforces it in CI).
- Anything the CI build or tests already catch.
- Flyway migrations that already exist on `main`.
- Files under `target/` and `docs/**` wording unless it contradicts the code.
- Issues in code the PR did not touch, unless the PR makes them worse.

## Output
1. Post inline comments on the exact lines for each Important finding, with the pass tag.
2. Post one summary comment: counts per pass and severity, then the Important findings, then up to five nits.
3. If there are no findings, say so in one line and state which spec and plan were checked.
