# Plan: 003 Get store operating hours (from intent.md 2026-12-06)

- **Status:** Approved
- **Spec:** [spec.md](./spec.md) · **Intent:** [intent.md](./intent.md)
- **Branch:** `feat/003-get-store-operating-hours` (cut from `origin/main` by `/build-feature`; feature 002 is merged as PR #4, so spec C-1 is resolved)

Context: adds public `GET /api/v1/stores/{storeId}/operating-hours`, returning only the 7-day hours list (spec section 3). It reuses everything feature 002 added: `StoreOperatingHours`, `StoreOperatingHoursRepository`, `OpeningHoursResponse`, `StoreMapper.toOpeningHoursResponse` and `closedDay`, and the typed-UUID 400 handling.
- Paths: `…` = `src/main/java/com/techspree/bakebyapi`, `…test` = `src/test/java/com/techspree/bakebyapi`.
- No migration, no new dependency, no new DTO, entity or mapper method.

## Files that change
**common**
- `…/common/config/SecurityConfig.java` (changed): GET allow-list gains `ApiPaths.V1 + "/stores/*/operating-hours"`; class Javadoc names the third route

**catalog**
- `…/catalog/repository/StoreRepository.java` (changed): `boolean existsByIdAndActiveTrue(UUID id)`
- `…/catalog/service/StoreService.java` (changed): private `weekFor(UUID)` extracted from `getStore`; new `getOperatingHours(UUID)`
- `…/catalog/controller/StoreController.java` (changed): `getOperatingHours`

**Tests**
- `…test/catalog/repository/StoreRepositoryTest.java` (changed): add tests only
- `…test/catalog/GetStoreOperatingHoursIntegrationTest.java` (new)
- `…test/catalog/controller/StoreControllerTest.java` (changed): add tests only
- `…test/common/config/SecurityConfigTest.java` (changed): add tests only

## Order of work
| # | Block | Covers | Depends on | Status |
|---|-------|--------|------------|--------|
| B1 | Shared weekly-hours builder and active-store existence check (groundwork, no behaviour change) | AC-10 | - | done |
| B2 | Get a store's operating hours, end to end | AC-1 to AC-9, AC-11, AC-12 | B1 | done |

---

### B1 Shared weekly-hours builder and active-store existence check
**Goal:** `getStore` builds its 7-day list through one private method that `getOperatingHours` can reuse, and an active store's existence can be checked without loading it. `GET /api/v1/stores/{storeId}` behaves exactly as before.
**Covers:** AC-10 (R-6), spec C-3
**Depends on:** none

**Tests**
| Test | Type | Proves |
|------|------|--------|
| `StoreRepositoryTest.existsByIdAndActiveTrueIsTrueOnlyForActiveStores` | `@DataJpaTest` + Testcontainers (existing class) | `sector-15`'s id gives `true`; a random UUID gives `false`; an inactive store inserted with JDBC (`is_active = FALSE`) gives `false` |
| existing `GetStoreIntegrationTest` (all 11), `StoreControllerTest`, `ListStoresIntegrationTest` | unchanged | AC-10: `getStore` output is unchanged and `GET /api/v1/stores` still returns 11 stores |

**Changes**
- `StoreRepository`: add `boolean existsByIdAndActiveTrue(UUID id);` with a one-line Javadoc ("true only for an active store"). Derived query, no string SQL.
- `StoreService`: move steps 2 and 3 of `getStore` (load rows by `findByStoreIdOrderByDayOfWeek`, index by day, fill `MONDAY` to `SUNDAY`, `closedDay` for missing days) into `private List<OpeningHoursResponse> weekFor(UUID storeId)`. `getStore` keeps its active-store lookup and now calls `weekFor(storeId)`. No other change to `getStore`.

**Done when**
- [x] Test above written and passing; no existing test edited
- [x] `bash scripts/check-api-rules.sh` and `bash scripts/check-schema-rules.sh` end with `OK`
- [x] `./mvnw verify` green

---

### B2 Get a store's operating hours, end to end
**Goal:** anyone can call `GET /api/v1/stores/{storeId}/operating-hours` and get the active store's 7 days. Unknown or inactive ids get 404, malformed ids get 400, other methods and deeper paths get 401.
**Covers:**
- AC-1 to AC-8 and AC-11 (R-1 to R-5): integration
- AC-1, AC-3 and AC-11 again at the web slice, with the service mocked
- AC-9: security slice
- AC-12: scripts and `verify`
**Depends on:** B1

**Tests**
| Test | Type | Proves |
|------|------|--------|
| `GetStoreOperatingHoursIntegrationTest.publicCallReturnsJson` | `@SpringBootTest` + `@AutoConfigureMockMvc` + `@Import(TestcontainersConfiguration.class)`, `@Transactional`; ids read via `JdbcTemplate`, same helpers as `GetStoreIntegrationTest` | AC-1: no `Authorization` header, 200, `application/json` |
| `GetStoreOperatingHoursIntegrationTest.seedHoursAreMondayToSunday` | same | AC-2: 7 entries, exact `dayOfWeek` order, each `closed: false`, `"09:00"`, `"21:00"` |
| `GetStoreOperatingHoursIntegrationTest.hasExactlyTheSpecShape` | same | AC-3: `$.data` is an array, no `$.page`, each entry has exactly the four keys, raw body has none of `id`, `isActive`, `active`, `createdAt`, `updatedAt`, `name`, `phone` |
| `GetStoreOperatingHoursIntegrationTest.closedRowIsShownClosed` | same | AC-4: JDBC-inserted active store `test-closed-sun`, Sunday row `is_closed = TRUE` |
| `GetStoreOperatingHoursIntegrationTest.missingDayIsShownClosed` | same | AC-5: active store `test-no-sun`, Monday to Saturday rows only |
| `GetStoreOperatingHoursIntegrationTest.storeWithNoHoursIsClosedAllWeek` | same | AC-6: active store `test-no-hours`, no rows |
| `GetStoreOperatingHoursIntegrationTest.unknownIdIs404` | same | AC-7: random UUID gives 404 `NOT_FOUND`, `detail` "Store not found" |
| `GetStoreOperatingHoursIntegrationTest.inactiveStoreIs404LikeUnknown` | same | AC-8: JDBC-inserted inactive store `test-hours-inactive` (with hours rows) body equals the unknown-id body (JSON), no `errors` key, id not echoed |
| `GetStoreOperatingHoursIntegrationTest.malformedStoreIdIs400` (parameterized: `abc`, `123`, `%3Cscript%3E`) | same | AC-11: 400 `VALIDATION_FAILED`, `errors[0].field == "storeId"`, message "must be a valid UUID", value not echoed |
| `StoreControllerTest.getOperatingHoursReturnsServiceResult` | `@WebMvcTest(StoreController.class)`, `@Import(SecurityConfig.class)`, `@MockitoBean StoreService` (existing class) | Web-slice happy path: the list is wrapped as `{"data": [...]}`, no `page`, times serialized as `"09:00"` |
| `StoreControllerTest.getOperatingHoursNotFoundIsErrorDetails` | same | Web-slice error path: service throws `ResourceNotFoundException("Store", id)`, giving 404 `NOT_FOUND`; body lacks the id |
| `StoreControllerTest.getOperatingHoursMalformedIdIs400` | same | AC-11 at the slice: 400, service never called |
| `SecurityConfigTest.writeMethodsOnOperatingHoursWithoutTokenAre401` (POST, PUT, DELETE) | existing slice (`@WebMvcTest(controllers = GlobalExceptionHandler.class)`) | AC-9: 401 `UNAUTHENTICATED` |
| `SecurityConfigTest.deeperPathUnderOperatingHoursIs401` | same | AC-9: `GET /api/v1/stores/{uuid}/operating-hours/x` gives 401 |
| `SecurityConfigTest.storeProductsPathIsStill401` | same | AC-9: `GET /api/v1/stores/{uuid}/products` gives 401 (new matcher must not widen access) |
| `SecurityConfigTest.getOperatingHoursIsOnAllowList` | same | C-2: `GET /api/v1/stores/{uuid}/operating-hours` with no token is not 401/403 (404 from the no-handler rule in this slice) |

JDBC inserts for test stores use every NOT NULL column of V001 (`name`, `code`, `address_line_1`, `city`, `state`, `pincode`, `phone`, `is_active`) and V003 for hours rows (`store_id`, `day_of_week`, `opening_time`, `closing_time`, `is_closed`), as in `GetStoreIntegrationTest`.

**Changes**
- `StoreService.getOperatingHours(UUID storeId)`, `@Transactional(readOnly = true)`, returns `List<OpeningHoursResponse>`. Javadoc: "Gets an active store's operating hours for each day of the week, Monday to Sunday." plus `@throws ResourceNotFoundException if no active store has this id`. Steps:
  1. If `!storeRepository.existsByIdAndActiveTrue(storeId)`, log debug "Store not found storeId={}" and `throw new ResourceNotFoundException("Store", storeId)`.
  2. `List<OpeningHoursResponse> week = weekFor(storeId);` log debug "Got operating hours storeId={}"; return it.
  No try/catch, no `new …Response(`.
- `StoreController`: add
  ```java
  @GetMapping("/{storeId}/operating-hours")
  public ApiResponse<List<OpeningHoursResponse>> getOperatingHours(@PathVariable UUID storeId) {
    return ApiResponse.of(storeService.getOperatingHours(storeId));
  }
  ```
  No `@SafeText` needed (not a `String`). Update the class Javadoc to mention operating hours.
- `SecurityConfig`: `requestMatchers(HttpMethod.GET, ApiPaths.V1 + "/stores", ApiPaths.V1 + "/stores/*", ApiPaths.V1 + "/stores/*/operating-hours").permitAll()`. Still one allow-list, GET only; `anyRequest().authenticated()` unchanged.

**Done when**
- [x] Tests above written and passing
- [x] `bash scripts/check-api-rules.sh` and `bash scripts/check-schema-rules.sh` end with `OK` (AC-12)
- [x] `./mvnw verify` green (`BUILD SUCCESS`, 0 failures, 0 errors) and `./mvnw spotless:check` clean
- [x] App run (verifier): `GET /api/v1/stores/<sector-15 id>/operating-hours` gives 200 with 7 entries, a random UUID gives 404, `/abc/operating-hours` gives 400, `DELETE` gives 401, `GET /api/v1/stores/<sector-15 id>` still gives 200. Status and body shown for each.

## Risks
- **What it could break:**
  - **Feature 002 `getStore` (B1).** The refactor touches its code. Mitigation: move code without changing it, add no test edits, and let all 002 tests plus AC-10 guard it.
  - **Feature 001 list endpoint.** Same classes change; only methods are added. `ListStoresIntegrationTest` stays green.
  - **Schema.** No migration; nothing to break.
- **Riskiest step: the security allow-list (B2).** A loose pattern such as `/stores/**` would expose future sub-resources like `/stores/{id}/products`. Reduced by the single-segment pattern `/stores/*/operating-hours`, GET only, plus tests that POST/PUT/DELETE, a deeper path and `/products` all stay 401.
- **Information leak:** an inactive store must not look different from an unknown one. Both come from the same `existsByIdAndActiveTrue` false branch; AC-8 compares the two bodies.
- **Duplication drift:** two methods building weeks would diverge. Both use `weekFor` (B1), and AC-12 notes a single builder.

## Alternatives not taken
- **Reuse `findByIdAndActiveTrue` for the check.** Loads a whole store row that is then discarded; `existsBy…` is one cheap query.
- **Have `getOperatingHours` call `getStore(...).openingHours()`.** Needs no refactor, but loads the store and maps nine fields to throw most away, and couples the endpoints.
- **Wrap the response as `{storeId, days}`.** Rejected in the intent; the bare list matches `openingHours`.
- **`/stores/**` allow-list entry.** Too broad (see Risks).
- **Three or more blocks (separate security block).** The change is about 4 main files; two blocks keeps each green and testable.

## Proof
- Tests per AC as listed per block; `./mvnw verify` green; `spotless:check` clean; both rule scripts end with `OK`.
- The verifier's run of the new endpoint (happy and error paths) matches spec section 3.

## Coverage check
| Spec AC | Block |
|---------|-------|
| AC-1 to AC-9 | B2 |
| AC-10 | B1 |
| AC-11, AC-12 | B2 |

## Assumptions
- Branch is `feat/003-get-store-operating-hours`, cut from `origin/main` (which includes merged PR #4).
- The uncommitted local edits to `.mvn/wrapper/maven-wrapper.properties` and `src/main/resources/application.yaml` are not part of this feature and are not committed.
- The spec's lowercase `Status: approved` counts as Approved.
- `docs/features/003-get-store-operating-hours/` (intent, spec, this plan) are committed with the feature; a `feat/*` commit that changes `src/main` must also change `plan.md` (hook), so block status updates go in the same commits.
