# Plan: 008 Browse and search products (from intent.md 2026-12-08)

- **Status:** Approved
- **Spec:** [spec.md](./spec.md) · **Intent:** [intent.md](./intent.md)
- **Branch:** `feat/008-products-api` (already cut from `origin/main`, which includes PR #8)

Spec change agreed with this plan (rtyagi412, 2026-12-08): section 3, the `sort` rule now names `@SinglePattern`
(one value only) instead of `@Pattern`. Behaviour and acceptance criteria are unchanged.

Context: customers cannot see, search or filter products. This adds public `GET /api/v1/products` (filter, search,
sort, page) and `GET /api/v1/products/{productId}` (variants and allergens). Tables and seed data exist (V010 to
V017). Reuses `BaseEntity`, `BaseRepository`, `CentralMapperConfig`, `ApiResponse.of` / `ofPage`, `SafeText`,
`ResourceNotFoundException` and the validation and type-mismatch handlers in `GlobalExceptionHandler`. One index
migration, no new dependency, no new `ErrorCode`.

Paths: `…` = `src/main/java/com/techspree/bakebyapi`, `…test` = `src/test/java/com/techspree/bakebyapi`.

## Files that change
**Database**
- `src/main/resources/db/migration/V021__add_products_name_index.sql` (new)

**catalog**
- `…/catalog/entity/{Product,ProductVariant,Allergen,ProductAllergen}.java` (new)
- `…/catalog/repository/ProductSummary.java` (new)
- `…/catalog/repository/ProductRepository.java` (new)
- `…/catalog/repository/ProductVariantRepository.java` (new)
- `…/catalog/repository/AllergenRepository.java` (new)
- `…/catalog/dto/{ProductSort,ProductQuery,ProductResponse,ProductCategoryResponse}.java` (new)
- `…/catalog/dto/{ProductDetailResponse,ProductVariantResponse,AllergenResponse}.java` (new)
- `…/catalog/mapper/ProductMapper.java` (new)
- `…/catalog/service/ProductService.java` (new)
- `…/catalog/controller/ProductController.java` (new)

**common**
- `…/common/validation/SinglePattern.java`, `SinglePatternValidator.java` (new)
- `…/common/config/SecurityConfig.java` (changed)

**Tests**
- `…test/catalog/repository/ProductRepositoryTest.java` (new)
- `…test/common/validation/SinglePatternValidatorTest.java` (new)
- `…test/catalog/BrowseProductsIntegrationTest.java` (new)
- `…test/catalog/controller/ProductControllerTest.java` (new)
- `…test/common/config/SecurityConfigTest.java` (changed: add tests only)

**Docs**
- `docs/features/008-products-api/{intent,spec,plan}.md` (new)

## Order of work
| # | Block | Covers | Depends on | Status |
|---|-------|--------|------------|--------|
| B1 | Product index, entities and listing queries | AC-27 | - | done |
| B2 | Single-value pattern constraint | groundwork for AC-15 | - | todo |
| B3 | List, filter, search, sort and page products | AC-2 to AC-17, AC-21, AC-25 | B1, B2 | todo |
| B4 | Get one product, end to end | AC-1, AC-18 to AC-20, AC-22 to AC-24, AC-26 | B3 | todo |

---

### B1 Product index, entities and listing queries
**Goal:** the app maps the product tables and can query visible products with their category and from-price; nothing is exposed yet.
**Covers:** AC-27 (R-14)
**Depends on:** none

**Tests** (`ProductRepositoryTest`: `@DataJpaTest`, `@AutoConfigureTestDatabase(replace = NONE)`, `@Import(TestcontainersConfiguration.class)`, extra rows via `JdbcTemplate`, pattern of `CategoryRepositoryTest`)
| Test | Proves |
|------|--------|
| `migrationCreatesPartialNameIndex` | AC-27: `indexdef` is `CREATE INDEX idx_products_name ON public.products USING btree (name, id) WHERE is_active` |
| `activeNameOrderCanUseTheIndex` | AC-27: after `SET LOCAL enable_seqscan = off`, `EXPLAIN SELECT * FROM products WHERE is_active ORDER BY name, id` names the index |
| `productEntitiesMapSeedRows` | AC-27: `ddl-auto` is `validate`; one row of each new entity maps (read with `TestEntityManager` or `EntityManager.find`) |
| `findsVisibleSummariesWithNoFilters` | supports AC-2: all nulls and pattern `%` give 10 rows, `fromPrice` and category filled |
| `filtersByCategoryVegetarianAndPattern` | supports AC-4 to AC-9, including patterns with escaped `%`, `_`, `\` |
| `ordersByNameAndPriceBothWays` | supports AC-2, AC-10 to AC-12 |
| `hidesInactiveAndVariantlessProducts` | supports AC-21: rows and total count |
| `filtersByCategoryInEveryOrder` | supports AC-4: category filter in all four queries and the count |
| `matchesEscapedWildcardsLiterally` | supports AC-8 |
| `ordersEqualPricesByName`, `ordersEqualNamesById` | supports AC-2, AC-12: tie-breaks |
| `fromPriceIgnoresInactiveVariants` | supports AC-18 |

**Changes**
- `V021__add_products_name_index.sql`: `CREATE INDEX idx_products_name ON products (name, id) WHERE is_active;`
- Entities, each `extends BaseEntity`, `@Entity`, `@Table`, `@Getter`, `@NoArgsConstructor(access = PROTECTED)`, no setters, relations `@ManyToOne(fetch = LAZY, optional = false)` with `@JoinColumn(nullable = false)`:
  - `Product` (`products`): `Category category` (`category_id`), `name` (150, not null), `slug` (180, not null), `description` (1000), `imageUrl` (`image_url`, 500), `boolean vegetarian` (`is_vegetarian`), `boolean active` (`is_active`).
  - `ProductVariant` (`product_variants`): `Product product`, `name` (100), `sku` (50), `BigDecimal price` (precision 10, scale 2), `boolean active`; all not null.
  - `Allergen` (`allergens`): `name` (100, not null), `description` (500).
  - `ProductAllergen` (`product_allergens`): `Product product`, `Allergen allergen`.
- `ProductSummary` (in `repository`, a query projection, not a DTO): `record(UUID id, String name, String slug, String description, String imageUrl, boolean vegetarian, UUID categoryId, String categoryName, String categorySlug, BigDecimal fromPrice)`.
- `ProductRepository extends BaseRepository<Product>`: four methods with the same signature `Page<ProductSummary> m(UUID categoryId, Boolean vegetarian, String pattern, Pageable pageable)` (`@Param` on each): `findVisibleByNameAsc`, `findVisibleByNameDesc`, `findVisibleByPriceAsc`, `findVisibleByPriceDesc`. JPQL built from compile-time constants only; the caller passes an unsorted `Pageable` (as `StoreRepository.findActiveDeliveringTo`).
  - Select: `select new ...ProductSummary(p.id, p.name, p.slug, p.description, p.imageUrl, p.vegetarian, c.id, c.name, c.slug, min(v.price)) from ProductVariant v join v.product p join p.category c where v.active = true and p.active = true and c.active = true`
  - Filters (shared constant): `and (cast(:categoryId as string) is null or c.id = :categoryId) and (cast(:vegetarian as Boolean) is null or p.vegetarian = :vegetarian) and lower(p.name) like lower(:pattern) escape '\'` (written `'\\'` in Java).
  - `group by p.id, p.name, p.slug, p.description, p.imageUrl, p.vegetarian, c.id, c.name, c.slug`
  - `order by`: `p.name, p.id` · `p.name desc, p.id` · `min(v.price), p.name, p.id` · `min(v.price) desc, p.name, p.id`
  - Count query: `select count(p) from Product p join p.category c where p.active = true and c.active = true and exists (select v.id from ProductVariant v where v.product = p and v.active = true)` plus the same filters.
  - `pattern` is never null (`%` means no search), which avoids PostgreSQL typing a null string as `bytea`.
  - Built: the category null check casts `as string`, not `as UUID` (Hibernate rejects `UUID` as a cast target).

**Done when**
- [x] Tests above written and passing; no existing test edited
- [x] `bash scripts/check-api-rules.sh` and `bash scripts/check-schema-rules.sh` end with `OK`
- [x] `./mvnw verify` green

---

### B2 Single-value pattern constraint
**Goal:** a request parameter can be required to be sent once and match a pattern.
**Covers:** groundwork for AC-15 (proven end to end in B3)
**Depends on:** none

Why: Spring joins repeated parameters with a comma, so `sort=name&sort=asc` would pass a `@Pattern` as `name,asc`.

**Tests**
| Test | Type | Proves |
|------|------|--------|
| `SinglePatternValidatorTest.acceptsOneMatchingString` and `acceptsNull` | unit | allowed input |
| `SinglePatternValidatorTest.rejectsNonMatchingString` and `rejectsStringArray` | unit | `name`, `NAME,ASC` and `{"name","asc"}` are invalid |

**Changes**
- `SinglePattern`: constraint annotation like `SafeText` (`@Target({FIELD, PARAMETER})`), attributes `String regexp()`, `message`, `groups`, `payload`.
- `SinglePatternValidator implements ConstraintValidator<SinglePattern, Object>`: `null` valid; otherwise valid only if the value is a `String` that fully matches `regexp` (compiled in `initialize`).

**Done when**
- [ ] Tests above written and passing
- [ ] `bash scripts/check-api-rules.sh` ends with `OK`; `./mvnw verify` green

---

### B3 List, filter, search, sort and page products
**Goal:** anyone can browse visible products with filters, name search, four sort orders and paging; bad input gives 400.
**Covers:** AC-2 to AC-17, AC-21, AC-25 (R-2 to R-8, R-11)
**Depends on:** B1, B2

**Tests**
`BrowseProductsIntegrationTest`: `@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")`, `@AutoConfigureMockMvc`, `@Import(TestcontainersConfiguration.class)`, `@Transactional`, `MockMvcTester`, ids and row changes via `JdbcTemplate` (pattern of `BrowseCategoriesIntegrationTest`).

| Test | Proves |
|------|--------|
| `listsSeededProductsByNameWithPageInfo` | AC-2 |
| `listItemHasExactlyTheSpecKeys` | AC-3 |
| `filtersByCategory` | AC-4 |
| `filtersByVegetarian` | AC-5 |
| `searchIsCaseInsensitiveAndStripped` | AC-6 |
| `searchIgnoresDescription` | AC-7: set a unique word in one description |
| `wildcardsMatchLiterallyAndBlankSearchIsIgnored` | AC-8 |
| `filtersCombine` | AC-9 |
| `sortsByNameDescending` | AC-10 |
| `sortsByFromPriceBothWays` | AC-11 |
| `samePriceSortsByName` | AC-12: give two products the same cheapest price |
| `pagesTheResults` | AC-13 |
| `badPageOrSizeIs400` (parameterized: size `0`, `101`, `abc`; page `-1`, `21474837`, `abc`) and `maximumSizeIsAccepted` | AC-14 |
| `badSortIs400` (parameterized: `sort=name`, `price`, `NAME,ASC`, `id,asc`, `name,up`, `sort=name,asc&sort=price,asc`, `sort=name&sort=asc`) | AC-15 |
| `badFilterInputIs400WithoutEcho` (`categoryId=abc`, `vegetarian=maybe`, `search=<script>`, 151 characters) and `longestSearchIsAccepted` | AC-16 |
| `noMatchGivesEmptyPage` | AC-17 |
| `hiddenProductsAreNotListedOrCounted` | AC-21: inactive product, inactive category, all variants inactive |
| `statementCountDoesNotGrowWithPageSize` | AC-25: `Statistics.getPrepareStatementCount()` for `size=1` equals that for `size=5` |

| Test | Type | Proves |
|------|------|--------|
| `ProductControllerTest.listProductsPassesQueryAndWrapsPage`, `listProductsUsesDefaults` | `@WebMvcTest(ProductController.class)`, `@Import(SecurityConfig.class)`, `@MockitoBean ProductService` | happy path; the `ProductQuery` built from parameters and defaults |
| `ProductControllerTest.badParameterIs400AndServiceNotCalled`, `listProductsUnexpectedFailureIs500` | same | error paths |
| `SecurityConfigTest.getProductsIsOnAllowList` | existing slice, add only | spec C-1 |

**Changes**
- `ProductSort` enum: `NAME_ASC("name,asc")`, `NAME_DESC`, `PRICE_ASC`, `PRICE_DESC`, with `static ProductSort fromValue(String value)`.
- `ProductQuery`: `record(UUID categoryId, Boolean vegetarian, @Size(max = 150) @SafeText String search, ProductSort sort, int page, int size)`.
- `ProductCategoryResponse`: `record(UUID id, String name, String slug)`.
- `ProductResponse`: `record(UUID id, String name, String slug, String description, String imageUrl, boolean vegetarian, ProductCategoryResponse category, BigDecimal fromPrice)`.
- `ProductMapper` (`CentralMapperConfig`): `toResponse(ProductSummary summary)` with `category` mapped from `summary` through `toCategory(ProductSummary summary)` (`id` <- `categoryId`, `name` <- `categoryName`, `slug` <- `categorySlug`).
- `ProductService.listProducts(ProductQuery query)`, `@Transactional(readOnly = true)`, returns `Page<ProductResponse>`; Javadoc from spec section 3. Builds the pattern (strip; blank or null gives `%`; otherwise escape `\` first, then `%` and `_`, and wrap in `%`), picks the repository method with a `switch` on `query.sort()`, passes `PageRequest.of(page, size)`, maps with `Page.map`. Debug-log page, size and count, never the search text.
- `ProductController` (`@RequestMapping(ApiPaths.V1 + "/products")`), `@GetMapping listProducts(...)` returning `ApiResponse.ofPage(...)`:
  - `@RequestParam(required = false) UUID categoryId`, `@RequestParam(required = false) Boolean vegetarian`
  - `@RequestParam(required = false) @Size(max = 150) @SafeText String search`
  - `@RequestParam(defaultValue = "0") @Min(0) @Max(21474836) int page`
  - `@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size`
  - `@RequestParam(name = "sort", defaultValue = "name,asc") @SinglePattern(regexp = "^(name|price),(asc|desc)$", message = "must be name,asc, name,desc, price,asc or price,desc") Object sort`. Typed `Object` on purpose so a repeated parameter arrives as `String[]`; say so in a comment. After validation: `ProductSort.fromValue((String) sort)`.
  - No class-level `@Validated`, as in `StoreController`.
- `SecurityConfig`: add `ApiPaths.V1 + "/products"` to the GET `permitAll()` matchers and the class Javadoc.

**Done when**
- [ ] Tests above written and passing
- [ ] Both rule scripts end with `OK`; `./mvnw verify` green

---

### B4 Get one product, end to end
**Goal:** anyone can open a visible product with its sizes, prices and allergens; hidden and unknown ids give the same 404.
**Covers:** AC-1, AC-18 to AC-20, AC-22 to AC-24, AC-26 (R-1, R-8 to R-12, R-14)
**Depends on:** B3

**Tests**
| Test | Type | Proves |
|------|------|--------|
| `BrowseProductsIntegrationTest.publicCallsReturnJson` | `@SpringBootTest` | AC-1 |
| `BrowseProductsIntegrationTest.inactiveVariantNeverCounts` | same | AC-18: list `fromPrice`, price-sort position, detail |
| `BrowseProductsIntegrationTest.getsProductWithVariantsAndAllergens` | same | AC-19, exact keys, no `sku` in the body |
| `BrowseProductsIntegrationTest.productWithoutAllergensHasEmptyList` | same | AC-20 |
| `BrowseProductsIntegrationTest.hiddenProductIs404LikeUnknown` (three hidden cases) | same | AC-22 |
| `BrowseProductsIntegrationTest.badProductIdIs400` (`abc`, `123`, `%3Cscript%3E` via `URI.create`) | same | AC-23 |
| `SecurityConfigTest.writeMethodsOnProductsWithoutTokenAre401`, `deeperPathUnderProductIs401`, `getProductRoutesAreOnAllowList` | existing slice, add only | AC-24, C-1 |
| `ProductControllerTest.getProductReturnsServiceResult`, `getProductNotFoundIsErrorDetails`, `getProductBadIdIs400` | `@WebMvcTest` | happy and error paths |
| all existing tests, unchanged | | AC-26 |

**Changes**
- `ProductRepository`: `Optional<ProductSummary> findVisibleById(@Param("productId") UUID productId)`: the B1 select with `and p.id = :productId` and the same `group by`.
- `ProductVariantRepository extends BaseRepository<ProductVariant>`: `List<ProductVariant> findByProductIdAndActiveTrueOrderByPriceAscNameAsc(UUID productId)`.
- `AllergenRepository extends BaseRepository<Allergen>`: `@Query("select a from ProductAllergen pa join pa.allergen a where pa.product.id = :productId order by a.name") List<Allergen> findByProductId(@Param("productId") UUID productId)`.
- `ProductVariantResponse`: `record(UUID id, String name, BigDecimal price)`. `AllergenResponse`: `record(UUID id, String name, String description)`.
- `ProductDetailResponse`: the eight `ProductResponse` components, then `List<ProductVariantResponse> variants`, `List<AllergenResponse> allergens`.
- `ProductMapper`: `toVariantResponses(List<ProductVariant>)`, `toAllergenResponses(List<Allergen>)`, `toDetailResponse(ProductSummary summary, List<ProductVariantResponse> variants, List<AllergenResponse> allergens)` with `category` from `summary`.
- `ProductService.getProduct(UUID productId)`, `@Transactional(readOnly = true)`; Javadoc from spec section 3. Empty `findVisibleById`: debug log and `throw new ResourceNotFoundException("Product", productId)`. Three queries in all.
- `ProductController`: `@GetMapping("/{productId}") getProduct(@PathVariable UUID productId)` returning `ApiResponse.of(...)`.
- `SecurityConfig`: add `ApiPaths.V1 + "/products/*"` and the Javadoc.

**Done when**
- [ ] Tests above written and passing
- [ ] Both rule scripts end with `OK`; `./mvnw verify` green; `./mvnw spotless:check` clean
- [ ] App run (verifier), status and body shown: list 200; `?search=choc&sort=price,desc` 200; `?sort=id` 400; get a product 200; random UUID 404; `/abc` 400; `DELETE` 401; `/api/v1/stores` and `/api/v1/categories` still 200

## Risks
- **Riskiest step: the JPQL queries (B1).** Grouping, `min`, optional filters with null parameters and the `\` escape can each fail only at run time. They are proven by repository tests before any endpoint exists. If `cast(... ) is null` is rejected by Hibernate or PostgreSQL, change only the query text and record it here.
- **Repeated `sort` (B2, B3).** The `Object` parameter relies on Spring passing repeated values as `String[]`. This is from knowledge of the framework, not tested yet; `badSortIs400` proves it. If it fails, stop and ask.
- **Allow-list (B3, B4).** Use exactly `/products` and `/products/*`, GET only, never `/**`: 009 and later features must not become public by accident. Covered by `SecurityConfigTest`.
- **What it could break:** among existing files only `SecurityConfig` (two matchers) and `SecurityConfigTest` (added tests). `V021` only adds an index on 10 rows.
- **Existing slices:** `SecurityConfigTest` and `GlobalExceptionHandlerTest` load no controllers, so the new service does not need mocking there.
- **Entity drift:** a wrong mapping fails `ddl-auto: validate` for the whole app; B1 catches it.
- **Migration number:** `V021` is next today; renumber if `main` takes it first. A local database that has applied it needs `docker compose down -v && docker compose up -d` on older branches.
- **Performance:** search and price sort scan and aggregate all visible products (spec C-2, C-3); accepted for a seeded catalog.

## Alternatives not taken
- **Load `Product` entities and compute from-price in Java:** price sorting must happen before paging, so the database does it. The flat projection also avoids N+1 and lazy loading.
- **Criteria API or `Specification`:** grouping with an aggregate order is harder to read than four fixed queries.
- **`Sort` / `JpaSort.unsafe` on one query:** fixed `order by` constants keep client input away from query text.
- **Native SQL:** JPQL covers it and stays checked against the entities.
- **`@Pattern` on a `String` sort:** accepts the split form; the product owner chose to reject it.
- **Reading raw values from `HttpServletRequest`:** needs a new exception path for a 400; a constraint uses the existing handler.
- **Binding `ProductQuery` as a model attribute:** binding errors would echo rejected values (spec section 5).
- **`getRequired(id, "Product")`:** it would return hidden products.

## Proof
- Tests per AC as listed; `./mvnw verify` green; `spotless:check` clean; both rule scripts end with `OK`.
- The verifier's run of both endpoints (happy and error paths) matches spec section 3.

## Coverage check
| Spec AC | Block |
|---------|-------|
| AC-1 | B4 |
| AC-2 to AC-17 | B3 |
| AC-18, AC-19, AC-20 | B4 |
| AC-21 | B3 |
| AC-22, AC-23, AC-24 | B4 |
| AC-25 | B3 |
| AC-26 | B4 |
| AC-27 | B1 |

## Assumptions
- Before `/build-feature 008`, the three 008 docs are committed on `feat/008-products-api` as `docs(008): intent, spec and plan`, or left as the only untracked files.
- Running the app needs `DB_PASSWORD` set in the environment (`application.yaml` has no default).
- Docker is running (Testcontainers).
- The stashes stay as they are; the 009 intent is still only in `stash@{0}`.
