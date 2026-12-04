# Bakeby API

Backend for a multi-store bakery ordering app (portfolio MVP). Customer side only: the catalog (stores,
categories, products, variants, allergens, per-store availability) comes from Flyway seed migrations.
Java 25, Spring Boot 4.2, Maven, PostgreSQL 18, JPA, MapStruct, Lombok, Spring Security + JWT.

## Commands
- Postgres: `docker compose up -d` · reset: `docker compose down -v && docker compose up -d`
- Build, format check and all tests: `./mvnw verify` (needs Docker for Testcontainers)
- Fast compile: `./mvnw -q compile` · Format: `./mvnw spotless:apply` (CI fails on unformatted code)
- Run: `./mvnw spring-boot:run` (DB via `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`)

## Conventions
- Build in this order, don't jump ahead: catalog schema, seed data, catalog read APIs, then customer
  (JWT login, cart, checkout, orders).
- Standards live in skills; read the one that fits before touching that area: `api-endpoint` (flow, errors,
  input, output), `data-schema` (migrations, entities), `auth-security` (login, JWT, ownership).
- DTOs are `record`s in `dto`, named `*Request` / `*Response`. Requests use `@Valid @RequestBody`; every
  string input is `@Size` + `@SafeText` (rejects markup and control characters with a 400). Responses never
  carry secrets, hashes or entities.
- Mappers are MapStruct, always `@Mapper(config = CentralMapperConfig.class)`: request DTO -> entity and
  entity -> response DTO. No hand-written mapping.
- Lombok removes boilerplate: `@RequiredArgsConstructor` and `@Slf4j` on controllers and services,
  `@Getter`, `@Setter` and `@NoArgsConstructor(access = PROTECTED)` on entities. None on records.
- Entities extend `BaseEntity`, lazy `@ManyToOne`, `@EntityGraph` or fetch joins on lists. Repositories extend
  `BaseRepository`; use `getRequired(id, "Product")` for 404s.
- Services own transactions (`@Transactional(readOnly = true)` for reads).
- Errors: throw `ResourceNotFoundException` (404), `BusinessRuleException` (422) or `ConflictException` (409);
  add codes to `ErrorCode`. `GlobalExceptionHandler` builds `ErrorDetails`.
- REST: `ApiPaths.V1 + "/products"`, plural kebab-case paths, camelCase JSON, responses are wrapped in `ApiResponse`.
- Money is `NUMERIC(10,2)` / `BigDecimal` (INR), never `double`. Time is `TIMESTAMPTZ` / `Instant` (UTC).
- Schema: snake_case plural tables, FKs `<table>_id`, named constraints (`pk_ fk_ uq_ ck_ idx_`).
- Migrations: `V<NNN>__<snake_case>.sql`, next free number; seed data `V012__seed_stores.sql`.
  `ddl-auto` stays `validate`.
- Tests: `@DataJpaTest` + Testcontainers (no H2), `@WebMvcTest` for controllers, `@SpringBootTest` for key flows
  only. Every endpoint gets a happy-path and an error-path test. Tests mirror the main packages.
- Git: branch per change, small PRs, Conventional Commits (`feat(catalog): ...`).

## Formatting
`spotless-maven-plugin` in `pom.xml` formats Java with google-java-format (plus remove unused imports,
trim trailing whitespace, final newline). `spotless:check` is bound to `verify`; `spotless:apply` fixes it.

## Verifying your work
Before reporting any task done, run these and paste the output; don't say "should pass".
- `./mvnw verify` (Docker running): ends with `BUILD SUCCESS`, and `Tests run: N, Failures: 0, Errors: 0`.
- Format: `./mvnw spotless:check` is clean (`spotless:apply` fixes it).
- Rules: `bash scripts/check-api-rules.sh` and `bash scripts/check-schema-rules.sh` end with `OK` (a hook runs
  them after each Java or migration edit; CI runs them too).
- New or changed endpoint: run the app and call it (curl or the Postman CLI), and show the status and body.
- A failing test means fix the code, never the test. Never skip, disable or delete a test.
- Bug fix: write the failing test first, confirm it fails for the right reason, then make it pass.
- Hooks back this up: `git push` and `gh pr create` run `verify` first; a `feat/*` commit that changes
  `src/main` must also change `plan.md`; agents can't merge or push to `main`.

## Architecture
```
com.techspree.bakebyapi
  catalog/   catalog, read-only API (controller, service, repository, entity, dto, mapper)
  customer/  sign-up/login, cart, checkout, orders (same layers)
  common/    exception, config, persistence (BaseEntity, BaseRepository), dto (ApiResponse), web (ApiPaths)
```
- Flow is controller -> service -> repository. Controllers never call repositories or return entities.
- `customer` uses `catalog` only via `catalog.service` and `catalog.dto`. `catalog` never depends on `customer`.
  `common` depends on neither.

## How features get built
Each step is a skill in `.claude/skills`, and each output is approved by the user before the next step:
`/intent <idea>` -> `/spec` -> `/plan` -> `/build-feature`. Files live in `docs/features/<NNN>-<slug>/`
(`intent.md`, `spec.md`, `plan.md`). Don't write feature code without an approved plan. If the code departs
from the plan, update `plan.md` in the same commit.

## Things Claude gets wrong
- Never edit a Flyway migration already on `main`; add a new one. A hook blocks it
  (`BAKEBY_ALLOW_MIGRATION_EDIT=1` only for a deliberate local reset).
- No `@Data`, `@EqualsAndHashCode` or `@ToString` on entities (breaks lazy loading and JPA identity).
- No admin UI or write API, and no new dependency, unless the user asks. Keep the MVP minimal.
- Never read, print or write secrets (`.env*` except `.env.example`, `application-local|prod|secret*`, keys,
  certs, `.pgpass`, `.netrc`, `printenv`/`env`). Config uses env vars; hooks enforce this.
- No `try/catch` or error bodies in controllers or services: throw typed exceptions and let
  `GlobalExceptionHandler` respond. Don't loosen the Spotless config in `pom.xml`.
- Implementer, tester, reviewer and verifier stay in their lane; `role-guard.sh` blocks cross-edits.
  Overrides are for the user only: `BAKEBY_ALLOW_ROLE_EDIT`, `BAKEBY_SKIP_PLAN_SYNC`, `BAKEBY_SKIP_VERIFY`,
  `BAKEBY_ALLOW_MERGE`, `BAKEBY_ALLOW_PUSH_MAIN`. `BAKEBY_LOCK_TESTS=1` locks `src/test/**` for a fix task.
- Text files use LF, no trailing whitespace (except Markdown), one final newline. Hooks in `.claude/hooks`
  format files after edits and run `spotless:apply compile` at end of turn.

When Claude makes the same mistake twice, add the correction here. Keep this file under a page.
