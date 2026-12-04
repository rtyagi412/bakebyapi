# Plan: 001 List stores (from intent.md 2026-12-04)

- **Status:** Approved
- **Spec:** [spec.md](./spec.md) · **Intent:** [intent.md](./intent.md)
- **Branch:** `feat/001-list-stores` (cut from `origin/main` by `/build-feature`)

Context: this is the first endpoint in the codebase. It builds the shared `common` layer the standards rely
on (spec C-2), the first `SecurityConfig` (C-4), MapStruct (C-3) and public `GET /api/v1/stores` with
paging and a pincode delivery filter. The base package is `com.techspree.bakebyapi` (below, `…` =
`src/main/java/com/techspree/bakebyapi`, and `…test` = `src/test/java/com/techspree/bakebyapi`).

## Files that change
**Build**
- `pom.xml` (changed): property `mapstruct.version` = `1.6.3`. Add dependency `org.mapstruct:mapstruct`.
  In **both** `maven-compiler-plugin` executions (`default-compile`, `default-testCompile`), set
  `annotationProcessorPaths` in this order: `lombok`, `org.projectlombok:lombok-mapstruct-binding:0.2.0`,
  `org.mapstruct:mapstruct-processor:${mapstruct.version}`.

**Migration**
- `src/main/resources/db/migration/V007__add_stores_name_index.sql` (new)

**common**
- `…/common/persistence/BaseEntity.java` (new)
- `…/common/persistence/BaseRepository.java` (new)
- `…/common/exception/ErrorCode.java` (new)
- `…/common/exception/ResourceNotFoundException.java` (new)
- `…/common/exception/ErrorDetails.java` (new)
- `…/common/exception/GlobalExceptionHandler.java` (new)
- `…/common/validation/SafeText.java` (new)
- `…/common/validation/SafeTextValidator.java` (new)
- `…/common/config/SecurityConfig.java` (new)
- `…/common/config/CentralMapperConfig.java` (new)
- `…/common/web/ApiPaths.java` (new)
- `…/common/dto/ApiResponse.java` (new)
- `…/common/dto/PageInfo.java` (new)

**catalog**
- `…/catalog/entity/Store.java` (new)
- `…/catalog/repository/StoreRepository.java` (new)
- `…/catalog/dto/StoreResponse.java` (new)
- `…/catalog/mapper/StoreMapper.java` (new)
- `…/catalog/service/StoreService.java` (new)
- `…/catalog/controller/StoreController.java` (new)

**Tests**
- `…test/TestcontainersConfiguration.java` (changed): make the class and its bean method `public`, so tests
  in sub-packages can `@Import` it. Pin the image to `postgres:18` to match `compose.yaml` (`uuidv7()`
  needs PostgreSQL 18).
- `…test/catalog/repository/StoreRepositoryTest.java` (new)
- `…test/common/validation/SafeTextValidatorTest.java` (new)
- `…test/common/config/SecurityConfigTest.java` (new)
- `…test/catalog/controller/StoreControllerTest.java` (new)
- `…test/catalog/ListStoresIntegrationTest.java` (new)

## Order of work
| # | Block | Covers | Depends on | Status |
|---|-------|--------|------------|--------|
| B1 | Store persistence and name index | AC-20 | - | done |
| B2 | Error handling and default-deny security | AC-19 | B1 | done |
| B3 | List active stores, paged, end to end | AC-1, AC-2, AC-3, AC-4, AC-5, AC-6, AC-12, AC-13, AC-14, AC-15, AC-16, AC-18 | B1, B2 | done |
| B4 | Pincode delivery filter | AC-7, AC-8, AC-9, AC-10, AC-11, AC-17, AC-21 | B3 | done |

---

### B1 Store persistence and name index
**Goal:** active stores can be read from the database, in name order, through a mapped `Store` entity
backed by a new partial index.
**Covers:** AC-20 (R-8)
**Depends on:** none

**Tests**
| Test | Type | Proves |
|------|------|--------|
| `StoreRepositoryTest.migrationsCreatePartialNameIndex` | `@DataJpaTest` + Testcontainers (`@AutoConfigureTestDatabase(replace = NONE)`, `@Import(TestcontainersConfiguration.class)`) | AC-20: `pg_indexes` has `idx_stores_name` on `stores`, and its `indexdef` contains `(name)` and `WHERE is_active` |
| `StoreRepositoryTest.storeEntityMapsSeedRow` | same | AC-20: the context starts under `ddl-auto: validate`; `sector-16` loads with `addressLine2 == null` and `addressLine1 == "SCO 24, Sector 16 Market"` |
| `StoreRepositoryTest.findByActiveTrueExcludesInactiveAndSortsByName` | same | inserts an inactive store (JDBC), then `findByActiveTrue(PageRequest.of(0, 20, Sort.by("name", "code")))` returns 11 rows, first `Bakeby Ballabgarh`, without the inactive one |
| `StoreRepositoryTest.activeNameOrderUsesNameIndex` | same | with `SET LOCAL enable_seqscan = off`, `EXPLAIN SELECT * FROM stores WHERE is_active ORDER BY name` mentions `idx_stores_name` |

**Changes**
- `V007__add_stores_name_index.sql`: one line, `CREATE INDEX idx_stores_name ON stores (name) WHERE is_active;`.
  Do not touch V001 to V006.
- `BaseEntity`: `@MappedSuperclass`, `@Getter`. `@Id UUID id` (no generator: the DB default fills it,
  per data-schema), `@Column(name = "created_at", nullable = false, insertable = false, updatable = false) Instant createdAt`,
  and the same for `updatedAt`.
- `ErrorCode`: enum with an `HttpStatus status` field: `VALIDATION_FAILED(400)`, `UNAUTHENTICATED(401)`,
  `FORBIDDEN(403)`, `NOT_FOUND(404)` and `INTERNAL_ERROR(500)`. Add others only when a later feature needs them.
- `ResourceNotFoundException`: `RuntimeException` with constructor `(String resource, Object key)`, error code `NOT_FOUND`,
  and the message `"<resource> not found"`, which never includes the key.
- `BaseRepository<T extends BaseEntity>`: `@NoRepositoryBean`, `extends JpaRepository<T, UUID>`, with
  `default T getRequired(UUID id, String resource)` that throws `ResourceNotFoundException`.
- `Store`: `@Entity @Table(name = "stores")`, extends `BaseEntity`, `@Getter`,
  `@NoArgsConstructor(access = PROTECTED)`, no setters, no `@Data`, `@ToString` or `@EqualsAndHashCode`.
  Every field has an explicit `@Column(name = …, length = …, nullable = …)` matching V001: `name` 150, `code` 30,
  `address_line_1` 255 → `addressLine1`, `address_line_2` 255 nullable → `addressLine2`, `city` 100, `state` 100,
  `pincode` 10, `phone` 20, `is_active` → `boolean active`. The explicit names are needed because
  the default naming turns `addressLine1` into `address_line1`.
- `StoreRepository extends BaseRepository<Store>`: `Page<Store> findByActiveTrue(Pageable pageable);`.
- `TestcontainersConfiguration`: `public`, `postgres:18` (see Files).

**Done when**
- [x] Tests above written and passing
- [x] `bash scripts/check-schema-rules.sh` and `bash scripts/check-api-rules.sh` end with `OK`
- [x] `./mvnw verify` green

---

### B2 Error handling and default-deny security
**Goal:** every route except `GET /api/v1/stores` needs authentication, and every error, including 401
and 403 from Spring Security, comes back as `ErrorDetails` JSON with a `code`.
**Covers:** AC-19 (R-1)
**Depends on:** B1 (`ErrorCode`, `ResourceNotFoundException`)

**Tests**
| Test | Type | Proves |
|------|------|--------|
| `SecurityConfigTest.postStoresWithoutTokenIs401ErrorDetails` | `@WebMvcTest` (no controllers), `@Import(SecurityConfig.class)` | AC-19: `POST /api/v1/stores` → 401, `application/json`, `$.code == "UNAUTHENTICATED"`, `$.status == 401` |
| `SecurityConfigTest.otherRouteWithoutTokenIs401` | same | `GET /api/v1/anything` → 401 `UNAUTHENTICATED`; no `WWW-Authenticate: Basic` header, so HTTP Basic is off |
| `SafeTextValidatorTest` (parameterized) | plain JUnit | `null` and `"Bakeby"` are valid; `"<script>"`, `"a>b"`, `"a\u0000b"` and `"a\u001Fb"` are invalid |

**Changes**
- `ApiPaths`: `final` class, private constructor, `public static final String V1 = "/api/v1";`.
- `ErrorDetails`: record `(int status, String title, String detail, String code, List<FieldError> errors)`.
  Nested record `FieldError(String field, String message)`. Use `@JsonInclude(NON_EMPTY)` on `errors`, so
  the key appears only for validation errors.
- `GlobalExceptionHandler`: `@RestControllerAdvice`, the only place that builds `ErrorDetails`, through
  one private `build(ErrorCode, String detail, List<FieldError>)` returning `ResponseEntity<ErrorDetails>`.
  The title is the HTTP reason phrase. Handlers:
  - `HandlerMethodValidationException` → 400 `VALIDATION_FAILED`, one `FieldError` per invalid parameter,
    named after the request parameter (e.g. `size`), with the constraint's default message.
  - `ConstraintViolationException` and `MethodArgumentNotValidException` → the same shape, for future request bodies.
  - `MethodArgumentTypeMismatchException` → 400 `VALIDATION_FAILED`, `FieldError(<param name>, "must be a valid <type>")`,
    where `<type>` is a friendly label (`integer`, `number`, `boolean`, else the simple class name).
    The rejected value is never echoed.
  - `ResourceNotFoundException` → 404 `NOT_FOUND`.
  - `AuthenticationException` → 401 `UNAUTHENTICATED`, detail "Authentication is required".
  - `AccessDeniedException` → 403 `FORBIDDEN`.
  - `Exception` → 500 `INTERNAL_ERROR`, fixed detail "An unexpected error occurred". Log the exception
    at `error` with its class name only, never request data.
- `SafeText` and `SafeTextValidator`: `@Constraint` on fields and parameters; `null` is valid; rejects `<`,
  `>` and any `Character.isISOControl` char. Message: "contains characters that are not allowed".
- `SecurityConfig`: `@Configuration @EnableWebSecurity`, with a `SecurityFilterChain` bean that has
  `csrf` disabled (stateless, no cookies), `sessionCreationPolicy(STATELESS)`, `httpBasic` and `formLogin`
  disabled, and `authorizeHttpRequests`:
  `requestMatchers(HttpMethod.GET, ApiPaths.V1 + "/stores").permitAll()` (the **single public allow-list**),
  then `anyRequest().authenticated()`. Exception handling uses an `AuthenticationEntryPoint` and an
  `AccessDeniedHandler` that call `HandlerExceptionResolver` (injected with
  `@Qualifier("handlerExceptionResolver")`)`.resolveException(...)`. They build no JSON themselves.

**Done when**
- [x] Tests above written and passing; `BakebyapiApplicationTests.contextLoads` still passes
- [x] `bash scripts/check-api-rules.sh` ends with `OK`
- [x] `./mvnw verify` green

---

### B3 List active stores, paged, end to end
**Goal:** anyone can call `GET /api/v1/stores` and get active stores sorted by name, paged, in
`ApiResponse` form, with bad paging or a `sort` parameter rejected with 400.
**Covers:** AC-1, AC-2, AC-3, AC-4, AC-5, AC-6, AC-12, AC-13 (integration); AC-14, AC-15, AC-16, AC-18 (web slice)
**Depends on:** B1, B2

**Tests**
| Test | Type | Proves |
|------|------|--------|
| `ListStoresIntegrationTest.publicCallReturnsJson` | `@SpringBootTest` + `@AutoConfigureMockMvc` + `@Import(TestcontainersConfiguration.class)`, `@Transactional` (rolls back JDBC inserts) | AC-1 |
| `ListStoresIntegrationTest.listsAllActiveSeedStoresWithPageInfo` | same | AC-2 |
| `ListStoresIntegrationTest.sortsByName` | same | AC-3 (first `Bakeby Ballabgarh`, last `Bakeby Sector 9`) |
| `ListStoresIntegrationTest.excludesInactiveStore` | same | AC-4 (inserts `('Bakeby Closed', 'closed-1', …, is_active = FALSE)` with `JdbcTemplate`) |
| `ListStoresIntegrationTest.itemHasExactlyTheSpecFields` | same | AC-5 (key set equals the nine names; `id` parses as UUID; `sector-16` has `addressLine2: null`) |
| `ListStoresIntegrationTest.responseHasNoInternalOrSensitiveFields` | same | AC-6 (raw body contains none of the listed names) |
| `ListStoresIntegrationTest.secondPageOfFive` | same | AC-12 (items 6 to 10: `Bakeby Sector 16` … `Bakeby Sector 86`) |
| `ListStoresIntegrationTest.pageBeyondEndIsEmpty` | same | AC-13 |
| `StoreControllerTest.sizeHundredIsAccepted` | `@WebMvcTest(StoreController.class)`, `@Import(SecurityConfig.class)`, `@MockitoBean StoreService` | AC-14 |
| `StoreControllerTest.sizeAboveHundredIs400` | same | AC-15 |
| `StoreControllerTest.invalidPagingIs400` (parameterized: `size=0`, `page=-1`, `page=abc`) | same | AC-16 (`errors[0].field` names the parameter) |
| `StoreControllerTest.sortParameterIs400` | same | AC-18 (also `sort=` empty) |

**Changes**
- `pom.xml`: MapStruct (see Files).
- `CentralMapperConfig`: `@MapperConfig(componentModel = MappingConstants.ComponentModel.SPRING,
  injectionStrategy = InjectionStrategy.CONSTRUCTOR, unmappedTargetPolicy = ReportingPolicy.ERROR)`.
- `PageInfo`: record `(int number, int size, long totalElements, int totalPages)`.
- `ApiResponse<T>`: record `(T data, @JsonInclude(NON_NULL) PageInfo page)`, with static factories
  `of(T data)` and `<E> ApiResponse<List<E>> ofPage(Page<E> page)`. Callers use the factories, because a
  `new …Response(` in a controller or service breaks the API rule.
- `StoreResponse`: record `(UUID id, String name, String code, String addressLine1, String addressLine2,
  String city, String state, String pincode, String phone)`.
- `StoreMapper`: `@Mapper(config = CentralMapperConfig.class)`, `StoreResponse toResponse(Store store)`.
- `StoreService`: `@Service @RequiredArgsConstructor @Slf4j`. It has a private constant
  `ORDER = Sort.by("name", "code")` and the public method
  `@Transactional(readOnly = true) Page<StoreResponse> listStores(String pincode, int page, int size)`. Its
  Javadoc reads: "Lists active stores in name order, one page at a time; when a pincode is given, only stores
  that deliver to it." In B3, a non-null `pincode` is not handled yet (B4 adds it). For now the method calls
  `storeRepository.findByActiveTrue(PageRequest.of(page, size, ORDER)).map(storeMapper::toResponse)`.
  Log at `debug`: `page`, `size` and the result count only.
- `StoreController`: `@RestController @RequestMapping(ApiPaths.V1 + "/stores") @RequiredArgsConstructor @Slf4j`, and
  **no class-level `@Validated`**, so Spring MVC's built-in method validation is used (see Alternatives).
  `@GetMapping public ApiResponse<List<StoreResponse>> listStores(`
  `@RequestParam(defaultValue = "0") @Min(0) int page,`
  `@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,`
  `@RequestParam(required = false) @Null(message = "sorting is not supported") @SafeText String sort)`.
  It returns `ApiResponse.ofPage(storeService.listStores(null, page, size))`. `@SafeText` on `sort` satisfies
  the rule script; `@Null` rejects any value, including an empty one.

**Done when**
- [x] Tests above written and passing
- [x] `bash scripts/check-api-rules.sh` ends with `OK`
- [x] `./mvnw verify` green

---

### B4 Pincode delivery filter
**Goal:** `GET /api/v1/stores?pincode=NNNNNN` returns only active stores with an active delivery zone for
that pincode, and rejects a malformed pincode.
**Covers:** AC-7, AC-8, AC-9, AC-10, AC-11, AC-17, AC-21
**Depends on:** B3

**Tests**
| Test | Type | Proves |
|------|------|--------|
| `StoreRepositoryTest.findActiveDeliveringToUsesActiveZonesOnly` | `@DataJpaTest` + Testcontainers | `121007` → `[sector-15]`; `121004` → `[]`; each store appears once |
| `StoreRepositoryTest.pincodeFilterUsesZonePincodeIndex` | same | with `enable_seqscan = off`, `EXPLAIN` of the zone `EXISTS` subquery mentions `idx_store_delivery_zones_pincode` |
| `ListStoresIntegrationTest.pincodeReturnsStoresThatDeliverThere` | `@SpringBootTest` (as B3) | AC-7 |
| `ListStoresIntegrationTest.storeLocatedInPincodeButNotDeliveringIsExcluded` | same | AC-8 (`121001` → only `nit-1`) |
| `ListStoresIntegrationTest.inactiveZoneIsExcluded` | same | AC-9 |
| `ListStoresIntegrationTest.unknownPincodeIsEmpty` | same | AC-10 |
| `ListStoresIntegrationTest.inactiveStoreWithActiveZoneIsExcluded` | same | AC-11 (JDBC insert: inactive store plus an active zone for `121007`) |
| `StoreControllerTest.malformedPincodeIs400` (parameterized: `12345`, `1234567`, `12345a`, `<script>`) | `@WebMvcTest` (as B3) | AC-17 (`errors[0].field == "pincode"`; the body does not contain `<script>`) |
| CI rule scripts | shell | AC-21 |

**Changes**
- `StoreRepository`: add
  `@Query(value = "SELECT s.* FROM stores s WHERE s.is_active AND EXISTS (SELECT 1 FROM store_delivery_zones z WHERE z.store_id = s.id AND z.pincode = :pincode AND z.is_active) ORDER BY s.name, s.code",
  countQuery = "SELECT count(*) FROM stores s WHERE s.is_active AND EXISTS (SELECT 1 FROM store_delivery_zones z WHERE z.store_id = s.id AND z.pincode = :pincode AND z.is_active)",
  nativeQuery = true) Page<Store> findActiveDeliveringTo(@Param("pincode") String pincode, Pageable pageable);`.
  The order is in the SQL, so the caller passes an **unsorted** `PageRequest`.
- `StoreService.listStores`: when `pincode == null`, keep the B3 path. Otherwise call
  `findActiveDeliveringTo(pincode, PageRequest.of(page, size))`. Log `pincode`, `page`, `size` and the count.
- `StoreController`: add the parameter `@RequestParam(required = false) @Pattern(regexp = "^[0-9]{6}$",
  message = "must be exactly 6 digits") String pincode` and pass it to the service. The message must never
  include the rejected value.

**Done when**
- [x] Tests above written and passing
- [x] `bash scripts/check-api-rules.sh` and `bash scripts/check-schema-rules.sh` end with `OK` (AC-21)
- [x] `./mvnw verify` green
- [ ] App run: `GET /api/v1/stores`, `?pincode=121001`, `?size=101` and `POST /api/v1/stores`, with status and
      body shown (verifier)

## Risks
- **What it could break.**
  - **All existing routes become default-deny.** There are no other endpoints today, so only
    `BakebyapiApplicationTests` is affected, and it doesn't call HTTP.
  - **The context load test now needs the new entity, MapStruct and security beans to wire up.** It
    already runs in `verify`, so a wiring fault shows in every block.
  - **V007 is additive.** It is a plain index on 11 rows and no existing migration changes.
- **Riskiest step: B2, security and error wiring.** Spring Security answers before the controller advice
  runs, so a wrong entry point gives Spring's default HTML or empty 401, or Boot's `/error` JSON, instead of
  `ErrorDetails`. Two things reduce this: `SecurityConfigTest` asserts the exact JSON body for 401, and B3's
  slice tests import the real `SecurityConfig`, so every web test exercises it.
- **Second risk: native paging query in B4.** Spring Data could append its own `ORDER BY` from a sorted
  `Pageable`, or produce a wrong count. Two things reduce this: the order lives in the SQL, the service
  passes an unsorted `PageRequest`, and there is an explicit `countQuery`. AC-10 and AC-12 assert the
  totals.
- **Column mapping.** `addressLine1` would default to `address_line1`, and `ddl-auto: validate` would fail
  at startup. Every `Store` field has an explicit `@Column(name = …)`, and `storeEntityMapsSeedRow` catches it.
- **Sort order depends on collation.** AC-3 and AC-12 assume `"Bakeby Sector 86" < "Bakeby Sector 9"`. That
  holds for both `C` and `en_US` collations, and tests run on `postgres:18`, the same image as `compose.yaml`.
- **Generated password log.** With no `UserDetailsService`, Boot still logs a generated user password. Nothing
  accepts it, because HTTP Basic and the form login are off. This is accepted for MVP and goes away when JWT
  login (customer module) adds its own user details.
- **Spotless.** `CLAUDE.md` expects Spotless in `verify`, and it arrives with `chore/add-spotless`. If that
  isn't on `main` when the build branch is cut, `spotless:apply` isn't available. Pre-flight checks that
  `main` has it.

## Alternatives not taken
- **Class-level `@Validated` on the controller (as spec §5 words it)** was not chosen. Spring Framework 7
  validates `@RequestParam` constraints natively (`HandlerMethodValidationException`) only when the class has no
  `@Validated`. The behaviour the spec requires (400 `VALIDATION_FAILED`, `errors[]` per parameter) is
  identical. `GlobalExceptionHandler` also handles `ConstraintViolationException`, so either style yields
  the same body.
- **One query with `(:pincode IS NULL OR EXISTS …)`** was not chosen. PostgreSQL can't infer the type of an
  untyped null parameter, and the planner can't use the zone index well with an OR. Two repository methods are
  clearer. The single public service method still keeps one capability (`listStores`), with an optional filter.
- **A `StoreDeliveryZone` entity plus JPQL** was not chosen. The spec keeps zones out of the API, and one
  native `EXISTS` query avoids mapping a table nothing else reads yet.
- **Spring's `Pageable` argument resolver in the controller** was not chosen. It accepts `sort` silently and
  uses its own size cap. Explicit `page` and `size` parameters make the validation rules visible and testable.
- **Ignoring `sort`** was not chosen. The spec decided on 400 (R-7).

## Proof
- **Tests per AC:** see the Coverage check below.
- **Build:** `./mvnw verify` green after every block, with Spotless check and all tests.
- **Rule scripts:** `bash scripts/check-api-rules.sh` and `bash scripts/check-schema-rules.sh` end with `OK`.
- **Verifier:** runs the app against `docker compose` Postgres and calls:
  - `GET /api/v1/stores`: 200, 11 stores, `page`
  - `GET /api/v1/stores?pincode=121001`: 200, only `nit-1`
  - `GET /api/v1/stores?size=101`: 400 `VALIDATION_FAILED`
  - `POST /api/v1/stores`: 401 `UNAUTHENTICATED`

  It shows each status and body against spec §3.

## Coverage check
| Spec AC | Block |
|---------|-------|
| AC-1 | B3 |
| AC-2 | B3 |
| AC-3 | B3 |
| AC-4 | B3 |
| AC-5 | B3 |
| AC-6 | B3 |
| AC-7 | B4 |
| AC-8 | B4 |
| AC-9 | B4 |
| AC-10 | B4 |
| AC-11 | B4 |
| AC-12 | B3 |
| AC-13 | B3 |
| AC-14 | B3 |
| AC-15 | B3 |
| AC-16 | B3 |
| AC-17 | B4 |
| AC-18 | B3 |
| AC-19 | B2 |
| AC-20 | B1 |
| AC-21 | B4 |

## Assumptions
- `chore/add-spotless` and the `feature/001-list-stores` commits (tooling and docs) are merged to `main` on
  the remote before `/build-feature 001` runs. `origin/main` doesn't exist yet.
- Spring Boot 4.2 test slices come from their own modules, already in `pom.xml`: `@WebMvcTest` and
  `@AutoConfigureMockMvc` from `spring-boot-webmvc-test`, `@DataJpaTest` from `spring-boot-data-jpa-test`.
  `@MockitoBean` comes from `spring-test`.
- B3 has 9 files, above the "about 8" guide. It is kept whole because splitting the mapper or response
  wrapper from the controller would leave a block with no testable behaviour.
- Exact item order for AC-12 by name: Ballabgarh, Greenfield Colony, NIT, Old Faridabad, Sector 15 |
  **Sector 16, Sector 21C, Sector 28, Sector 37, Sector 86** | Sector 9.
