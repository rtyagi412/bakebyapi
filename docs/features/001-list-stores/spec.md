# 001 List stores: Spec

- **Status:** Approved
- **Date:** 2026-12-04
- **Intent:** [intent.md](./intent.md)

## 1. Flagged concerns
| ID | Severity | Concern | Affects | Decider |
|----|----------|---------|---------|---------|
| C-1 | high | **Resolved 2026-12-04 (rtyagi412):** `scripts/check-api-rules.sh` matched imports of `com.bakeby.*`, but the code base package is `com.techspree.bakebyapi`, so the module-boundary and layer import rules never fired. The script now matches `com.techspree.bakebyapi.*`. The Architecture section of `CLAUDE.md` now names it too. This spec uses `com.techspree.bakebyapi.{common,catalog}`. | 2, 7 | rtyagi412 (policy owner) |
| C-2 | medium | This is the first endpoint, and none of the shared building blocks the standards rely on exist yet: `ApiPaths`, `ApiResponse`, `ErrorDetails`, `ErrorCode`, `GlobalExceptionHandler`, `@SafeText`, `BaseEntity`, `BaseRepository`, `CentralMapperConfig` and `SecurityConfig`. This feature must create the minimum of each, which is more scope than one endpoint, and the `ApiResponse` paging shape and `ErrorDetails` shape defined here become the precedent for every later endpoint. | 2, 3, 5 | rtyagi412 (accepted 2026-12-04) |
| C-3 | medium | New dependency: MapStruct (`org.mapstruct:mapstruct`, `mapstruct-processor` and `lombok-mapstruct-binding` as annotation processors). It is required by the API standard. **Approved** by rtyagi412 on 2026-12-04. | 2, 7 | rtyagi412 (decided) |
| C-4 | medium | New public route. Today Spring Boot's default security protects everything with a generated password. This feature adds the first `SecurityConfig`: default deny, stateless, and one public allow-list containing only `GET /api/v1/stores`, as the auth standard lists. Any other route answers `401 UNAUTHENTICATED` in `ErrorDetails` form. No JWT dependency is added, because nothing needs a token yet. | 3, 5, 7 | rtyagi412 (accepted 2026-12-04) |
| C-5 | low | The response publicly exposes each store's address and phone. This is business contact data, not customer PII, and the seed values are placeholders. Following the logging rule, addresses and phones are never logged. | 3, 7 | rtyagi412 (accepted 2026-12-04) |
| C-6 | low | **Resolved 2026-12-04 (rtyagi412):** the docs live on `feature/001-list-stores`. `build-feature` now always cuts its own `feat/001-list-stores` from `origin/main` and brings over only `docs/features/001-list-stores/`. | Process | rtyagi412 (decided) |
| C-7 | medium | `CLAUDE.md` says `spotless-maven-plugin` (google-java-format) is in `pom.xml` with `spotless:check` bound to `verify`, but `pom.xml` has no Spotless plugin. **Decided 2026-12-04 (rtyagi412):** it is added in a separate chore (branch `chore/add-spotless`), not in this feature. This feature's build assumes that chore is merged first. | 7 | rtyagi412 (decided) |

## 2. Overview
Adds a public, read-only `GET /api/v1/stores` that lists active stores sorted by name, in pages. An optional `pincode` filter returns only stores that deliver to that pincode through an active delivery zone.

Components touched:
- **`catalog` module:** `Store` entity (read-only), `StoreRepository`, `StoreService.listStores`, `StoreController.listStores`, the `StoreResponse` record and `StoreMapper`.
- **`common` module:** the shared building blocks listed in C-2.
- **Tables (read):** `stores` and `store_delivery_zones`.
- **New migration:** `V007__add_stores_name_index.sql`.
- **`pom.xml`:** adds MapStruct (C-3).

## 3. API contract
### `GET /api/v1/stores`
- **Purpose:** list active stores, optionally only those that deliver to a pincode. (R-1, R-2, R-3, R-4, R-5)
- **Auth:** none (public, GET only). (R-1)
- **Service capability:** `StoreService.listStores(String pincode, int page, int size)`. The controller method has the same name.
- **Query params:**
  | Name | Type | Required | Default | Rules |
  |------|------|----------|---------|-------|
  | `pincode` | string | no | none (no filter) | `@Pattern("^[0-9]{6}$")`: exactly 6 digits |
  | `page` | integer | no | `0` | zero-based, `@Min(0)` |
  | `size` | integer | no | `20` | `@Min(1)`, `@Max(100)` |
  | `sort` | n/a | must be absent | none | The sort allow-list is empty, so any `sort` value is rejected with 400 (R-7). |

  Other unknown query parameters are ignored.
- **Response 200** (`application/json`, wrapped in `ApiResponse`):
  ```json
  {
    "data": [
      {
        "id": "0193a1b2-...-uuid (string, UUID)",
        "name": "Bakeby Ballabgarh (string)",
        "code": "ballabgarh (string)",
        "addressLine1": "45 Main Bazaar Road (string)",
        "addressLine2": null,
        "city": "Faridabad (string)",
        "state": "Haryana (string)",
        "pincode": "121004 (string, 6 digits)",
        "phone": "+91 129 4000 1004 (string)"
      }
    ],
    "page": { "number": 0, "size": 20, "totalElements": 11, "totalPages": 1 }
  }
  ```
  `addressLine2` is `null` when it is absent; the key is always present. The response has no other store fields: no `isActive`, `createdAt` or `updatedAt`, and no delivery-zone or opening-hours data.
- **Errors** (body is `ErrorDetails`: `status`, `title`, `detail`, `code`, plus `errors[]` of `{ field, message }` for validation):
  | Status | When | `code` |
  |--------|------|--------|
  | 400 | `pincode` is not exactly 6 digits; `page` < 0 or not an integer; `size` < 1, > 100 or not an integer; `sort` present | `VALIDATION_FAILED` |
  | 401 | any method other than GET on `/api/v1/stores`, or any other route (default deny) | `UNAUTHENTICATED` |
  | 500 | unexpected failure (fixed generic message, no internals) | `INTERNAL_ERROR` |

  An empty result is never a 404: it is a 200 with `"data": []`.

## 4. Data model
No new columns or tables. Reads existing tables:

| Table | Column | Type | Null | Default | Constraint / index |
|-------|--------|------|------|---------|--------------------|
| stores | id, name, code, address_line_1, address_line_2, city, state, pincode, phone, is_active | as in V001 | address_line_2 nullable only | as in V001 | pk_stores, uq_stores_code |
| stores | (name) WHERE is_active | index | | | **new** `idx_stores_name` (partial) |
| store_delivery_zones | store_id, pincode, is_active | as in V005 | | | existing `idx_store_delivery_zones_pincode` (partial, WHERE is_active) serves the filter |

- **Migrations:** `V007__add_stores_name_index.sql`: `CREATE INDEX idx_stores_name ON stores (name) WHERE is_active;`. This is DDL only, non-destructive, and V001 is left unchanged.
- **Entity:** `Store` maps `stores` exactly (`@Column(length = …, nullable = …)` as in V001) and extends `BaseEntity`. It is read-only, so ids come from the database default and there is no id generator. Delivery zones are reached only by query; no `StoreDeliveryZone` entity is needed (see R-3 query).
- **Seed data:** none added.
- **Existing data impact:** none. The new index builds on 11 rows.

## 5. Behaviour and business rules
- **Active only (R-2):** only rows with `stores.is_active = TRUE` are returned. This is enforced in the repository query.
- **Order (R-2, R-7):** `ORDER BY name ASC, code ASC`. Code is unique, so it gives a stable tie-break. The order is fixed in the service and no client input reaches `Sort`.
- **Pincode filter (R-3):** when `pincode` is given, a store is returned only if `EXISTS` a `store_delivery_zones` row with `store_id = stores.id`, `pincode = :pincode` and `is_active = TRUE`. The store's own address pincode does not matter. `EXISTS` (not a join) guarantees each store appears at most once. The query uses `:named` parameters only.
- **Paging (R-4):** the defaults `page=0` and `size=20` apply when the parameters are absent, and `size` is capped at 100 by validation. A page past the end returns `data: []` with correct `totalElements` and `totalPages`.
- **Fields (R-5):** `StoreMapper.toResponse(Store)` maps exactly the fields in section 3. Audit fields and `is_active` are not in `StoreResponse`.
- **Validation (R-6, R-7):** constraints sit on the controller parameters (`@Validated` controller). Violations, type mismatches and a present `sort` are turned into `400 VALIDATION_FAILED` by `GlobalExceptionHandler`, with one `errors[]` entry per bad parameter.
- **Security (R-1):** `SecurityConfig` sets `anyRequest().authenticated()`, is stateless and has CSRF off for that reason, and has a single allow-list: `GET /api/v1/stores`. A JSON `AuthenticationEntryPoint` and `AccessDeniedHandler` delegate to `GlobalExceptionHandler`, which returns `401 UNAUTHENTICATED` or `403 FORBIDDEN` as `ErrorDetails`.
- **Transactions:** `StoreService.listStores` is `@Transactional(readOnly = true)`. It runs one count query and one page query, with no lazy loading.
- **Logging:** at most `pincode`, `page`, `size` and the result count. Never addresses or phones.

No state transitions.

## 6. Edge cases and error handling
| Req | Situation | System behaviour | Response |
|-----|-----------|------------------|----------|
| R-3 | Pincode with no active zone at any store (e.g. `999999`) | empty page | 200, `data: []`, `totalElements: 0` |
| R-3 | Zone exists but `is_active = FALSE` (seed: `ballabgarh` → `121004`) | store excluded | 200, `data: []` |
| R-3 | Store located in the pincode but has no zone for it (seed: `sector-21c` is in `121001`) | store excluded | 200, only `nit-1` |
| R-2, R-3 | Store has an active zone for the pincode but the store is inactive | store excluded | 200, store absent |
| R-4 | `page` beyond the last page | empty page | 200, `data: []`, totals correct |
| R-6 | `pincode=12345`, `pincode=12345a`, `pincode=<script>` | rejected, not cleaned | 400 `VALIDATION_FAILED`, `errors[].field = "pincode"` |
| R-6 | `size=0`, `size=101`, `page=-1`, `page=abc` | rejected | 400 `VALIDATION_FAILED` |
| R-7 | `sort=name` (any value) | rejected | 400 `VALIDATION_FAILED`, `errors[].field = "sort"` |
| R-1 | `POST /api/v1/stores` without auth | default deny | 401 `UNAUTHENTICATED` |
| — | Database unavailable or unexpected error | generic handler | 500 `INTERNAL_ERROR`, no stack trace or SQL |

## 7. Policy and non-functional compliance
| Policy / requirement | Source | How the spec meets it |
|----------------------|--------|-----------------------|
| Default deny; public routes in one allow-list, GET only | auth-security: Routes | `SecurityConfig` allow-list holds only `GET /api/v1/stores` (C-4) |
| 401/403 as `ErrorDetails` | auth-security | entry point and access-denied handler delegate to `GlobalExceptionHandler` |
| Controller → service → repository; one service call; no entities out | api-endpoint: Flow | `StoreController` → `StoreService` → `StoreRepository`; service returns DTOs |
| Capability naming | api-endpoint: Service methods | `listStores` (list verb; empty list, never 404), with Javadoc |
| Paths from `ApiPaths.V1` | api-endpoint | `ApiPaths.V1 + "/stores"`, where `V1 = "/api/v1"` |
| Input sanitized by rejection | api-endpoint: Input | `@Pattern` on pincode, `@Min`/`@Max` on page and size, `sort` rejected (R-6, R-7) |
| Size capped; sort only from allow-list | api-endpoint: Input | `size ≤ 100`; allow-list empty, fixed order |
| Success wrapped in `ApiResponse`, no sensitive or internal fields | api-endpoint: Output | `ApiResponse<List<StoreResponse>>` with `page`; no audit or active fields (C-5) |
| MapStruct with `CentralMapperConfig`, no hand mapping | api-endpoint: Mapping | `StoreMapper` (C-3) |
| Lombok rules | api-endpoint: Lombok | entity `@Getter`, `@NoArgsConstructor(access = PROTECTED)`, no `@Setter` (read-only), no `@Data` |
| Index for filter/sort columns | data-schema: Indexes | `idx_stores_name` partial (new); `idx_store_delivery_zones_pincode` (existing) |
| Never edit an existing migration; next free number | data-schema: Migrations | new `V007`; V001 to V006 untouched |
| `ddl-auto: validate`; entity matches table | data-schema: Entities | `Store` mirrors V001 |
| Parameterized queries only; no N+1 | data-schema: Queries | `@Query` with `:pincode`, `Pageable`; no associations loaded |
| No secrets or PII in logs | auth-security: Logging | log params and counts only |
| New dependency needs agreement | auth-security / spec policy | MapStruct approved (C-3) |
| Tests: Testcontainers, never H2 | data-schema: Tests | `@DataJpaTest` and `@SpringBootTest` with the existing `TestcontainersConfiguration` |

## 8. Acceptance criteria
Seed data from V002 and V006 is assumed unless a criterion adds rows.

- **AC-1** (R-1) Given no `Authorization` header, when `GET /api/v1/stores` is called, then the status is 200 and the content type is `application/json`.
- **AC-2** (R-2) Given the 11 seeded active stores, when `GET /api/v1/stores` is called, then `data` has 11 items and `page` is `{number: 0, size: 20, totalElements: 11, totalPages: 1}`.
- **AC-3** (R-2) Given the seeded stores, when `GET /api/v1/stores` is called, then `data` is sorted by `name` ascending: the first item is `"Bakeby Ballabgarh"` and the last is `"Bakeby Sector 9"`.
- **AC-4** (R-2) Given a store added with `is_active = FALSE`, when `GET /api/v1/stores` is called, then that store is not in `data` and `totalElements` is 11.
- **AC-5** (R-5) Given the seeded stores, when `GET /api/v1/stores` is called, then each item has exactly the keys `id`, `name`, `code`, `addressLine1`, `addressLine2`, `city`, `state`, `pincode` and `phone`. `id` is a UUID string, and `addressLine2` is `null` for `sector-16`.
- **AC-6** (R-5) Given any successful response, then its JSON contains none of `isActive`, `createdAt`, `updatedAt`, `deliveryFee`, `minimumOrderAmount`, `password`, `hash` or `secret`.
- **AC-7** (R-3) Given the seeded zones, when `GET /api/v1/stores?pincode=121007` is called, then `data` holds only the store with code `sector-15`.
- **AC-8** (R-3) Given `sector-21c` is located in `121001` but has no zone there, when `GET /api/v1/stores?pincode=121001` is called, then `data` holds only `nit-1`.
- **AC-9** (R-3) Given the `ballabgarh` zone for `121004` is inactive, when `GET /api/v1/stores?pincode=121004` is called, then the status is 200 and `data` is `[]`.
- **AC-10** (R-3) Given no zone for `999999`, when `GET /api/v1/stores?pincode=999999` is called, then the status is 200, `data` is `[]` and `totalElements` is 0.
- **AC-11** (R-2, R-3) Given an inactive store with an active zone for `121007`, when `GET /api/v1/stores?pincode=121007` is called, then that store is not in `data`.
- **AC-12** (R-4) Given 11 active stores, when `GET /api/v1/stores?page=1&size=5` is called, then `data` has 5 items (the 6th to 10th by name) and `page` is `{number: 1, size: 5, totalElements: 11, totalPages: 3}`.
- **AC-13** (R-4) Given 11 active stores, when `GET /api/v1/stores?page=5&size=20` is called, then the status is 200, `data` is `[]` and `totalElements` is 11.
- **AC-14** (R-4) When `GET /api/v1/stores?size=100` is called, then the status is 200.
- **AC-15** (R-4, R-6) When `GET /api/v1/stores?size=101` is called, then the status is 400 and the `ErrorDetails` has `code` `VALIDATION_FAILED` and an `errors[]` entry for `size`.
- **AC-16** (R-6) When `size=0`, `page=-1` or `page=abc` is sent, then each request gets 400 `VALIDATION_FAILED` naming the bad parameter.
- **AC-17** (R-6) When `pincode` is `12345`, `1234567`, `12345a` or `<script>`, then each request gets 400 `VALIDATION_FAILED` with an `errors[]` entry for `pincode`, and the body does not echo `<script>`.
- **AC-18** (R-7) When `GET /api/v1/stores?sort=name` is called, then the status is 400, `code` is `VALIDATION_FAILED` and there is an `errors[]` entry for `sort`.
- **AC-19** (R-1) When `POST /api/v1/stores` is called without a token, then the status is 401 and the body is `ErrorDetails` with `code` `UNAUTHENTICATED`.
- **AC-20** (R-8) Given an empty database, when Flyway runs, then V001 to V007 apply and `idx_stores_name` exists as a partial index on `stores (name) WHERE is_active`. The `Store` entity validates under `ddl-auto: validate`.
- **AC-21** (R-8) `bash scripts/check-api-rules.sh` and `bash scripts/check-schema-rules.sh` both end with `OK`.

## 9. Traceability
| Req | Intent source | Spec section | Acceptance criteria |
|-----|---------------|--------------|---------------------|
| R-1 Anyone can call `GET /api/v1/stores` without logging in; public, read-only, GET only | Proposed outcome; Constraints | 3, 5, 7 | AC-1, AC-19 |
| R-2 Active stores only, sorted by name | Proposed outcome | 4, 5 | AC-2, AC-3, AC-4, AC-11 |
| R-3 Optional pincode filter: stores that deliver there through an active delivery zone; empty list if none | Proposed outcome | 3, 5, 6 | AC-7, AC-8, AC-9, AC-10, AC-11 |
| R-4 Paged: 20 by default, at most 100 | Proposed outcome | 3, 5 | AC-12, AC-13, AC-14, AC-15 |
| R-5 Each store shows id, name, code, address, city, state, pincode and phone; nothing else (no hours, fees, minimums) | Proposed outcome | 3, 5 | AC-5, AC-6 |
| R-6 Base path `/api/v1`; follows the API, security and data standards (input validation) | Constraints | 3, 6, 7 | AC-15, AC-16, AC-17 |
| R-7 Clients cannot choose the sort order | Constraints | 3, 5 | AC-18 |
| R-8 Follows the data standard (index, migration, entity) | Constraints | 4, 7 | AC-20, AC-21 |
| R-9 Customers can see which stores exist and which serve them, to choose a store | Problem | 2, 3 | AC-2, AC-7 |

## 10. Non-goals
- Opening hours, delivery fees, minimum order amounts, or whether a store is open now.
- Getting one store (`GET /api/v1/stores/{id}`), or a store's products.
- Filtering by city or name, free-text search, or a client-chosen sort.
- Inactive stores, an admin API, or any write endpoint for stores.
- JWT, sign-up, login or any protected endpoint. `SecurityConfig` only sets default deny and this allow-list.
- Caching, rate limiting or CORS configuration.

## 11. Open questions from the intent
| Question (from intent.md) | Status | Answer / owner |
|---------------------------|--------|----------------|
| Should each store also return its id, or is its code enough? | answered | Return `id` as well (rtyagi412, 2026-12-04). |
| Feature number 001 or 002? | answered | 001. `auth-security` was updated to match (rtyagi412, 2026-12-04). |
