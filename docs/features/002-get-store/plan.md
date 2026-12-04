# Plan: 002 Get store details (from intent.md 2026-12-04)

- **Status:** approved
- **Spec:** [spec.md](./spec.md) · **Intent:** [intent.md](./intent.md)
- **Branch:** `feat/002-get-store` (cut from `origin/main` by `/build-feature`)

Context: this plan adds public `GET /api/v1/stores/{storeId}`, which returns one active store with its weekly opening hours (spec §3).
- It builds on feature 001, merged in PR #3: `Store`, `StoreRepository`, `StoreService`, `StoreController`, `StoreMapper`, `GlobalExceptionHandler`, `SecurityConfig`, `ApiResponse`, `TestcontainersConfiguration`.
- It also maps "no handler" to 404 (spec C-3) and aligns the api-endpoint skill's id wording with UUID keys (spec C-2).
- Paths: `…` = `src/main/java/com/techspree/bakebyapi`, and `…test` = `src/test/java/com/techspree/bakebyapi`.

No migration. No new dependency.

## Files that change
**Standards**
- `.claude/skills/api-endpoint/SKILL.md` (changed): id wording from `Long` to `UUID` (C-2)

**common**
- `…/common/exception/GlobalExceptionHandler.java` (changed): `NoResourceFoundException` → 404
- `…/common/config/SecurityConfig.java` (changed): allow-list gains `GET /api/v1/stores/*`

**catalog**
- `…/catalog/entity/StoreOperatingHours.java` (new)
- `…/catalog/repository/StoreOperatingHoursRepository.java` (new)
- `…/catalog/repository/StoreRepository.java` (changed): `findByIdAndActiveTrue`
- `…/catalog/dto/OpeningHoursResponse.java` (new)
- `…/catalog/dto/StoreDetailResponse.java` (new)
- `…/catalog/mapper/StoreMapper.java` (changed)
- `…/catalog/service/StoreService.java` (changed): `getStore`
- `…/catalog/controller/StoreController.java` (changed): `getStore`

**Tests**
- `…test/common/exception/GlobalExceptionHandlerTest.java` (new)
- `…test/catalog/repository/StoreOperatingHoursRepositoryTest.java` (new)
- `…test/catalog/repository/StoreRepositoryTest.java` (changed): add tests only
- `…test/catalog/GetStoreIntegrationTest.java` (new)
- `…test/catalog/controller/StoreControllerTest.java` (changed): add tests only
- `…test/common/config/SecurityConfigTest.java` (changed): add tests only

## Order of work
| # | Block | Covers | Depends on | Status |
|---|-------|--------|------------|--------|
| B1 | Unmatched URL gives 404, and id wording in the API standard | AC-14 | - | todo |
| B2 | Opening-hours persistence and active-store lookup | AC-16 | - | todo |
| B3 | Get one store with its opening hours, end to end | AC-1 to AC-13, AC-15 | B1, B2 | todo |

---

### B1 Unmatched URL gives 404, and id wording in the API standard
**Goal:** a request that passes security but matches no handler gets 404 `NOT_FOUND` `ErrorDetails` instead of 500. The API standard says ids are `UUID`.
**Covers:** AC-14 (C-3), plus the C-2 policy text
**Depends on:** none

**Tests**
| Test | Type | Proves |
|------|------|--------|
| `GlobalExceptionHandlerTest.unmatchedUrlIs404ErrorDetails` | `@WebMvcTest(controllers = GlobalExceptionHandler.class)`, `@Import(SecurityConfig.class)`, `@WithMockUser` | AC-14: `GET /api/v1/nothing-here` gives 404, `application/json`, `$.status == 404`, `$.title == "Not Found"`, `$.code == "NOT_FOUND"`, `$.detail == "Resource not found"`, no `$.errors`, and the body does not contain `nothing-here` |
| `GlobalExceptionHandlerTest.unmatchedUrlWithoutTokenIsStill401` | same, without `@WithMockUser` | Default deny is unchanged: `GET /api/v1/nothing-here` with no user gives 401 `UNAUTHENTICATED` |

**Changes**
- `GlobalExceptionHandler`: add the following above the `Exception` catch-all.
  ```java
  @ExceptionHandler(NoResourceFoundException.class)  // org.springframework.web.servlet.resource
  public ResponseEntity<ErrorDetails> handleNoResource(NoResourceFoundException ex) {
    log.debug("No handler for request");            // no path, no request data
    return build(ErrorCode.NOT_FOUND, "Resource not found", List.of());
  }
  ```
  Reuse the existing private `build(...)` and `ErrorCode.NOT_FOUND`. Nothing else changes.
- `.claude/skills/api-endpoint/SKILL.md`, wording only:
  - In "Parameters describe themselves", replace "Use typed values (`Long`, enums, records)" with "Use typed values (`UUID`, enums, records)".
  - Replace the example `listOrders(Long customerId)` with `listOrders(UUID customerId)`.
  - Replace the Javadoc example `listProductsByStore(Long storeId)` with `listProductsByStore(UUID storeId)`.
  - In Input, replace "ids are `@Positive Long`" with "ids are `UUID` path variables (a malformed value is rejected with 400 by the type-mismatch handler)".

**Done when**
- [ ] Tests above written and passing. The existing `SecurityConfigTest.getStoresWithoutTokenIsNotRejectedBySecurity` still passes; it now sees 404 instead of 500.
- [ ] `bash scripts/check-api-rules.sh` ends with `OK`
- [ ] `./mvnw verify` green

---

### B2 Opening-hours persistence and active-store lookup
**Goal:** a store's opening-hours rows can be read in day order, and an active store can be found by id. Inactive stores are not found.
**Covers:** AC-16 (R-6)
**Depends on:** none

**Tests**
| Test | Type | Proves |
|------|------|--------|
| `StoreOperatingHoursRepositoryTest.entityMapsSeedRowsInDayOrder` | `@DataJpaTest` + Testcontainers (`@AutoConfigureTestDatabase(replace = NONE)`, `@Import(TestcontainersConfiguration.class)`) | AC-16: the context starts under `ddl-auto: validate`. For `sector-15`'s id, `findByStoreIdOrderByDayOfWeek` returns 7 rows with `dayOfWeek` 1 to 7 in order, each with `closed == false`, `openingTime == 09:00` and `closingTime == 21:00`. |
| `StoreOperatingHoursRepositoryTest.closedRowMapsNullTimes` | same | Inserts (JDBC) a store plus a Sunday row with `is_closed = TRUE`. That row maps with `closed == true` and null times. |
| `StoreOperatingHoursRepositoryTest.lookupByStoreUsesUniqueIndex` | same | With `SET LOCAL enable_seqscan = off`, `EXPLAIN SELECT * FROM store_operating_hours WHERE store_id = '<sector-15 id>' ORDER BY day_of_week` mentions `uq_store_operating_hours_store_id_day_of_week` |
| `StoreRepositoryTest.findByIdAndActiveTrueFindsActiveOnly` | `@DataJpaTest` (existing class) | `sector-15`'s id gives a present `Store`. A random UUID gives empty. An inactive store inserted with JDBC (`closed-1`, `is_active = FALSE`) gives empty. |

**Changes**
- `StoreOperatingHours`:
  - `@Entity @Table(name = "store_operating_hours")`, extends `BaseEntity`, `@Getter`, `@NoArgsConstructor(access = PROTECTED)`. No setters, no `@Data`, `@ToString` or `@EqualsAndHashCode`.
  - Fields, matching V003:
    - `@ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "store_id", nullable = false) Store store`
    - `@Column(name = "day_of_week", nullable = false) short dayOfWeek`
    - `@Column(name = "opening_time") LocalTime openingTime`
    - `@Column(name = "closing_time") LocalTime closingTime`
    - `@Column(name = "is_closed", nullable = false) boolean closed`
  - `Store` is **not** changed: no back-reference collection.
- `StoreOperatingHoursRepository extends BaseRepository<StoreOperatingHours>`: `List<StoreOperatingHours> findByStoreIdOrderByDayOfWeek(UUID storeId);`. It is a derived query on `store.id`, which reads the FK column with no join.
- `StoreRepository`: add `Optional<Store> findByIdAndActiveTrue(UUID id);`.

**Done when**
- [ ] Tests above written and passing
- [ ] `bash scripts/check-api-rules.sh` and `bash scripts/check-schema-rules.sh` end with `OK`
- [ ] `./mvnw verify` green

---

### B3 Get one store with its opening hours, end to end
**Goal:** anyone can call `GET /api/v1/stores/{storeId}` and get the active store's details and 7-day opening hours. Unknown or inactive ids get 404, malformed ids get 400, and other methods or deeper paths get 401.
**Covers:**
- AC-1 to AC-11 and AC-15: integration
- AC-12: web slice
- AC-13: security slice
**Depends on:** B1 (the 404 behaviour that `SecurityConfigTest` sees for public, unmatched paths) and B2 (repositories)

**Tests**
| Test | Type | Proves |
|------|------|--------|
| `GetStoreIntegrationTest.publicCallReturnsJson` | `@SpringBootTest` + `@AutoConfigureMockMvc` + `@Import(TestcontainersConfiguration.class)`, `@Transactional` (rolls back JDBC inserts). Store ids are read with `JdbcTemplate` (`SELECT id FROM stores WHERE code = ?`). | AC-1 |
| `GetStoreIntegrationTest.returnsSeedStoreDetails` | same | AC-2: all nine `sector-15` values exactly, and `$.page` absent |
| `GetStoreIntegrationTest.hasExactlyTheSpecKeys` | same | AC-3: `$.data` keys equal the ten names, and each `openingHours[i]` keys equal `dayOfWeek`, `closed`, `opensAt`, `closesAt` |
| `GetStoreIntegrationTest.absentAddressLine2IsNull` | same | AC-4 (`sector-16`) |
| `GetStoreIntegrationTest.responseHasNoInternalOrSensitiveFields` | same | AC-5 (raw body contains none of the nine names) |
| `GetStoreIntegrationTest.seedHoursAreMondayToSunday` | same | AC-6: exact `dayOfWeek` order; every entry `closed: false`, `"09:00"`, `"21:00"` |
| `GetStoreIntegrationTest.closedRowIsShownClosed` | same | AC-7: JDBC-inserts active store `test-closed-sun` with Mon to Sat 09:00 to 21:00 rows and a Sunday `is_closed = TRUE` row |
| `GetStoreIntegrationTest.missingDayIsShownClosed` | same | AC-8: active store `test-no-sun` with Mon to Sat rows only |
| `GetStoreIntegrationTest.storeWithNoHoursIsClosedAllWeek` | same | AC-9: active store `test-no-hours` with no rows |
| `GetStoreIntegrationTest.unknownIdIs404` | same | AC-10: random UUID gives 404 `NOT_FOUND`, `detail` "Store not found" |
| `GetStoreIntegrationTest.inactiveStoreIs404LikeUnknown` | same | AC-11: inactive store `closed-1` returns a body equal (JSON) to the unknown-id body |
| `GetStoreIntegrationTest.listStillReturnsElevenStores` | same | AC-15: `GET /api/v1/stores` gives 200 and `totalElements` 11 |
| `StoreControllerTest.getStoreReturnsServiceResult` | `@WebMvcTest(StoreController.class)`, `@Import(SecurityConfig.class)`, `@MockitoBean StoreService` (existing class) | Web-slice happy path: the service result is wrapped as `{"data": …}` with no `page`, and `opensAt` is serialized as `"09:00"` |
| `StoreControllerTest.getStoreNotFoundIsErrorDetails` | same | Web-slice error path: the service throws `ResourceNotFoundException("Store", id)`, giving 404 `NOT_FOUND`. The body does not contain the id. |
| `StoreControllerTest.malformedStoreIdIs400` (parameterized: `abc`, `123`, `%3Cscript%3E`) | same | AC-12: 400 `VALIDATION_FAILED`, `errors[0].field == "storeId"`, `errors[0].message == "must be a valid UUID"`, body does not contain `abc`/`123`/`script`, and the service is never called |
| `SecurityConfigTest.deleteStoreByIdWithoutTokenIs401` | existing slice (`@WebMvcTest(controllers = GlobalExceptionHandler.class)`) | AC-13: `DELETE /api/v1/stores/{uuid}` gives 401 `UNAUTHENTICATED` |
| `SecurityConfigTest.deeperPathUnderStoreIs401` | same | AC-13: `GET /api/v1/stores/{uuid}/products` gives 401 `UNAUTHENTICATED` |
| `SecurityConfigTest.getStoreByIdIsOnAllowList` | same | C-1: `GET /api/v1/stores/{uuid}` with no token is not 401/403. With no controller in this slice it is 404 from B1. |

JDBC inserts for test stores use every NOT NULL column of V001: `name`, `code`, `address_line_1`, `city`, `state`, `pincode`, `phone`, `is_active`. Hours rows use V003 (`store_id`, `day_of_week`, `opening_time`, `closing_time`, `is_closed`).

**Changes**
- `OpeningHoursResponse`: a record with these components:
  - `DayOfWeek dayOfWeek`
  - `boolean closed`
  - `@JsonFormat(pattern = "HH:mm") LocalTime opensAt`
  - `@JsonFormat(pattern = "HH:mm") LocalTime closesAt`

  `@JsonFormat` is `com.fasterxml.jackson.annotation.JsonFormat`, the same annotations package `ApiResponse` uses. Null times serialize as `null`, and the keys are always present.
- `StoreDetailResponse`: record `(UUID id, String name, String code, String addressLine1, String addressLine2, String city, String state, String pincode, String phone, List<OpeningHoursResponse> openingHours)`.
- `StoreMapper`: add these to the existing interface, keeping `toResponse(Store)`. All of it is MapStruct, with no `new …Response(` anywhere.
  - `@Mapping(target = "opensAt", source = "openingTime") @Mapping(target = "closesAt", source = "closingTime") OpeningHoursResponse toOpeningHoursResponse(StoreOperatingHours hours);` (`closed` maps by name).
  - `default DayOfWeek toDayOfWeek(short isoDay) { return DayOfWeek.of(isoDay); }`, which MapStruct uses for `dayOfWeek`.
  - `@Mapping(target = "dayOfWeek", source = "dayOfWeek") @Mapping(target = "closed", constant = "true") @Mapping(target = "opensAt", ignore = true) @Mapping(target = "closesAt", ignore = true) OpeningHoursResponse closedDay(DayOfWeek dayOfWeek);`
  - `@Mapping(target = "openingHours", source = "openingHours") StoreDetailResponse toDetailResponse(Store store, List<OpeningHoursResponse> openingHours);`
- `StoreService`: inject `StoreOperatingHoursRepository`, and add the method below.
  ```java
  /**
   * Gets an active store's contact details and its opening hours for each day of the week.
   *
   * @throws ResourceNotFoundException if no active store has this id
   */
  @Transactional(readOnly = true)
  public StoreDetailResponse getStore(UUID storeId)
  ```
  It works in four steps:
  1. `storeRepository.findByIdAndActiveTrue(storeId)`, or else `throw new ResourceNotFoundException("Store", storeId)`. Log `debug` "Store not found storeId={}" in the supplier.
  2. Load `hoursRepository.findByStoreIdOrderByDayOfWeek(storeId)` and index it by `dayOfWeek`.
  3. For `DayOfWeek.values()` (MONDAY to SUNDAY), use `storeMapper.toOpeningHoursResponse(row)` when a row exists, else `storeMapper.closedDay(day)`.
  4. Return `storeMapper.toDetailResponse(store, week)`, and log `debug` "Got store storeId={}".

  No try/catch.
- `StoreController`: add the method below. The rule script needs no `@SafeText` because the parameter is not a `String`.
  ```java
  @GetMapping("/{storeId}")
  public ApiResponse<StoreDetailResponse> getStore(@PathVariable UUID storeId) {
    return ApiResponse.of(storeService.getStore(storeId));
  }
  ```
- `SecurityConfig`: change the allow-list to `requestMatchers(HttpMethod.GET, ApiPaths.V1 + "/stores", ApiPaths.V1 + "/stores/*").permitAll()`. It stays one allow-list and GET only, and `anyRequest().authenticated()` is unchanged. Update the class Javadoc to name both routes.

**Done when**
- [ ] Tests above written and passing; feature 001 tests unchanged and green
- [ ] `bash scripts/check-api-rules.sh` and `bash scripts/check-schema-rules.sh` end with `OK` (AC-16)
- [ ] `./mvnw verify` green
- [ ] App run (verifier): `GET /api/v1/stores/<sector-15 id>` gives 200, a random UUID gives 404, `/abc` gives 400, `DELETE` gives 401, and `GET /api/v1/stores` still gives 200. Status and body shown for each.

## Risks
- **What it could break:**
  - **Feature 001 (list endpoint).** `StoreService`, `StoreController`, `StoreMapper`, `StoreRepository` and `SecurityConfig` all change. Only methods are added, the existing ones are untouched, and AC-15 plus the 001 test suite guard it.
  - **Existing 500-path tests.** None assert 500. `SecurityConfigTest.getStoresWithoutTokenIsNotRejectedBySecurity` asserts only "not 401/403", so it now passes on 404.
  - **Schema.** No migration. The new entity is read-only and validated by `ddl-auto: validate` (AC-16).
- **Riskiest step: the security allow-list widening (B3).** A loose pattern (`/stores/**`) would make every future store sub-resource public by accident. It is reduced in three ways:
  - The matcher is single-segment `/stores/*` and GET only.
  - AC-13 asserts that a deeper path and a non-GET method stay 401.
  - `getStoreByIdIsOnAllowList` asserts the new route is public.
- **Second risk: MapStruct mapping (B3).** The multi-source `toDetailResponse`, the parameter-sourced `closedDay`, and `short` → `DayOfWeek` via a default method may need small annotation tweaks. `unmappedTargetPolicy = ERROR` turns any gap into a compile error, not a silent null. If an annotation form differs, the implementer adjusts it, keeps the mapping in MapStruct, and notes the change here.
- **Entity types.** `SMALLINT` ↔ `short` and `TIME` ↔ `LocalTime` must pass `validate`. `entityMapsSeedRowsInDayOrder` catches a mismatch at context start.
- **`HH:mm` serialization.** The default `LocalTime` JSON is `"09:00:00"`. `@JsonFormat(pattern = "HH:mm")` fixes it, and AC-6 plus the slice test assert the exact strings.
- **Encoded `<script>` in the path (AC-12).** Spring Security's `StrictHttpFirewall` rejects some encoded characters before MVC runs. `%3C`/`%3E` are not on its blocked list, so the type-mismatch handler should answer. If the test shows otherwise, stop and raise it: changing AC-12 needs the spec owner.
- **Missing-day fill is logic in the service.** It is kept to one loop over `DayOfWeek.values()`, and each entry still comes from the mapper. AC-8 and AC-9 cover it.

## Alternatives not taken
- **A `@OneToMany` `openingHours` collection on `Store`, loaded with `@EntityGraph`.** Not chosen: it changes the entity the list endpoint pages over, and invites accidental loading or N+1 there. Two indexed single-table queries are simpler.
- **`getRequired(id, "Store")` plus an `isActive()` check in the service.** Not chosen: it loads inactive rows and splits the 404 into two code paths. `findByIdAndActiveTrue` keeps "inactive = not found" in the query (C-4).
- **Times as `String` formatted in the mapper.** Not chosen: a typed `LocalTime` with `@JsonFormat` keeps the record honest and the format in one annotation.
- **Day of week as an ISO number.** The spec decided on `DayOfWeek` names.
- **`/stores/**` in the allow-list.** Not chosen: it would make future sub-resources public silently (see Risks).
- **Handling all Spring MVC client errors (405, 406, …) now.** Not chosen: spec C-3 limits this feature to "no handler gives 404".
- **A separate `StoreDetailsController`.** Not chosen: the API standard has one controller per resource, and `StoreController` already owns `/stores`.

## Proof
- **Tests per AC:** see the Coverage check.
- **Build:** `./mvnw verify` green after every block, with the Spotless check and all tests.
- **Rule scripts:** `bash scripts/check-api-rules.sh` and `bash scripts/check-schema-rules.sh` end with `OK`.
- **Verifier:** runs the app against `docker compose` Postgres and calls each of these, showing status and body against spec §3:
  - `GET /api/v1/stores/<sector-15 id>`: 200, nine fields and 7 days 09:00 to 21:00
  - `GET /api/v1/stores/<random uuid>`: 404 `NOT_FOUND`
  - `GET /api/v1/stores/abc`: 400 `VALIDATION_FAILED`, field `storeId`
  - `DELETE /api/v1/stores/<sector-15 id>`: 401 `UNAUTHENTICATED`
  - `GET /api/v1/stores`: 200, 11 stores

## Coverage check
| Spec AC | Block |
|---------|-------|
| AC-1 | B3 |
| AC-2 | B3 |
| AC-3 | B3 |
| AC-4 | B3 |
| AC-5 | B3 |
| AC-6 | B3 |
| AC-7 | B3 |
| AC-8 | B3 |
| AC-9 | B3 |
| AC-10 | B3 |
| AC-11 | B3 |
| AC-12 | B3 |
| AC-13 | B3 |
| AC-14 | B1 |
| AC-15 | B3 |
| AC-16 | B2 |

## Assumptions
- Feature 001 (PR #3) is on `origin/main`, which it is as of 2026-12-04, so B1 to B3 extend existing classes.
- `docs/features/002-get-store/` lives on `feature/002-get-store`. `/build-feature 002` brings only that folder onto `feat/002-get-store`.
- The working tree is clean before `/build-feature`. An unrelated local change to `.mvn/wrapper/maven-wrapper.properties` must be committed or stashed by the user first.
- B3 has 6 production files and 3 test files, inside the "about 8" guide for production code. It is kept whole because the endpoint is not testable without the security, mapper, service and controller pieces together.
- `spring-boot-starter-security-test` (already in `pom.xml`) provides `@WithMockUser` for AC-14.
