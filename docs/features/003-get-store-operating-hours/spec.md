# 003 Get store operating hours: Spec

- **Status:** approved
- **Date:** 2026-12-06
- **Intent:** [intent.md](./intent.md)

## 1. Flagged concerns
| ID | Severity | Concern | Affects | Decider |
|----|----------|---------|---------|---------|
| C-1 | high | **Depends on feature 002, which is not merged.** The entity `StoreOperatingHours`, `StoreOperatingHoursRepository`, `OpeningHoursResponse`, the `StoreMapper` hours mappings, the 7-day builder in `StoreService.getStore`, and the `NoResourceFoundException` handler all live only on `feat/002-get-store` (PR not merged to `main`). This feature cannot be built on `main` today. **Provisional choice:** cut the 003 branch from `feat/002-get-store`, or from `main` after 002 merges, and do not open the 003 PR before 002 is merged. | 2, 5 | rtyagi412 (sequencing) |
| C-2 | medium | **New public route.** `GET /api/v1/stores/*/operating-hours` joins the single public allow-list in `SecurityConfig`. auth-security says a new public route is a spec decision and a review item. The matcher is GET-only and names the exact path shape (one `{storeId}` segment, then the literal `operating-hours`), so other methods, `/stores/{storeId}/products` and deeper paths such as `/stores/{storeId}/operating-hours/x` stay default deny (401). Feature 002 AC-13 (`/stores/{id}/products` gives 401) must still pass. | 3, 5, 7, AC-9 | rtyagi412 (policy owner of auth-security) |
| C-3 | medium | **Touches feature 002 code.** The intent asks to reuse the 7-day assembly and not duplicate it (Risks). That needs `StoreService.getStore` refactored to call a shared private method, with no change in its behaviour. **Provisional choice:** extract `weekFor(UUID storeId)` (private, in `StoreService`); `getStore` and `getOperatingHours` both call it. All 002 acceptance criteria for `getStore` stay as the regression guard (AC-10). | 5, AC-10 | rtyagi412 |
| C-4 | low | **Inactive and unknown stores look the same.** Same rule as 002 C-4: both give 404 `NOT_FOUND`, `detail` "Store not found", same body, and the id is never echoed. The service checks existence with an active-only query; `BaseRepository.getRequired` would find inactive rows, so it is not used. | 5, 6, AC-7, AC-8 | rtyagi412 (accepted with the intent) |
| C-5 | low | **Times are store-local with no time zone in the response** (V003; same as 002 C-5). No "open now" is computed (intent non-goal). A client comparing to "now" must use the store's local time. | 3, 10 | rtyagi412 (accepted with the intent) |
| C-6 | low | **Intent Status is still `draft`.** The spec skill requires an accepted intent. The product owner confirmed the intent summary in the `/intent` round and then ran `/spec 003`, so this spec treats that as acceptance. Set the intent's Status to accepted when approving this spec. | 1 | rtyagi412 |

## 2. Overview
Adds a public, read-only `GET /api/v1/stores/{storeId}/operating-hours`. It returns only the weekly hours of one active store: exactly 7 entries, Monday to Sunday, each with the same four fields as the `openingHours` entries of `GET /api/v1/stores/{storeId}`. A day with no hours row is shown as closed. An unknown or inactive store gives 404, and a malformed id gives 400. `GET /api/v1/stores/{storeId}` is unchanged.

Components touched:
- **`catalog` module:**
  - `StoreController.getOperatingHours` and `StoreService.getOperatingHours`
  - `StoreService`: the 7-day assembly moves into a private `weekFor(UUID)` shared with `getStore` (C-3)
  - `StoreRepository.existsByIdAndActiveTrue`
  - no new DTO, entity, mapper method or repository for hours: `OpeningHoursResponse`, `StoreOperatingHours`, `StoreOperatingHoursRepository` and `StoreMapper` are reused
- **`common` module:** `SecurityConfig`: one allow-list entry (C-2)
- **Tables (read):** `stores` and `store_operating_hours`. No migration.

## 3. API contract
### `GET /api/v1/stores/{storeId}/operating-hours`
- **Purpose:** get one active store's weekly operating hours without the rest of the store's details. (R-1, R-2, R-3, R-4, R-5)
- **Auth:** none (public, GET only). (R-1, C-2)
- **Service capability:** `StoreService.getOperatingHours(UUID storeId)`; the controller method has the same name. Javadoc: "Gets an active store's operating hours for each day of the week, Monday to Sunday." plus `@throws ResourceNotFoundException if no active store has this id`. Named `get` (not `list`) because it is one resource, a store's weekly schedule, and a missing store is a 404 (api-endpoint: Service methods).
- **Path params:**
  | Name | Type | Required | Default | Rules |
  |------|------|----------|---------|-------|
  | `storeId` | UUID (string, canonical 8-4-4-4-12 hex) | yes | none | Bound as `java.util.UUID`; anything else gives 400 |

  Query parameters are not used and are ignored.
- **Response 200** (`application/json`, wrapped in `ApiResponse`, no `page` key):
  ```json
  {
    "data": [
      { "dayOfWeek": "MONDAY", "closed": false, "opensAt": "09:00", "closesAt": "21:00" },
      { "dayOfWeek": "TUESDAY", "closed": false, "opensAt": "09:00", "closesAt": "21:00" },
      "... WEDNESDAY to SATURDAY ...",
      { "dayOfWeek": "SUNDAY", "closed": true, "opensAt": null, "closesAt": null }
    ]
  }
  ```
  - `data` is a bare array of exactly 7 entries, in order `MONDAY` through `SUNDAY` (`java.time.DayOfWeek` names).
  - `closed` is a boolean. `opensAt` and `closesAt` are `"HH:mm"` strings in the store's local time when `closed` is `false`, and both `null` when `closed` is `true`. All four keys are always present.
  - The closed Sunday shows the shape only; every seeded store is open all 7 days, 09:00 to 21:00.
  - The response has no other fields: no store id or details, no `isActive`, `createdAt`, `updatedAt`, hours row ids, "open now" flag or time zone.
- **Errors** (body is `ErrorDetails`: `status`, `title`, `detail`, `code`, plus `errors[]` of `{ field, message }` for validation):
  | Status | When | `code` |
  |--------|------|--------|
  | 400 | `storeId` is not a UUID (e.g. `abc`, `123`, `<script>`). `errors[0]` is `{ "field": "storeId", "message": "must be a valid UUID" }`; the value is not echoed. | `VALIDATION_FAILED` |
  | 401 | any method other than GET on `/api/v1/stores/{storeId}/operating-hours`, or a deeper path under it (default deny) | `UNAUTHENTICATED` |
  | 404 | no store has this id, or the store is inactive. Same body for both: `detail` "Store not found" | `NOT_FOUND` |
  | 500 | unexpected failure (fixed generic message, no internals) | `INTERNAL_ERROR` |

`GET /api/v1/stores/{storeId}` keeps its contract from feature 002, including its `openingHours` field.

## 4. Data model
No new tables, columns, indexes or entities. Reads existing tables (see 002 spec section 4 for the full column list):

| Table | Column | Type | Null | Default | Constraint / index |
|-------|--------|------|------|---------|--------------------|
| stores | id, is_active | UUID, BOOLEAN | not null | | `pk_stores` serves the existence check by id |
| store_operating_hours | store_id | UUID | not null | | `uq_store_operating_hours_store_id_day_of_week` leads with `store_id` and serves the hours lookup |
| store_operating_hours | day_of_week, opening_time, closing_time, is_closed | SMALLINT, TIME, TIME, BOOLEAN | per V003 | | `ck_store_operating_hours_*` as in V003 |

- **Repositories:** `StoreRepository` gains `boolean existsByIdAndActiveTrue(UUID id)` (derived query, no string SQL). The existing `StoreOperatingHoursRepository.findByStoreIdOrderByDayOfWeek(UUID)` is reused.
- **Migrations:** none. **Seed data:** none added (V004 seeds all 7 days, 09:00 to 21:00, for every store). **Existing data impact:** none.

## 5. Behaviour and business rules
- **Active only (R-4):** `StoreService.getOperatingHours` calls `existsByIdAndActiveTrue(storeId)`. When false, it throws `ResourceNotFoundException("Store", storeId)`, and `GlobalExceptionHandler` returns 404 `NOT_FOUND` with `detail` "Store not found" (C-4). Unknown and inactive ids behave the same. The store row is not loaded, because only the hours are returned.
- **Weekly hours (R-2, R-3):**
  - `weekFor(storeId)` loads the rows with `findByStoreIdOrderByDayOfWeek(storeId)` and builds exactly 7 entries, `MONDAY` (day 1) to `SUNDAY` (day 7), exactly as `getStore` does today.
  - A day with a row maps through `StoreMapper.toOpeningHoursResponse`. A day with no row maps through `StoreMapper.closedDay(DayOfWeek)`: `{closed: true, opensAt: null, closesAt: null}`. A row with `is_closed = TRUE` is closed with null times.
  - `getStore` is changed only to call `weekFor` (C-3); its output is byte-for-byte the same as before.
  - No hand-written mapping and no `new …Response(` in the service (api-endpoint: Mapping).
- **Validation (R-5):** `storeId` is a typed `UUID` path variable. A non-UUID raises `MethodArgumentTypeMismatchException`, which the existing `GlobalExceptionHandler` turns into 400 `VALIDATION_FAILED` with `errors[0].field = "storeId"` and message "must be a valid UUID". No `String` path variable is added, so no `@SafeText` is needed.
- **Security (R-1, C-2):** `SecurityConfig` adds `ApiPaths.V1 + "/stores/*/operating-hours"` to the GET `permitAll()` matchers next to `/stores` and `/stores/*`. In Spring's path pattern, `*` matches one segment, so only `/stores/{x}/operating-hours` matches. Everything else stays `anyRequest().authenticated()`.
- **Routing:** `@GetMapping("/{storeId}/operating-hours")` on `StoreController` (under `ApiPaths.V1 + "/stores"`), returning `ApiResponse.of(storeService.getOperatingHours(storeId))`. The controller holds no logic and no `try/catch`.
- **Transactions:** `getOperatingHours` is `@Transactional(readOnly = true)` and runs two queries: the existence check, then the hours. No lazy loading, no N+1.
- **Logging:** `storeId` and outcome only, at debug. Never addresses or phones.

No state transitions.

## 6. Edge cases and error handling
| Req | Situation | System behaviour | Response |
|-----|-----------|------------------|----------|
| R-4 | Random UUID that matches no store | not found | 404 `NOT_FOUND`, `detail` "Store not found" |
| R-4 | Id of a store with `is_active = FALSE` | treated as not found | 404, body identical to the unknown-id case |
| R-3 | Store has rows for some days only (e.g. no Sunday row) | missing day filled as closed | 200, 7 entries, `SUNDAY` closed with null times |
| R-3 | Store has no hours rows at all | all days filled as closed | 200, 7 entries, all `closed: true` |
| R-2 | Row with `is_closed = TRUE` | closed day | 200, that day `closed: true` with null times |
| R-5 | `storeId` = `abc`, `123`, `<script>` (URL-encoded) | rejected, not cleaned | 400 `VALIDATION_FAILED`, `errors[0].field = "storeId"`, value not echoed |
| R-1 | `POST`/`PUT`/`DELETE` on `/api/v1/stores/{storeId}/operating-hours` without auth | default deny | 401 `UNAUTHENTICATED` |
| R-1 | `GET /api/v1/stores/{storeId}/operating-hours/x` or `/stores/{storeId}/products` without auth | not on the allow-list | 401 `UNAUTHENTICATED` |
| R-6 | `GET /api/v1/stores/{storeId}` | unchanged | 200 as in feature 002 |
| — | Database unavailable or unexpected error | generic handler | 500 `INTERNAL_ERROR`, no stack trace or SQL |

## 7. Policy and non-functional compliance
| Policy / requirement | Source | How the spec meets it |
|----------------------|--------|-----------------------|
| Default deny; public routes in one allow-list, GET only | auth-security: Routes | one GET-only entry added to the existing allow-list (C-2) |
| 401/403 as `ErrorDetails` | auth-security | unchanged entry point and access-denied handler |
| Controller -> service -> repository; no entities out | api-endpoint: Flow | `StoreController.getOperatingHours` -> `StoreService.getOperatingHours` -> repositories; returns `List<OpeningHoursResponse>` |
| Capability naming, `get` = one resource, 404 if missing | api-endpoint: Service methods | `getOperatingHours(UUID storeId)` with Javadoc and `@throws` |
| Paths from `ApiPaths.V1`, plural kebab-case | api-endpoint, CLAUDE.md | `/stores/{storeId}/operating-hours` |
| Errors thrown as typed exceptions, built only in `GlobalExceptionHandler` | api-endpoint: Errors | `ResourceNotFoundException`; no new handler needed |
| No echo of input in errors | api-endpoint: Input | fixed `detail`; type-mismatch message names the type, not the value |
| Ids are `UUID` | api-endpoint (updated in 002 B1) | `UUID` path variable |
| Success wrapped in `ApiResponse`; no internal fields | api-endpoint: Output | `ApiResponse.of(list)`; `OpeningHoursResponse` has no audit or row-id fields |
| MapStruct, no hand mapping | api-endpoint: Mapping | existing `StoreMapper` methods reused |
| Index for each access pattern; none unused | data-schema: Indexes | `pk_stores`, `uq_store_operating_hours_store_id_day_of_week`; no new index |
| No migration edits; none needed | data-schema: Migrations | no migration |
| Parameterized queries, no N+1 | data-schema: Queries | derived queries; two per call |
| No secrets or PII in logs | auth-security: Logging | `storeId` and outcome only |
| No new dependency, no write API | CLAUDE.md | none added |
| Tests: Testcontainers (never H2); `@WebMvcTest` happy and error paths | CLAUDE.md | see section 8 |

## 8. Acceptance criteria
Seed data from V002 and V004 is assumed unless a criterion adds rows. `<sector-15 id>` means the `id` of the store with code `sector-15`, read from the database or from `GET /api/v1/stores`.

- **AC-1** (R-1) Given no `Authorization` header, when `GET /api/v1/stores/<sector-15 id>/operating-hours` is called, then the status is 200 and the content type is `application/json`.
- **AC-2** (R-2) Given the seeded store `sector-15`, when its operating hours are fetched, then `data` has 7 entries whose `dayOfWeek` values are, in order, `MONDAY`, `TUESDAY`, `WEDNESDAY`, `THURSDAY`, `FRIDAY`, `SATURDAY`, `SUNDAY`, and each has `closed: false`, `opensAt: "09:00"` and `closesAt: "21:00"`.
- **AC-3** (R-2, R-6) Given the seeded store `sector-15`, when its operating hours are fetched, then `data` is an array, the response has no `page` key, and each entry has exactly the keys `dayOfWeek`, `closed`, `opensAt` and `closesAt`. The JSON contains none of `id`, `isActive`, `active`, `createdAt`, `updatedAt`, `name`, `phone`.
- **AC-4** (R-2) Given an active store whose `SUNDAY` row has `is_closed = TRUE` and null times, when its hours are fetched, then the `SUNDAY` entry is `{dayOfWeek: "SUNDAY", closed: true, opensAt: null, closesAt: null}` and all four keys are present.
- **AC-5** (R-3) Given an active store with rows for Monday to Saturday only, when its hours are fetched, then `data` still has 7 entries and `SUNDAY` is `closed: true` with null `opensAt` and `closesAt`.
- **AC-6** (R-3) Given an active store with no hours rows, when its hours are fetched, then `data` has 7 entries, all `closed: true` with null times, Monday to Sunday in order.
- **AC-7** (R-4) Given a random UUID that is no store's id, when `GET /api/v1/stores/{that id}/operating-hours` is called, then the status is 404 and the body is `ErrorDetails` with `code` `NOT_FOUND` and `detail` "Store not found".
- **AC-8** (R-4) Given a store with `is_active = FALSE`, when its hours are fetched by its id, then the status is 404 and the body is identical to the AC-7 body: same `status`, `title`, `detail` and `code`, no `errors` key, and the id is not echoed.
- **AC-9** (R-1) When `POST`, `PUT` or `DELETE` is sent to `/api/v1/stores/<sector-15 id>/operating-hours`, or `GET` is sent to `/api/v1/stores/<sector-15 id>/operating-hours/x` or `/api/v1/stores/<sector-15 id>/products`, without a token, then each gets 401 with `ErrorDetails` `code` `UNAUTHENTICATED`.
- **AC-10** (R-6) Regression: `GET /api/v1/stores/<sector-15 id>` still returns the same body as before this feature, including the 7-entry `openingHours`. All feature 002 tests for `getStore` stay green, and `GET /api/v1/stores` still returns 200 with the 11 active stores.
- **AC-11** (R-5) When `storeId` is `abc`, `123` or `<script>` (URL-encoded), then each request to `/api/v1/stores/{storeId}/operating-hours` gets 400 `VALIDATION_FAILED` with `errors[0].field` "storeId" and `errors[0].message` "must be a valid UUID", and the body does not echo the value sent.
- **AC-12** (R-7) `bash scripts/check-api-rules.sh` and `bash scripts/check-schema-rules.sh` both end with `OK`, `./mvnw verify` ends with `BUILD SUCCESS`, and no Java source outside `StoreService` builds the 7-day list (a single shared `weekFor`).

## 9. Traceability
| Req | Intent source | Spec section | Acceptance criteria |
|-----|---------------|--------------|---------------------|
| R-1 Public, read-only, GET-only `GET /api/v1/stores/{storeId}/operating-hours`, no login, base path `/api/v1` | Summary; Requirements [Must] 1; Constraints | 3, 5, 7 | AC-1, AC-9 |
| R-2 `data` is 7 entries Monday to Sunday, each `{dayOfWeek, closed, opensAt, closesAt}` (same as `OpeningHoursResponse`), store-local `HH:mm`, null when closed | Desired Outcome; Requirements [Must] 2 | 3, 5 | AC-2, AC-3, AC-4 |
| R-3 A day with no hours row is shown as closed | Requirements [Must] 3; Assumptions | 5, 6 | AC-5, AC-6 |
| R-4 Unknown and inactive store give the same 404; inactive not revealed | Requirements [Must] 4; Risks | 3, 5, 6 | AC-7, AC-8 |
| R-5 A `storeId` that is not a valid UUID gives 400 | Requirements [Must] 4 | 3, 5, 6 | AC-11 |
| R-6 Only the hours list is returned (no store details, "open now", timezone, delivery data); `GET /api/v1/stores/{storeId}` is unchanged | Summary; Scope in/out; Success Criteria | 2, 3, 6 | AC-3, AC-10 |
| R-7 `ApiResponse` and `ErrorDetails` per the API, security and data standards; reuse the 7-day logic without duplication | Requirements [Must] 5; Constraints; Risks | 5, 7 | AC-12 |
| R-8 Problem: a client holding the store can refresh hours without refetching all details | Problem & Motivation | 2, 3 | AC-1, AC-2 |

Intent Open Questions: none. Intent Success Criteria map one to one to AC-2, AC-4, AC-5/AC-6, AC-7/AC-8, AC-11, AC-1 and AC-10.

## 10. Non-goals
- Changing or removing `openingHours` from `GET /api/v1/stores/{storeId}`.
- An "open now" indicator, next-opening time, time zone, holiday or date-specific hours, or overnight opening (V003 forbids it).
- Delivery zones, fees, minimum order amounts, products or categories.
- Any write API or admin UI, any new table, column, migration or dependency.
- Query parameters, filtering or a single-day variant (`/operating-hours/{day}`).
- Handling other Spring MVC client errors (405, 406, missing parameter); only what 002 already handles.
