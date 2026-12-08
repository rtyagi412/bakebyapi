# 004 Get store delivery zone by pincode: Spec

- **Status:** Approved
- **Date:** 2026-12-06
- **Intent:** [intent.md](./intent.md)

## 1. Flagged concerns
| ID | Severity | Concern | Affects | Decider |
|----|----------|---------|---------|---------|
| C-1 | low | **Resolved: feature 003 is merged** (PR #5, now on `origin/main`). The `SecurityConfig` allow-list and `StoreController`/`StoreService` this feature extends are on `main`. **Choice:** cut the 004 branch from the updated `main`; the current checkout is still `feat/003-get-store-operating-hours` and must not be built on. | 2, 5 | rtyagi412 (confirmed) |
| C-2 | medium | **New public route.** `GET /api/v1/stores/*/delivery-zones/*` joins the single public allow-list in `SecurityConfig`. auth-security says a new public route is a spec decision and a review item. The matcher is GET-only and names the exact shape (one `{storeId}` segment, the literal `delivery-zones`, one `{pinCode}` segment). Other methods, `/stores/{storeId}/delivery-zones` (no pincode), deeper paths and `/stores/{storeId}/products` stay default deny (401). | 3, 5, 7, AC-10 | rtyagi412 (policy owner of auth-security) |
| C-3 | medium | **Intent says reuse the active-store existence check; the spec uses one joined query instead.** The intent's Constraints say to reuse `StoreService`'s active-store check. Two queries (store check, then zone) work but cost two round trips and leave room for the two paths to diverge in body or message. **Provisional choice:** one derived query on the zone, `findByStoreIdAndPincodeAndActiveTrueAndStoreActiveTrue`, that requires an active zone and an active store together. Empty means 404, so all four "not found" cases are one code path with one body. | 5, AC-6 to AC-9 | rtyagi412 |
| C-4 | low | **404 text differs from 002/003.** Intent requires unknown store, inactive store, no zone and inactive zone to be indistinguishable. "Store not found" would be misleading when the store exists but has no zone. **Provisional choice:** `ResourceNotFoundException("Delivery zone", ...)`, so `detail` is "Delivery zone not found" for all four cases; ids and pincode are never echoed. | 3, 5, AC-6 to AC-9 | rtyagi412 |
| C-5 | low | **Pincode coverage is already public.** `GET /api/v1/stores?pincode=` (feature 001) lets anyone learn which stores serve a pincode. This endpoint adds only fee and minimum order for a pair the caller already knows, so it adds no new probing risk. No rate limiting exists in the MVP. | 3, 7 | rtyagi412 (accepted with the intent) |
| C-6 | low | **Intent Status was `draft`.** The spec skill requires an accepted intent. The product owner answered the `/intent` questions and ran `/spec 004`, so this spec treats that as acceptance and sets the intent Status to accepted. Confirm when approving this spec. | 1 | rtyagi412 |
| C-7 | low | **Naming.** The path variable is `{pinCode}` as the product owner wrote it; the JSON field and the existing query parameter are `pincode` (001). The 400 `errors[0].field` for a bad pincode is `pinCode` (the name the client used in the path). | 3, AC-11 | rtyagi412 |

## 2. Overview
Adds a public, read-only `GET /api/v1/stores/{storeId}/delivery-zones/{pinCode}`. When the store is active and has an active delivery zone for the pincode, it returns that zone's `pincode`, `deliveryFee` and `minimumOrderAmount`. Unknown store, inactive store, no zone for the pincode and an inactive zone all give the same 404. A `storeId` that is not a UUID, or a `pinCode` that is not exactly 6 digits, gives 400. No existing endpoint changes.

Components touched:
- **`catalog` module:**
  - new entity `StoreDeliveryZone`, new `StoreDeliveryZoneRepository`
  - new DTO `DeliveryZoneResponse`, new mapper `StoreDeliveryZoneMapper`
  - `StoreService.getDeliveryZone` and `StoreController.getDeliveryZone`
- **`common` module:** `SecurityConfig`: one allow-list entry (C-2).
- **Tables (read):** `store_delivery_zones` (V005, seeded by V006) and `stores`. No migration.

## 3. API contract
### `GET /api/v1/stores/{storeId}/delivery-zones/{pinCode}`
- **Purpose:** tell a customer whether an active store delivers to a pincode, and the delivery fee and minimum order amount if so. (R-1, R-2, R-3, R-4)
- **Auth:** none (public, GET only). (R-1, C-2)
- **Service capability:** `StoreService.getDeliveryZone(UUID storeId, String pincode)`; the controller method has the same name. Javadoc: "Gets the delivery fee and minimum order amount for an active store's active delivery zone at a pincode." plus `@throws ResourceNotFoundException if the store is unknown or inactive, or has no active delivery zone for this pincode`. `get` fits: one resource by key, 404 if missing (api-endpoint: Service methods).
- **Path params:**
  | Name | Type | Required | Default | Rules |
  |------|------|----------|---------|-------|
  | `storeId` | UUID (string, canonical 8-4-4-4-12 hex) | yes | none | Bound as `java.util.UUID`; anything else gives 400 |
  | `pinCode` | string | yes | none | `@Pattern(regexp = "^[0-9]{6}$", message = "must be exactly 6 digits")`, same rule as `pincode` in `GET /stores`; anything else gives 400 |

  Query parameters are not used and are ignored.
- **Response 200** (`application/json`, wrapped in `ApiResponse`, no `page` key):
  ```json
  {
    "data": {
      "pincode": "121006",
      "deliveryFee": 40.00,
      "minimumOrderAmount": 499.00
    }
  }
  ```
  - `data` is one object, not a list. `pincode` is a 6-digit string, `deliveryFee` and `minimumOrderAmount` are numbers with 2 decimals (INR, `BigDecimal`).
  - A free-delivery zone returns `"deliveryFee": 0.00`.
  - All three keys are always present. No other fields: no store id, zone id, `isActive`, `createdAt` or `updatedAt`.
- **Errors** (body is `ErrorDetails`: `status`, `title`, `detail`, `code`, plus `errors[]` of `{ field, message }` for validation):
  | Status | When | `code` |
  |--------|------|--------|
  | 400 | `storeId` is not a UUID. `errors[0]` is `{ "field": "storeId", "message": "must be a valid UUID" }`. | `VALIDATION_FAILED` |
  | 400 | `pinCode` is not exactly 6 digits (letters, 5 or 7 digits, markup). `errors[0]` is `{ "field": "pinCode", "message": "must be exactly 6 digits" }`. Values are not echoed. | `VALIDATION_FAILED` |
  | 401 | any method other than GET on this path, `GET /stores/{storeId}/delivery-zones` (no pincode) or a deeper path (default deny) | `UNAUTHENTICATED` |
  | 404 | unknown store, inactive store, no zone for this pincode, or inactive zone. Same body for all four: `detail` "Delivery zone not found" | `NOT_FOUND` |
  | 500 | unexpected failure (fixed generic message, no internals) | `INTERNAL_ERROR` |

## 4. Data model
No new tables, columns, indexes or migrations. Reads existing tables (V005):

| Table | Column | Type | Null | Default | Constraint / index |
|-------|--------|------|------|---------|--------------------|
| store_delivery_zones | id | UUID | no | `uuidv7()` | `pk_store_delivery_zones` |
| store_delivery_zones | store_id | UUID | no | | `fk_store_delivery_zones_store_id`; `uq_store_delivery_zones_store_id_pincode (store_id, pincode)` serves this lookup |
| store_delivery_zones | pincode | VARCHAR(6) | no | | `ck_store_delivery_zones_pincode` `^[0-9]{6}$` |
| store_delivery_zones | delivery_fee | NUMERIC(10,2) | no | | `ck_..._delivery_fee` >= 0 |
| store_delivery_zones | minimum_order_amount | NUMERIC(10,2) | no | | `ck_..._minimum_order_amount` >= 0 |
| store_delivery_zones | is_active | BOOLEAN | no | TRUE | partial `idx_store_delivery_zones_pincode` (not used here) |
| stores | id, is_active | UUID, BOOLEAN | no | | `pk_stores` serves the join |

- **Entity:** `StoreDeliveryZone extends BaseEntity` with lazy `@ManyToOne(optional = false) Store store` (`store_id`), `String pincode`, `BigDecimal deliveryFee` (`delivery_fee`), `BigDecimal minimumOrderAmount` (`minimum_order_amount`), `boolean active` (`is_active`). `@Getter` and `@NoArgsConstructor(access = PROTECTED)` only, no setters (read-only, seeded), no `@Data`. Must match V005 so `ddl-auto: validate` passes.
- **Repository:** `StoreDeliveryZoneRepository extends BaseRepository<StoreDeliveryZone>` with `Optional<StoreDeliveryZone> findByStoreIdAndPincodeAndActiveTrueAndStoreActiveTrue(UUID storeId, String pincode)`. Derived query, parameterized; the join to `stores` is by primary key; the unique constraint guarantees at most one row.
- **Migrations:** none. **Seed data:** none added (V006 seeds sector-15 / 121007 free, sector-15 / 121006 fee 40.00 min 499.00, nit-1 / 121001 free, ballabgarh / 121004 inactive). **Existing data impact:** none.

## 5. Behaviour and business rules
- **Lookup (R-2, R-3):** `StoreService.getDeliveryZone` calls the repository query. When empty, it throws `ResourceNotFoundException("Delivery zone", storeId)`; `GlobalExceptionHandler` returns 404 `NOT_FOUND` with `detail` "Delivery zone not found" (C-3, C-4). When present, it returns `StoreDeliveryZoneMapper.toResponse(zone)`. No `new DeliveryZoneResponse(...)` in the service.
- **Validation (R-4):** `storeId` is a typed `UUID` (non-UUID raises `MethodArgumentTypeMismatchException`, already mapped to 400 with `field = storeId`). `pinCode` is a `String` path variable with the `@Pattern` above and `@PathVariable("pinCode")` named explicitly so `GlobalExceptionHandler` reports `field = pinCode` through `HandlerMethodValidationException`. The pattern is a whitelist, so `@SafeText` is not needed (api-endpoint: Input). No new exception handler.
- **Pincode is a string:** never parsed as a number, so leading zeros survive.
- **Security (R-1, C-2):** `SecurityConfig` adds `ApiPaths.V1 + "/stores/*/delivery-zones/*"` to the GET `permitAll()` matchers; `*` matches one segment. The class Javadoc is updated to list the new route. Everything else stays `anyRequest().authenticated()`.
- **Routing:** `@GetMapping("/{storeId}/delivery-zones/{pinCode}")` on `StoreController`, returning `ApiResponse.of(storeService.getDeliveryZone(storeId, pinCode))`. No logic, no `try/catch`.
- **Transactions:** `getDeliveryZone` is `@Transactional(readOnly = true)`, one query, no lazy loading of `store` (only filtered on).
- **Logging:** debug, `storeId` and outcome only; pincode is not personal but is not logged either to keep the log rule simple.

No state transitions.

## 6. Edge cases and error handling
| Req | Situation | System behaviour | Response |
|-----|-----------|------------------|----------|
| R-2 | Active store, active zone (sector-15 / 121006) | found | 200, 40.00 and 499.00 |
| R-2 | Zone with fee 0 (sector-15 / 121007) | found | 200, `deliveryFee` 0.00 |
| R-3 | Random store UUID | empty result | 404 `NOT_FOUND`, "Delivery zone not found" |
| R-3 | Store with `is_active = FALSE`, zone active | empty result | 404, identical body |
| R-3 | Active store, pincode it has no zone for (sector-15 / 121001) | empty result | 404, identical body |
| R-3 | Active store, zone with `is_active = FALSE` (ballabgarh / 121004) | empty result | 404, identical body |
| R-4 | `storeId` = `abc` | type mismatch | 400 `VALIDATION_FAILED`, `errors[0].field = "storeId"` |
| R-4 | `pinCode` = `12100`, `1210066`, `12100a`, `%3Cscript%3E` | rejected, not cleaned | 400 `VALIDATION_FAILED`, `errors[0].field = "pinCode"`, value not echoed |
| R-4 | both ids invalid | first failure reported | 400 `VALIDATION_FAILED` |
| R-1 | `POST`/`PUT`/`DELETE` on the path, or `GET /stores/{storeId}/delivery-zones`, without auth | default deny | 401 `UNAUTHENTICATED` |
| R-6 | other store endpoints | unchanged | as in 001 to 003 |
| — | database unavailable or unexpected error | generic handler | 500 `INTERNAL_ERROR`, no stack trace or SQL |

## 7. Policy and non-functional compliance
| Policy / requirement | Source | How the spec meets it |
|----------------------|--------|-----------------------|
| Default deny; public routes in one allow-list, GET only | auth-security: Routes | one GET-only entry added (C-2) |
| 401/403 as `ErrorDetails` | auth-security | unchanged handlers |
| Controller -> service -> repository; no entities out | api-endpoint: Flow | `StoreController` -> `StoreService` -> `StoreDeliveryZoneRepository`; returns `DeliveryZoneResponse` |
| Capability naming and Javadoc | api-endpoint: Service methods | `getDeliveryZone(UUID storeId, String pincode)` with `@throws` |
| Paths from `ApiPaths.V1`, plural kebab-case | api-endpoint, CLAUDE.md | `/stores/{storeId}/delivery-zones/{pinCode}` |
| Typed exceptions, errors built only in `GlobalExceptionHandler` | api-endpoint: Errors | `ResourceNotFoundException`; no new handler |
| Input rejected, never echoed | api-endpoint: Input | UUID type, `@Pattern` whitelist, fixed messages |
| Success in `ApiResponse`; no internal fields | api-endpoint: Output | `ApiResponse.of(response)`; record has three fields |
| MapStruct, `CentralMapperConfig`, no hand mapping | api-endpoint: Mapping | `StoreDeliveryZoneMapper` |
| Entity rules (`BaseEntity`, lazy `@ManyToOne`, no `@Data`) | CLAUDE.md, data-schema | as in section 4 |
| Money `NUMERIC(10,2)` / `BigDecimal` | CLAUDE.md, data-schema | `BigDecimal` fields, no `double` |
| Index for the access pattern | data-schema: Indexes | `uq_store_delivery_zones_store_id_pincode`; no new index |
| Parameterized queries, no N+1 | data-schema: Queries | derived query, one per call |
| No secrets or PII in logs | auth-security: Logging | `storeId` and outcome only |
| No new dependency, no write API, no migration | CLAUDE.md | none added |
| Tests: Testcontainers (no H2), `@WebMvcTest` happy and error paths | CLAUDE.md | see section 8 |

## 8. Acceptance criteria
Seed data from V002 and V006 is assumed unless a criterion adds rows. `<sector-15 id>` is the `id` of the store with code `sector-15`.

- **AC-1** (R-1) Given no `Authorization` header, when `GET /api/v1/stores/<sector-15 id>/delivery-zones/121006` is called, then the status is 200 and the content type is `application/json`.
- **AC-2** (R-2) Given seeded sector-15 and its active zone 121006, when fetched, then `data` is `{"pincode": "121006", "deliveryFee": 40.00, "minimumOrderAmount": 499.00}`.
- **AC-3** (R-2) Given seeded sector-15 and its active zone 121007, when fetched, then `data.deliveryFee` is 0.00 and `data.minimumOrderAmount` is 299.00.
- **AC-4** (R-2) Given a successful response, then `data` is an object (not an array), the response has no `page` key, `data` has exactly the keys `pincode`, `deliveryFee`, `minimumOrderAmount`, and the JSON contains none of `id`, `storeId`, `isActive`, `active`, `createdAt`, `updatedAt`.
- **AC-5** (R-2) Given a zone stored as `NUMERIC(10,2)`, when fetched, then `deliveryFee` and `minimumOrderAmount` are exact decimal values (no floating-point artefacts such as 39.99999).
- **AC-6** (R-3) Given a random UUID that is no store's id, when `GET /api/v1/stores/{that id}/delivery-zones/121006` is called, then the status is 404 and the body is `ErrorDetails` with `code` `NOT_FOUND` and `detail` "Delivery zone not found".
- **AC-7** (R-3) Given a store with `is_active = FALSE` that has an active zone for 121006, when fetched, then the status is 404 and the body is identical to AC-6 (same `status`, `title`, `detail`, `code`, no `errors` key).
- **AC-8** (R-3) Given active store sector-15 and pincode 121001 (no zone for this store), when fetched, then the status is 404 and the body is identical to AC-6.
- **AC-9** (R-3) Given an active store with a zone where `is_active = FALSE` (seed: ballabgarh / 121004; the test may insert its own), when fetched, then the status is 404 and the body is identical to AC-6.
- **AC-10** (R-1) When `POST`, `PUT` or `DELETE` is sent to `/api/v1/stores/<sector-15 id>/delivery-zones/121006`, or `GET` is sent to `/api/v1/stores/<sector-15 id>/delivery-zones` or `/api/v1/stores/<sector-15 id>/delivery-zones/121006/x`, without a token, then each gets 401 with `ErrorDetails` `code` `UNAUTHENTICATED`.
- **AC-11** (R-4) When `pinCode` is `12100`, `1210066`, `12100a` or `<script>` (URL-encoded), then each request gets 400 `VALIDATION_FAILED` with `errors[0].field` "pinCode" and `errors[0].message` "must be exactly 6 digits", and the body does not echo the value sent.
- **AC-12** (R-4) When `storeId` is `abc`, `123` or `<script>` (URL-encoded), then each request to `/api/v1/stores/{storeId}/delivery-zones/121006` gets 400 `VALIDATION_FAILED` with `errors[0].field` "storeId" and message "must be a valid UUID", and the body does not echo the value sent.
- **AC-13** (R-6) Regression: `GET /api/v1/stores`, `GET /api/v1/stores?pincode=121006`, `GET /api/v1/stores/<sector-15 id>` and `GET /api/v1/stores/<sector-15 id>/operating-hours` return the same status and body as before, and all feature 001 to 003 tests stay green.
- **AC-14** (R-5) `bash scripts/check-api-rules.sh` and `bash scripts/check-schema-rules.sh` both end with `OK`, `./mvnw verify` ends with `BUILD SUCCESS`, the `StoreDeliveryZone` entity passes `ddl-auto: validate`, and the endpoint called against the running app returns the AC-2 body.

## 9. Traceability
| Req | Intent source | Spec section | Acceptance criteria |
|-----|---------------|--------------|---------------------|
| R-1 Public, read-only, GET-only `GET /api/v1/stores/{storeId}/delivery-zones/{pinCode}`, no login, base path `/api/v1` | Summary; Requirements [Must] 1; Constraints | 3, 5, 7 | AC-1, AC-10 |
| R-2 `data` is `{pincode, deliveryFee, minimumOrderAmount}` for an active store with an active zone; money `BigDecimal` INR; no ids, timestamps or `isActive` | Desired Outcome; Requirements [Must] 2; Success Criteria 1-2 | 3, 4, 5 | AC-2, AC-3, AC-4, AC-5 |
| R-3 Unknown store, inactive store, no zone and inactive zone all give an identical 404, revealing nothing | Requirements [Must] 3; Risks; Success Criteria 3-5 | 3, 5, 6 | AC-6, AC-7, AC-8, AC-9 |
| R-4 Non-UUID `storeId` gives 400; `pinCode` not exactly 6 digits gives 400 | Requirements [Must] 4; Success Criteria 6; Risks (string pincode) | 3, 5, 6 | AC-11, AC-12 |
| R-5 `ApiResponse` and `ErrorDetails` via `GlobalExceptionHandler`; controller -> service -> repository, MapStruct, no new dependency or migration | Requirements [Must] 5; Constraints; Scope out | 5, 7 | AC-14 |
| R-6 Existing store endpoints unchanged | Scope out; Success Criteria 8 | 2, 6 | AC-13 |
| R-7 Works without an Authorization header | Success Criteria 7 | 3, 5 | AC-1 |

Intent Success Criteria map to: 1-2 AC-2/AC-3, 3 AC-9, 4 AC-8, 5 AC-6/AC-7, 6 AC-11/AC-12, 7 AC-1, 8 AC-13.

## 10. Non-goals
- Listing all zones of a store, or a pincode-first lookup across stores (`GET /stores?pincode=` already exists).
- Returning inactive zones or a `deliverable: false` answer; non-deliverable is always 404.
- Using the fee or minimum order in cart, checkout or orders (later customer steps).
- Changing 001 to 003 endpoints, response shapes or the `StoreMapper`.
- Any write API or admin UI, new table, column, migration or dependency.
- Query parameters, rate limiting, caching, or time-based delivery rules.

## 11. Open questions from the intent
| Question (from intent.md) | Status | Answer / owner |
|---------------------------|--------|----------------|
| None | n/a | The intent lists no open questions. The four decisions made in the `/intent` round (404 for non-deliverable, three-field response, 400 for a bad pincode, public access) were answered by rtyagi412. |
