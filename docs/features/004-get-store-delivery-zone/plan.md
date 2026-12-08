# Plan: 004 Get store delivery zone by pincode (from intent.md 2026-12-07)

- **Status:** Approved (plan approved by the user in plan mode, 2026-12-07)
- **Spec:** [spec.md](./spec.md) · **Intent:** [intent.md](./intent.md)
- **Branch:** `feat/004-get-store-delivery-zone` (cut from updated `origin/main`; 003 is merged as PR #5, spec C-1 resolved)

Context: adds public `GET /api/v1/stores/{storeId}/delivery-zones/{pinCode}` returning `{pincode, deliveryFee, minimumOrderAmount}` for an active store's active zone; every other outcome is 404 (one code path, one body) or 400. Reuses `BaseEntity`, `BaseRepository`, `CentralMapperConfig`, `ApiResponse`, `ResourceNotFoundException`, the `@Pattern ^[0-9]{6}$` already used in `StoreController.listStores`, and the 400 handling in `GlobalExceptionHandler` (`HandlerMethodValidationException` for `pinCode`, type mismatch for `storeId`). No migration (V005/V006 exist), no dependency.
- Paths: `…` = `src/main/java/com/techspree/bakebyapi`, `…test` = `src/test/java/com/techspree/bakebyapi`.

## Files that change
**catalog**
- `…/catalog/entity/StoreDeliveryZone.java` (new): extends `BaseEntity`; lazy `@ManyToOne(optional=false) Store store` (`store_id`); `String pincode`; `BigDecimal deliveryFee` (`delivery_fee`); `BigDecimal minimumOrderAmount` (`minimum_order_amount`); `boolean active` (`is_active`). `@Getter`, `@NoArgsConstructor(access = PROTECTED)`, no setters.
- `…/catalog/repository/StoreDeliveryZoneRepository.java` (new): `Optional<StoreDeliveryZone> findByStoreIdAndPincodeAndActiveTrueAndStoreActiveTrue(UUID storeId, String pincode)`
- `…/catalog/dto/DeliveryZoneResponse.java` (new): `record(String pincode, BigDecimal deliveryFee, BigDecimal minimumOrderAmount)`
- `…/catalog/mapper/StoreDeliveryZoneMapper.java` (new): `@Mapper(config = CentralMapperConfig.class)`, `DeliveryZoneResponse toResponse(StoreDeliveryZone zone)`
- `…/catalog/service/StoreService.java` (changed): new `getDeliveryZone(UUID storeId, String pincode)`; two new final fields (repository, mapper)
- `…/catalog/controller/StoreController.java` (changed): new `getDeliveryZone`; class Javadoc mentions delivery zones

**common**
- `…/common/config/SecurityConfig.java` (changed): GET allow-list gains `ApiPaths.V1 + "/stores/*/delivery-zones/*"`; class Javadoc lists the fourth route

**Tests**
- `…test/catalog/repository/StoreDeliveryZoneRepositoryTest.java` (new)
- `…test/catalog/GetStoreDeliveryZoneIntegrationTest.java` (new)
- `…test/catalog/controller/StoreControllerTest.java` (changed): add tests only
- `…test/common/config/SecurityConfigTest.java` (changed): add tests only

**Docs**
- `docs/features/004-get-store-delivery-zone/intent.md`, `spec.md` (new)
- `docs/features/004-get-store-delivery-zone/plan.md` (new); block status updates go in the same commits as the code (feat/* hook).

## Order of work
| # | Block | Covers | Depends on | Status |
|---|-------|--------|------------|--------|
| B1 | Delivery-zone entity and active-zone lookup (groundwork, no endpoint) | none (supports AC-2, AC-6 to AC-9; check: `ddl-auto: validate`) | - | done |
| B2 | Get a store's delivery zone by pincode, end to end | AC-1 to AC-14 | B1 | done |

---

### B1 Delivery-zone entity and active-zone lookup
**Goal:** the app maps `store_delivery_zones` and can find one active zone of an active store by `(storeId, pincode)`; nothing is exposed yet.
**Covers:** groundwork for R-2, R-3. Check: context starts under `ddl-auto: validate`.
**Depends on:** none

**Tests**
| Test | Type | Proves |
|------|------|--------|
| `StoreDeliveryZoneRepositoryTest.findsSeededActiveZoneWithExactMoney` | `@DataJpaTest` + Testcontainers (pattern of `StoreOperatingHoursRepositoryTest`) | entity validates; sector-15 / 121006 returns fee `40.00`, min `499.00` (`isEqualByComparingTo`), `getStore().getId()` matches |
| `StoreDeliveryZoneRepositoryTest.emptyForInactiveZone` | same | ballabgarh / 121004 (seed `is_active = FALSE`) gives empty |
| `StoreDeliveryZoneRepositoryTest.emptyForPincodeTheStoreDoesNotServe` | same | sector-15 / 121001 gives empty |
| `StoreDeliveryZoneRepositoryTest.emptyForInactiveStore` | same | JDBC-inserted inactive store with an active zone gives empty |
| `StoreDeliveryZoneRepositoryTest.emptyForUnknownStore` | same | random UUID gives empty |

**Changes**
- `StoreDeliveryZone` and `StoreDeliveryZoneRepository` as listed above. Javadoc on the query: "The active zone of an active store for a pincode; empty for an unknown or inactive store, an unserved pincode or an inactive zone." Derived query only, no string SQL.

**Done when**
- [x] Tests above written and passing; no existing test edited
- [x] `bash scripts/check-api-rules.sh` and `bash scripts/check-schema-rules.sh` end with `OK`
- [x] `./mvnw verify` green

---

### B2 Get a store's delivery zone by pincode, end to end
**Goal:** anyone can call `GET /api/v1/stores/{storeId}/delivery-zones/{pinCode}` and get the zone's pincode, fee and minimum order; every non-deliverable case is the same 404, bad ids are 400, other methods and shapes are 401.
**Covers:** AC-1 to AC-12 (R-1 to R-4, R-7) integration; AC-13 regression; AC-14 scripts, `verify`, app run
**Depends on:** B1

**Tests**
| Test | Type | Proves |
|------|------|--------|
| `GetStoreDeliveryZoneIntegrationTest.publicCallReturnsJson` | `@SpringBootTest` + `@AutoConfigureMockMvc` + `@Import(TestcontainersConfiguration.class)`, `@Transactional`, ids via `JdbcTemplate` (helpers as in `GetStoreOperatingHoursIntegrationTest`) | AC-1: no Authorization header, 200, JSON |
| `…seededZoneReturnsFeeAndMinimum` | same | AC-2: `{"pincode":"121006","deliveryFee":40.00,"minimumOrderAmount":499.00}` |
| `…freeDeliveryZoneReturnsZeroFee` | same | AC-3: 121007 gives 0.00 and 299.00 |
| `…hasExactlyTheSpecShape` | same | AC-4: `$.data` object, no `$.page`, exactly three keys, raw body has none of `id`, `storeId`, `isActive`, `active`, `createdAt`, `updatedAt` |
| `…moneyIsExactDecimal` | same | AC-5: JDBC-inserted zone with fee `39.90` / min `0.10` serialises exactly |
| `…unknownStoreIs404` | same | AC-6: 404 `NOT_FOUND`, `detail` "Delivery zone not found" |
| `…inactiveStoreIs404LikeUnknown` | same | AC-7: body JSON equals the AC-6 body, no `errors` key |
| `…unservedPincodeIs404LikeUnknown` | same | AC-8: sector-15 / 121001, same body |
| `…inactiveZoneIs404LikeUnknown` | same | AC-9: JDBC-inserted active store with `is_active = FALSE` zone, same body (not reliant on ballabgarh being active) |
| `…badPinCodeIs400` (parameterized: `12100`, `1210066`, `12100a`, `%3Cscript%3E`) | same | AC-11: 400 `VALIDATION_FAILED`, `errors[0].field == "pinCode"`, message "must be exactly 6 digits", value not echoed |
| `…malformedStoreIdIs400` (parameterized: `abc`, `123`, `%3Cscript%3E`) | same | AC-12: `errors[0].field == "storeId"`, "must be a valid UUID" |
| `StoreControllerTest.getDeliveryZoneReturnsServiceResult` | `@WebMvcTest(StoreController.class)`, `@Import(SecurityConfig.class)`, `@MockitoBean StoreService` (existing class) | web slice happy path: `{"data": {...}}`, no `page`, money as numbers |
| `StoreControllerTest.getDeliveryZoneNotFoundIsErrorDetails` | same | service throws `ResourceNotFoundException("Delivery zone", id)` gives 404 `NOT_FOUND`, body has no id |
| `StoreControllerTest.getDeliveryZoneBadPinCodeIs400` | same | AC-11 at the slice: service never called |
| `StoreControllerTest.getDeliveryZoneMalformedStoreIdIs400` | same | AC-12 at the slice: service never called |
| `SecurityConfigTest.writeMethodsOnDeliveryZoneWithoutTokenAre401` (POST, PUT, DELETE) | existing slice (`@WebMvcTest(controllers = GlobalExceptionHandler.class)`) | AC-10: 401 `UNAUTHENTICATED` |
| `SecurityConfigTest.deliveryZonesWithoutPincodeIs401` | same | AC-10: `GET /stores/{uuid}/delivery-zones` is 401 |
| `SecurityConfigTest.deeperPathUnderDeliveryZoneIs401` | same | AC-10: `GET /stores/{uuid}/delivery-zones/121006/x` is 401 |
| `SecurityConfigTest.getDeliveryZoneIsOnAllowList` | same | C-2: `GET /stores/{uuid}/delivery-zones/121006` with no token is not 401/403 |
| existing `ListStoresIntegrationTest`, `GetStoreIntegrationTest`, `GetStoreOperatingHoursIntegrationTest`, `StoreControllerTest`, `SecurityConfigTest` | unchanged | AC-13: earlier endpoints unchanged |

JDBC inserts for test stores use every NOT NULL column of V001 (`name`, `code`, `address_line_1`, `city`, `state`, `pincode`, `phone`, `is_active`); zone rows use V005 (`store_id`, `pincode`, `delivery_fee`, `minimum_order_amount`, `is_active`).

**Changes**
- `DeliveryZoneResponse` and `StoreDeliveryZoneMapper` (new), as above.
- `StoreService.getDeliveryZone(UUID storeId, String pincode)`, `@Transactional(readOnly = true)`, returns `DeliveryZoneResponse`. Javadoc: "Gets the delivery fee and minimum order amount for an active store's active delivery zone at a pincode." plus `@throws ResourceNotFoundException if the store is unknown or inactive, or has no active delivery zone for this pincode`. Body: `zoneRepository.findBy…(storeId, pincode)`; empty gives debug log "Delivery zone not found storeId={}" and `throw new ResourceNotFoundException("Delivery zone", storeId)`; otherwise map via `StoreDeliveryZoneMapper`, debug log "Got delivery zone storeId={}". No try/catch, no `new …Response(`, pincode not logged.
- `StoreController`:
  ```java
  @GetMapping("/{storeId}/delivery-zones/{pinCode}")
  public ApiResponse<DeliveryZoneResponse> getDeliveryZone(
      @PathVariable UUID storeId,
      @PathVariable("pinCode")
          @Pattern(regexp = "^[0-9]{6}$", message = "must be exactly 6 digits")
          String pinCode) {
    return ApiResponse.of(storeService.getDeliveryZone(storeId, pinCode));
  }
  ```
- `SecurityConfig`: add `ApiPaths.V1 + "/stores/*/delivery-zones/*"` to the GET `permitAll()` matchers; Javadoc updated. `anyRequest().authenticated()` unchanged.

**Done when**
- [x] Tests above written and passing
- [x] `bash scripts/check-api-rules.sh` and `bash scripts/check-schema-rules.sh` end with `OK`
- [x] `./mvnw verify` green (`BUILD SUCCESS`, 0 failures, 0 errors) and `./mvnw spotless:check` clean
- [x] App run (verifier): `GET /api/v1/stores/<sector-15 id>/delivery-zones/121006` gives 200 with the AC-2 body; `/121001` gives 404; `/12100` gives 400; `/abc/delivery-zones/121006` gives 400; `DELETE` gives 401; `GET /api/v1/stores/<sector-15 id>` still 200. Status and body shown for each.

## Risks
- **What it could break:** `StoreController`, `StoreService` and `SecurityConfig` gain members only; no existing method changes. Constructor injection adds two collaborators to `StoreService`, so any test that builds it by hand would fail to compile (none known; tests use `@MockitoBean`). No schema change.
- **Riskiest step: the security allow-list (B2).** A loose pattern (`/stores/**`) would expose future sub-resources. Mitigation: `/stores/*/delivery-zones/*` is GET-only and one segment each; tests for write methods, missing pincode, deeper path, and the unchanged 003 and `/products` behaviour.
- **Information leak:** the four not-found cases must be indistinguishable. All come from one empty-Optional branch; AC-7 to AC-9 compare bodies with AC-6.
- **Entity vs schema drift:** a wrong column name or type fails `ddl-auto: validate` at startup; B1's test catches it before the endpoint exists. `BigDecimal` scale: Postgres returns `NUMERIC(10,2)` with scale 2, asserted by AC-2/AC-5.
- **Derived-query property path:** `…AndStoreActiveTrue` joins through the lazy `store`; B1 tests prove it filters inactive stores (a wrong property name would fail at context start).
- **`pinCode` error field name:** relies on `@PathVariable("pinCode")` being explicit; covered by AC-11.

## Alternatives not taken
- **Two queries (store existence check, then zone), reusing `existsByIdAndActiveTrue`.** Two round trips and two failure paths that could drift apart; one joined query is simpler (spec C-3).
- **A new `DeliveryZoneController`/`DeliveryZoneService`.** Same `/stores` base path and a single method; adding it to the existing classes is smaller. Revisit if zone endpoints multiply.
- **Native `@Query`.** The derived query is enough and keeps the "derived or named-param only" rule.
- **Returning `deliverable: false` with 200.** Rejected in the intent; non-deliverable is 404.
- **`@SafeText` on `pinCode`.** The strict `@Pattern` whitelist already rejects markup.
- **Three blocks (separate security block).** About 6 main files; two green, testable blocks suffice.

## Proof
- Tests per AC as listed per block; `./mvnw verify` green; `spotless:check` clean; both rule scripts end with `OK`.
- The verifier's run of the endpoint (happy and error paths) matches spec section 3.

## Coverage check
| Spec AC | Block |
|---------|-------|
| AC-1 to AC-14 | B2 |
| (groundwork for AC-2, AC-6 to AC-9) | B1 |

## Assumptions
- Branch `feat/004-get-store-delivery-zone` is cut from `origin/main` (includes PR #5) by `/build-feature`; the current checkout `feat/003-…` is not built on.
- Uncommitted local edits to `.mvn/wrapper/maven-wrapper.properties` and `src/main/resources/application.yaml` are not part of this feature and are not committed.
- Spec Status was Draft when this plan was written; running `/plan 004` is treated as the product owner's approval, and the spec's Status is set to Approved together with the plan.
- Seed rows from V002 and V006 are present; tests that need other states insert their own rows via JDBC in a rolled-back transaction.
