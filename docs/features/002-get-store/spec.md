# 002 Get store details: Spec

- **Status:** Approved
- **Date:** 2026-12-04
- **Intent:** [intent.md](./intent.md)

## 1. Flagged concerns
| ID | Severity | Concern | Affects | Decider |
|----|----------|---------|---------|---------|
| C-1 | medium | **Accepted 2026-12-04 (rtyagi412). New public route.** `GET /api/v1/stores/{storeId}` joins the single public allow-list in `SecurityConfig`, as the intent requires. auth-security says adding a public route is a spec decision and a review item. The matcher is GET-only and matches exactly one path segment after `/stores/` (`ApiPaths.V1 + "/stores/*"`). So `POST`/`PUT`/`DELETE /api/v1/stores/{storeId}` and deeper paths such as `/api/v1/stores/{storeId}/products` stay default deny (401). | 3, 5, 7 | rtyagi412 (policy owner) |
| C-2 | medium | **Decided 2026-12-04 (rtyagi412): `UUID`, and the api-endpoint skill is updated to say ids are `UUID` (plan B1). Policy wording conflicted with the schema.** api-endpoint says "ids are `@Positive Long`" for path variables. data-schema and V001 make every primary key a `UUID` (`uuidv7()`), and feature 001 already returns `id` as a UUID string. Both cannot hold. **Provisional choice:** `storeId` is bound as `java.util.UUID`, and a value that is not a UUID is rejected with 400 through the existing type-mismatch handler. The api-endpoint skill should be updated to say "ids are `UUID`". | 3, 6, 7 | rtyagi412 (policy owner of api-endpoint) |
| C-3 | low | **Scope addition (decided 2026-12-04, rtyagi412).** A URL that matches no handler currently falls into the catch-all and returns 500 `INTERNAL_ERROR`, logged at ERROR (non-blocking finding on PR #3). This feature maps `NoResourceFoundException` to 404 `NOT_FOUND`, logged at debug, not error. Other Spring MVC client errors (405, 406, missing parameter, unreadable body) stay a separate follow-up. | 3, 5, 6 | rtyagi412 (decided) |
| C-4 | low | **Inactive and unknown stores look the same.** Both give 404 with the same body (`detail` "Store not found"), so a caller cannot tell whether an inactive store exists (intent Constraints). `BaseRepository.getRequired` cannot be used, because it would find inactive rows. The service uses an active-only lookup and throws `ResourceNotFoundException` itself. The rejected `storeId` is never echoed in the body. | 5, 6 | rtyagi412 (accepted with the intent) |
| C-5 | low | **Opening times are store-local with no time zone in the response** (V003: "Times are the store's local time"). All stores are in Faridabad (IST) today. A client that compares them to "now" must use the store's local time. No "open now" indicator is computed (intent non-goal). | 3, 10 | rtyagi412 (accepted with the intent) |

## 2. Overview
Adds a public, read-only `GET /api/v1/stores/{storeId}`. It returns one active store's details: the nine fields the list already returns, plus its weekly opening hours for all 7 days, Monday to Sunday. An inactive or unknown store gives 404, and a malformed id gives 400. It also maps "no handler for this URL" to 404 instead of 500 (C-3).

Components touched:
- **`catalog` module:**
  - new read-only `StoreOperatingHours` entity and `StoreOperatingHoursRepository`
  - `StoreRepository.findByIdAndActiveTrue`
  - `StoreService.getStore` and `StoreController.getStore`
  - new `StoreDetailResponse` and `OpeningHoursResponse` records
  - `StoreMapper` gains the detail and opening-hours mappings
- **`common` module:**
  - `SecurityConfig`: one allow-list entry
  - `GlobalExceptionHandler`: a `NoResourceFoundException` handler
- **Tables (read):** `stores` and `store_operating_hours`. No migration.

## 3. API contract
### `GET /api/v1/stores/{storeId}`
- **Purpose:** get one active store's details and weekly opening hours, so a customer can decide whether and when to order from it. (R-1, R-2, R-3, R-4)
- **Auth:** none (public, GET only). (R-1, C-1)
- **Service capability:** `StoreService.getStore(UUID storeId)`. The controller method has the same name. Javadoc: "Gets an active store's contact details and its opening hours for each day of the week." plus `@throws ResourceNotFoundException if no active store has this id`.
- **Path params:**
  | Name | Type | Required | Default | Rules |
  |------|------|----------|---------|-------|
  | `storeId` | UUID (string in canonical 8-4-4-4-12 hex form) | yes | none | Bound as `java.util.UUID`; anything else gives 400 (C-2) |

  Query parameters are not used and are ignored.
- **Response 200** (`application/json`, wrapped in `ApiResponse` with no `page` key):
  ```json
  {
    "data": {
      "id": "0193a1b2-...-uuid (string, UUID)",
      "name": "Bakeby Sector 15 (string)",
      "code": "sector-15 (string)",
      "addressLine1": "Shop 12, Sector 15 Market (string)",
      "addressLine2": "Near Ajronda Chowk (string or null)",
      "city": "Faridabad (string)",
      "state": "Haryana (string)",
      "pincode": "121007 (string)",
      "phone": "+91 129 4000 1001 (string)",
      "openingHours": [
        { "dayOfWeek": "MONDAY", "closed": false, "opensAt": "09:00", "closesAt": "21:00" },
        { "dayOfWeek": "TUESDAY", "closed": false, "opensAt": "09:00", "closesAt": "21:00" },
        "... WEDNESDAY to SATURDAY ...",
        { "dayOfWeek": "SUNDAY", "closed": true, "opensAt": null, "closesAt": null }
      ]
    }
  }
  ```
  - The first nine fields have the same names, types and meaning as one item of `GET /api/v1/stores`. `addressLine2` is `null` when it is absent, and the key is always present.
  - `openingHours` always has exactly 7 entries, in order `MONDAY` through `SUNDAY` (`java.time.DayOfWeek` names).
  - `closed` is a boolean. `opensAt` and `closesAt` are `"HH:mm"` strings in the store's local time when `closed` is `false`, and both `null` when `closed` is `true`. All four keys are always present.
  - The example's closed Sunday shows the shape only; every seeded store is open all 7 days, 09:00 to 21:00.
  - The response has no other fields: no `isActive`, `createdAt`, `updatedAt` or hours row ids, and no delivery-zone, fee or minimum-order data.
- **Errors** (body is `ErrorDetails`: `status`, `title`, `detail`, `code`, plus `errors[]` of `{ field, message }` for validation):
  | Status | When | `code` |
  |--------|------|--------|
  | 400 | `storeId` is not a UUID (e.g. `abc`, `123`, `<script>`). `errors[0]` is `{ "field": "storeId", "message": "must be a valid UUID" }`, and the value is not echoed. | `VALIDATION_FAILED` |
  | 401 | any method other than GET on `/api/v1/stores/{storeId}`, or a deeper path under it (default deny) | `UNAUTHENTICATED` |
  | 404 | no store has this id, or the store is inactive. Same body for both: `detail` "Store not found" | `NOT_FOUND` |
  | 500 | unexpected failure (fixed generic message, no internals) | `INTERNAL_ERROR` |

### Cross-cutting: unmatched URLs (C-3)
- A request that passes security but matches no handler (`NoResourceFoundException`) returns `404` `ErrorDetails` with `code` `NOT_FOUND` and the fixed `detail` "Resource not found". The requested path is not echoed.
- Today this is reachable only by an authenticated caller, or by a public-pattern URL with no handler.

## 4. Data model
No new tables, columns or indexes. Reads existing tables:

| Table | Column | Type | Null | Default | Constraint / index |
|-------|--------|------|------|---------|--------------------|
| stores | id, name, code, address_line_1, address_line_2, city, state, pincode, phone, is_active | as in V001 | address_line_2 nullable only | as in V001 | `pk_stores` serves the lookup by id |
| store_operating_hours | id | UUID | not null | uuidv7() | `pk_store_operating_hours` |
| store_operating_hours | store_id | UUID | not null | | `fk_store_operating_hours_store_id`. `uq_store_operating_hours_store_id_day_of_week` leads with `store_id` and serves the lookup by store (V003 comment) |
| store_operating_hours | day_of_week | SMALLINT | not null | | `ck_store_operating_hours_day_of_week` (1 to 7, ISO: 1 = Monday) |
| store_operating_hours | opening_time, closing_time | TIME | null | | `ck_store_operating_hours_closed_times`, `ck_store_operating_hours_closing_after_opening` |
| store_operating_hours | is_closed | BOOLEAN | not null | FALSE | |
| store_operating_hours | created_at, updated_at | TIMESTAMPTZ | not null | now() | mapped by `BaseEntity` |

- **Entity:** `StoreOperatingHours` maps `store_operating_hours` exactly (`@Column(name = …, nullable = …)` as in V003) and extends `BaseEntity`. It is read-only: `@Getter`, `@NoArgsConstructor(access = PROTECTED)`, no setters, no id generator. `store_id` maps as `@ManyToOne(fetch = LAZY)` to `Store`, which is never navigated in this feature. `day_of_week` maps as `short` (or `int`), and the times as `LocalTime`. `Store` gains no collection.
- **Repositories:**
  - `StoreRepository.findByIdAndActiveTrue(UUID id)` returns `Optional<Store>`.
  - `StoreOperatingHoursRepository extends BaseRepository<StoreOperatingHours>` has `findByStoreIdOrderByDayOfWeek(UUID storeId)`, a derived query (no string SQL).
- **Migrations:** none. The existing `pk_stores` and `uq_store_operating_hours_store_id_day_of_week` cover both lookups (data-schema: no indexes nobody queries).
- **Seed data:** none added. V004 seeds all 7 days, 09:00 to 21:00, for every store.
- **Existing data impact:** none.

## 5. Behaviour and business rules
- **Active only (R-2):** `StoreService.getStore` calls `findByIdAndActiveTrue(storeId)`. When it is empty, the service throws `ResourceNotFoundException("Store", storeId)`, and the handler returns 404 `NOT_FOUND` with `detail` "Store not found" (C-4). Unknown and inactive ids behave the same.
- **Opening hours (R-3):**
  - The service loads the store's rows with `findByStoreIdOrderByDayOfWeek(storeId)`.
  - It builds exactly 7 entries, `MONDAY` (day 1) to `SUNDAY` (day 7). Each day with a row maps from that row.
  - **A day with no row is shown as closed:** `{closed: true, opensAt: null, closesAt: null}`. This answers the intent's open question (rtyagi412, 2026-12-04).
  - A row with `is_closed = TRUE` maps to `closed: true` with null times. The V003 check constraint guarantees its times are null.
  - Mapping is MapStruct: the row maps to `OpeningHoursResponse`, with `day_of_week` going to `DayOfWeek` via `DayOfWeek.of(n)` and the times formatted as `HH:mm`.
  - The missing-day fill is the one rule the service applies. A closed entry for a missing day also comes from a `StoreMapper` method (e.g. `closedDay(DayOfWeek)`), because the API rule forbids `new …Response(` in a service.
- **Fields (R-2, R-4):**
  - `StoreMapper` maps `Store` plus the 7 opening-hours entries to `StoreDetailResponse`, with exactly the fields in section 3.
  - `unmappedTargetPolicy = ERROR` forces any new field to be mapped on purpose.
  - Audit fields, `is_active` and hours row ids are not in any response record.
- **Validation (R-5):**
  - `storeId` is a typed `UUID` path variable.
  - A non-UUID value raises `MethodArgumentTypeMismatchException`, and `GlobalExceptionHandler` returns 400 `VALIDATION_FAILED` with `errors[0].field = "storeId"`. The message is "must be a valid UUID": the existing friendly-type label uses the simple class name. The rejected value is never echoed.
  - No `String` path variable is added, so no `@SafeText` or `@Pattern` is needed.
- **Security (R-1, C-1):**
  - `SecurityConfig` adds `requestMatchers(HttpMethod.GET, ApiPaths.V1 + "/stores/*").permitAll()` to the same single allow-list, next to `GET /api/v1/stores`.
  - Everything else stays `anyRequest().authenticated()`, with 401 and 403 as `ErrorDetails` through the existing entry point and access-denied handler.
- **No handler (C-3):**
  - `GlobalExceptionHandler` gains `@ExceptionHandler(NoResourceFoundException.class)`, which returns 404 `NOT_FOUND` with `detail` "Resource not found".
  - It is logged at debug with no path, and it never reaches the catch-all.
- **Transactions:**
  - `getStore` is `@Transactional(readOnly = true)` and runs two queries: the store by id, then its hours by store id. There is no lazy loading and no N+1.
  - The hours query reads only `store_operating_hours` columns. The `store` association is not touched.
- **Logging:** only `storeId` and the outcome (`found`, `not found`). Never addresses or phones.

No state transitions.

## 6. Edge cases and error handling
| Req | Situation | System behaviour | Response |
|-----|-----------|------------------|----------|
| R-2 | Random UUID that matches no store | not found | 404 `NOT_FOUND`, `detail` "Store not found" |
| R-2 | Id of a store with `is_active = FALSE` | treated as not found | 404, body identical to the unknown-id case |
| R-3 | Store has rows for some days only (e.g. no Sunday row) | missing day filled as closed | 200, 7 entries, `SUNDAY` `{closed: true, opensAt: null, closesAt: null}` |
| R-3 | Store has no opening-hours rows at all | all days filled as closed | 200, 7 entries, all `closed: true` |
| R-3 | Row with `is_closed = TRUE` | closed day | 200, that day `closed: true` with null times |
| R-5 | `storeId` = `abc`, `123`, `<script>` (URL-encoded) | rejected, not cleaned | 400 `VALIDATION_FAILED`, `errors[0].field = "storeId"`, value not echoed |
| R-1 | `DELETE /api/v1/stores/{storeId}` without auth | default deny | 401 `UNAUTHENTICATED` |
| R-1 | `GET /api/v1/stores/{storeId}/products` (deeper path) | not on the allow-list | 401 `UNAUTHENTICATED` |
| C-3 | Authenticated request to a URL with no handler | no handler | 404 `NOT_FOUND`, `detail` "Resource not found" (not 500) |
| — | Database unavailable or unexpected error | generic handler | 500 `INTERNAL_ERROR`, no stack trace or SQL |

## 7. Policy and non-functional compliance
| Policy / requirement | Source | How the spec meets it |
|----------------------|--------|-----------------------|
| Default deny; public routes in one allow-list, GET only | auth-security: Routes | `GET ApiPaths.V1 + "/stores/*"` added to the existing single allow-list (C-1) |
| 401/403 as `ErrorDetails` | auth-security | unchanged entry point and access-denied handler |
| Controller → service → repository; one service call; no entities out | api-endpoint: Flow | `StoreController.getStore` → `StoreService.getStore` → two repositories; service returns `StoreDetailResponse` |
| Capability naming, `get` = one resource, 404 if missing | api-endpoint: Service methods | `getStore(UUID storeId)` with Javadoc and `@throws` |
| Parameters describe themselves | api-endpoint: Service methods | `storeId`, not `id` |
| Paths from `ApiPaths.V1` | api-endpoint | `@GetMapping("/{storeId}")` under `ApiPaths.V1 + "/stores"` |
| Errors thrown as typed exceptions, built only in `GlobalExceptionHandler` | api-endpoint: Errors | `ResourceNotFoundException`; new `NoResourceFoundException` handler lives in `GlobalExceptionHandler` (C-3) |
| Error text generic; no echo of input | api-endpoint: Errors, Input | fixed `detail` strings; type-mismatch message names the type, not the value |
| Path variables validated; ids typed | api-endpoint: Input | `UUID` path variable, 400 on mismatch (C-2 for the `Long` wording) |
| Success wrapped in `ApiResponse`; no internal fields | api-endpoint: Output | `ApiResponse.of(StoreDetailResponse)`; no audit, active or row-id fields |
| MapStruct with `CentralMapperConfig`, no hand mapping, no `new …Response(` in services | api-endpoint: Mapping | `StoreMapper` maps both records |
| Lombok rules | api-endpoint: Lombok | new entity `@Getter`, `@NoArgsConstructor(access = PROTECTED)`, no setters or `@Data` |
| Entity matches table; lazy `@ManyToOne` | data-schema: Entities | `StoreOperatingHours` mirrors V003; `store` is `LAZY` and not navigated |
| Index for each access pattern; none unused | data-schema: Indexes | `pk_stores`, `uq_store_operating_hours_store_id_day_of_week`; no new index |
| No migration edits | data-schema: Migrations | no migration at all |
| Parameterized queries only; no N+1 | data-schema: Queries | derived queries; two queries per call |
| Time handling | CLAUDE.md, data-schema: Time | opening times are local `TIME` by design (V003), exposed as `HH:mm` local strings (C-5); no instants involved |
| No secrets or PII in logs | auth-security: Logging | log `storeId` and outcome only |
| No new dependency | CLAUDE.md | none added |
| Tests: Testcontainers, never H2; `@WebMvcTest` happy and error paths | data-schema, api-endpoint: Tests | see section 8 |

## 8. Acceptance criteria
Seed data from V002 and V004 is assumed unless a criterion adds rows. `<sector-15 id>` means the `id` of the store with code `sector-15`, read from the database or from `GET /api/v1/stores`.

- **AC-1** (R-1) Given no `Authorization` header, when `GET /api/v1/stores/<sector-15 id>` is called, then the status is 200 and the content type is `application/json`.
- **AC-2** (R-2, R-4) Given the seeded store `sector-15`, when `GET /api/v1/stores/<sector-15 id>` is called, then:
  - `data` has `id` equal to that id, `name` "Bakeby Sector 15", `code` "sector-15", `addressLine1` "Shop 12, Sector 15 Market", `addressLine2` "Near Ajronda Chowk", `city` "Faridabad", `state` "Haryana", `pincode` "121007" and `phone` "+91 129 4000 1001"
  - the response has no `page` key
- **AC-3** (R-4) Given the seeded store `sector-15`, when it is fetched, then `data` has exactly the keys `id`, `name`, `code`, `addressLine1`, `addressLine2`, `city`, `state`, `pincode`, `phone` and `openingHours`. Each `openingHours` entry has exactly the keys `dayOfWeek`, `closed`, `opensAt` and `closesAt`.
- **AC-4** (R-4) Given the seeded store `sector-16`, when it is fetched, then `addressLine2` is present and `null`.
- **AC-5** (R-4) Given any successful response, then its JSON contains none of `isActive`, `active`, `createdAt`, `updatedAt`, `deliveryFee`, `minimumOrderAmount`, `password`, `hash` or `secret`.
- **AC-6** (R-3) Given the seeded hours, when `sector-15` is fetched, then `openingHours` has 7 entries. Their `dayOfWeek` values are, in order, `MONDAY`, `TUESDAY`, `WEDNESDAY`, `THURSDAY`, `FRIDAY`, `SATURDAY` and `SUNDAY`, and each has `closed: false`, `opensAt: "09:00"` and `closesAt: "21:00"`.
- **AC-7** (R-3) Given an active store whose `SUNDAY` row has `is_closed = TRUE` and null times, when it is fetched, then the `SUNDAY` entry is `{dayOfWeek: "SUNDAY", closed: true, opensAt: null, closesAt: null}`.
- **AC-8** (R-3) Given an active store with rows for Monday to Saturday only, when it is fetched, then `openingHours` still has 7 entries, and `SUNDAY` is `closed: true` with null `opensAt` and `closesAt`.
- **AC-9** (R-3) Given an active store with no opening-hours rows, when it is fetched, then `openingHours` has 7 entries, all `closed: true` with null times.
- **AC-10** (R-2) Given a random UUID that is no store's id, when `GET /api/v1/stores/{that id}` is called, then the status is 404 and the body is `ErrorDetails` with `code` `NOT_FOUND` and `detail` "Store not found".
- **AC-11** (R-2, R-6) Given a store with `is_active = FALSE`, when it is fetched by its id, then the status is 404 and the body is identical to the AC-10 body: same `status`, `title`, `detail` and `code`, and no `errors` key.
- **AC-12** (R-5) When `storeId` is `abc`, `123` or `<script>` (URL-encoded), then each request gets 400 `VALIDATION_FAILED` with `errors[0].field` "storeId" and `errors[0].message` "must be a valid UUID", and the body does not echo the value sent.
- **AC-13** (R-1) When `DELETE /api/v1/stores/<sector-15 id>` or `GET /api/v1/stores/<sector-15 id>/products` is called without a token, then the status is 401 and the body is `ErrorDetails` with `code` `UNAUTHENTICATED`.
- **AC-14** (C-3) Given an authenticated caller (mock user), when a URL with no handler is called (e.g. `GET /api/v1/nothing-here`), then the status is 404 and the body is `ErrorDetails` with `code` `NOT_FOUND` and `detail` "Resource not found", not 500.
- **AC-15** (R-1) Regression: `GET /api/v1/stores` still returns 200 with the 11 active stores. Feature 001's tests stay green.
- **AC-16** (R-6) `bash scripts/check-api-rules.sh` and `bash scripts/check-schema-rules.sh` both end with `OK`. Given an empty database, the context starts under `ddl-auto: validate` with the new `StoreOperatingHours` entity.

## 9. Traceability
| Req | Intent source | Spec section | Acceptance criteria |
|-----|---------------|--------------|---------------------|
| R-1 Anyone can call `GET /api/v1/stores/{storeId}` without logging in; public, read-only, GET only; base path `/api/v1` | Proposed outcome; Constraints | 3, 5, 7 | AC-1, AC-13, AC-15 |
| R-2 `storeId` is the id the list returns; an inactive store or an unknown id gives 404 | Proposed outcome | 3, 4, 5, 6 | AC-2, AC-10, AC-11 |
| R-3 Opening hours: all 7 days, Monday to Sunday, in order; a closed day shown as closed; store-local times | Proposed outcome | 3, 4, 5, 6 | AC-6, AC-7, AC-8, AC-9 |
| R-4 Details show id, name, code, address, city, state, pincode and phone, plus opening hours; no delivery zones, fees, minimums or "open now" | Proposed outcome | 3, 5, 10 | AC-2, AC-3, AC-4, AC-5 |
| R-5 A `storeId` that is not a valid id gives 400 | Proposed outcome | 3, 5, 6 | AC-12 |
| R-6 Follows the API, security and data standards; the response does not reveal whether an inactive store exists | Constraints | 5, 6, 7 | AC-11, AC-16 |
| R-7 A customer can see a store's details and when it is open, to decide whether to order now or later | Problem | 2, 3 | AC-2, AC-6 |

## 10. Non-goals
- Delivery zones, delivery fees or minimum order amounts for the store.
- An "open now" indicator, the current time in the store's zone, or time-zone fields (C-5).
- Holiday or date-specific hours, or overnight opening (V003 forbids it).
- A store's products or categories (`/api/v1/stores/{storeId}/products` stays default deny).
- Looking a store up by `code`, or any search or filter on this route.
- Handling other Spring MVC client errors (405, 406, missing parameter, unreadable body); only "no handler → 404" is in scope (C-3).
- Inactive stores, an admin API, or any write endpoint for stores or opening hours.
- Caching, rate limiting or CORS configuration.

## 11. Open questions from the intent
| Question (from intent.md) | Status | Answer / owner |
|---------------------------|--------|----------------|
| What should be shown for a day that has no opening hours row for a store? | answered | Show it as closed: `{closed: true, opensAt: null, closesAt: null}`. All 7 days are always returned (rtyagi412, 2026-12-04). |
