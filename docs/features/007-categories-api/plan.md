# Plan: 007 Browse categories (from intent.md 2026-12-08)

- **Status:** Approved
- **Spec:** [spec.md](./spec.md) · **Intent:** [intent.md](./intent.md)
- **Branch:** `feat/007-categories-api` (cut from updated `origin/main`, which includes PR #7)

Context: customers cannot see Bakeby's categories. This adds public `GET /api/v1/categories` (all active, by `display_order` then `name`) and `GET /api/v1/categories/{categoryId}` (one active category, else 404). The `categories` table and its seed exist (V008, V009). Reuses `BaseEntity`, `BaseRepository`, `CentralMapperConfig`, `ApiResponse.of`, `ResourceNotFoundException` and the type-mismatch handler in `GlobalExceptionHandler`. One index migration, no new dependency, no new `ErrorCode`.

On approval, this plan is saved as `docs/features/007-categories-api/plan.md` with Status Approved. No code is written in this step.

Paths: `…` = `src/main/java/com/techspree/bakebyapi`, `…test` = `src/test/java/com/techspree/bakebyapi`.

## Files that change
**Database**
- `src/main/resources/db/migration/V020__add_categories_display_order_index.sql` (new)

**catalog**
- `…/catalog/entity/Category.java` (new)
- `…/catalog/repository/CategoryRepository.java` (new)
- `…/catalog/dto/CategoryResponse.java` (new)
- `…/catalog/mapper/CategoryMapper.java` (new)
- `…/catalog/service/CategoryService.java` (new)
- `…/catalog/controller/CategoryController.java` (new)

**common**
- `…/common/config/SecurityConfig.java` (changed)

**Tests**
- `…test/catalog/repository/CategoryRepositoryTest.java` (new)
- `…test/catalog/BrowseCategoriesIntegrationTest.java` (new)
- `…test/catalog/controller/CategoryControllerTest.java` (new)
- `…test/common/config/SecurityConfigTest.java` (changed: add tests only)

**Docs**
- `docs/features/007-categories-api/{intent,spec,plan}.md` (new)

## Order of work
| # | Block | Covers | Depends on | Status |
|---|-------|--------|------------|--------|
| B1 | Category index, entity and queries | AC-12 | - | done |
| B2 | List and get categories, end to end | AC-1 to AC-11, AC-13 | B1 | done |

---

### B1 Category index, entity and queries
**Goal:** the app maps `categories` and can find active categories in display order; nothing is exposed yet.
**Covers:** AC-12 (R-6)
**Depends on:** none

**Tests** (`@DataJpaTest` + `@AutoConfigureTestDatabase(replace = NONE)` + `@Import(TestcontainersConfiguration.class)`, pattern of `StoreRepositoryTest`)
| Test | Proves |
|------|--------|
| `CategoryRepositoryTest.migrationCreatesPartialDisplayOrderIndex` | AC-12: `pg_indexes` shows `idx_categories_display_order_name` on `(display_order, name) WHERE is_active` |
| `CategoryRepositoryTest.activeOrderCanUseTheIndex` | AC-12: after `SET LOCAL enable_seqscan = off`, `EXPLAIN SELECT * FROM categories WHERE is_active ORDER BY display_order, name` names the index |
| `CategoryRepositoryTest.categoryEntityMapsSeedRow` | AC-12: entity validates; `cakes` maps every column |
| `CategoryRepositoryTest.findsActiveInDisplayOrderThenName` | supports AC-2 to AC-4: JDBC rows with equal `display_order` and one inactive row |
| `CategoryRepositoryTest.findByIdAndActiveTrueIsEmptyForInactiveOrUnknown` | supports AC-8, AC-9 |
| `CategoryRepositoryTest.findsNothingWhenNoCategoryIsActive` | supports AC-5 (added during the build) |
| `CategoryRepositoryTest.mapsAbsentDescriptionAndImageAsNull` | supports AC-7 (added during the build) |

**Changes**
- `V020__add_categories_display_order_index.sql`: `CREATE INDEX idx_categories_display_order_name ON categories (display_order, name) WHERE is_active;`
- `Category extends BaseEntity`, `@Entity`, `@Table(name = "categories")`, `@Getter`, `@NoArgsConstructor(access = PROTECTED)`, no setters:
  `String name` (length 100, not null), `String slug` (120, not null), `String description` (500), `String imageUrl` (`image_url`, 500), `int displayOrder` (`display_order`, not null), `boolean active` (`is_active`, not null).
- `CategoryRepository extends BaseRepository<Category>`:
  `List<Category> findByActiveTrueOrderByDisplayOrderAscNameAsc();`
  `Optional<Category> findByIdAndActiveTrue(UUID id);`

**Done when**
- [x] Tests above written and passing; no existing test edited
- [x] `bash scripts/check-api-rules.sh` and `bash scripts/check-schema-rules.sh` end with `OK`
- [x] `./mvnw verify` green

---

### B2 List and get categories, end to end
**Goal:** anyone can list active categories and open one; unknown and inactive ids give the same 404, a bad id gives 400, other methods and deeper paths give 401.
**Covers:** AC-1 to AC-11 (R-1 to R-5), AC-13 (R-7)
**Depends on:** B1

**Tests**
`BrowseCategoriesIntegrationTest`: `@SpringBootTest`, `@AutoConfigureMockMvc`, `@Import(TestcontainersConfiguration.class)`, `@Transactional`, `MockMvcTester`, ids and extra rows via `JdbcTemplate` (pattern of `GetStoreDeliveryZoneIntegrationTest`).

| Test | Proves |
|------|--------|
| `publicCallsReturnJson` | AC-1: list and get of `cakes`, no `Authorization`, 200 JSON |
| `listsSeededCategoriesInDisplayOrderWithoutPaging` | AC-2: Cakes, Pastries, Breads, Cookies, Desserts; no `$.page` |
| `sameDisplayOrderSortsByName` | AC-3 |
| `inactiveCategoryIsNotListed` | AC-4 |
| `noActiveCategoryGivesEmptyList` | AC-5: all rows updated to inactive, `data` is `[]` |
| `getsCategoryById` | AC-6: `cakes` values, `imageUrl` "1" |
| `categoryHasExactlyTheSpecKeys` | AC-7: exactly `id`, `name`, `slug`, `description`, `imageUrl` in list and get; inserted row with null description and image keeps both keys as `null` |
| `unknownCategoryIs404` | AC-8: `NOT_FOUND`, "Category not found" |
| `inactiveCategoryIs404LikeUnknown` | AC-9: body equals the unknown-id body |
| `badCategoryIdIs400` (parameterized `abc`, `123`, `%3Cscript%3E`, built with `URI.create`) | AC-11: `errors[0].field` "categoryId", value not echoed |

| Test | Type | Proves |
|------|------|--------|
| `CategoryControllerTest.listCategoriesReturnsServiceResult`, `getCategoryReturnsServiceResult` | `@WebMvcTest(CategoryController.class)`, `@Import(SecurityConfig.class)`, `@MockitoBean CategoryService` | happy paths |
| `CategoryControllerTest.getCategoryNotFoundIsErrorDetails`, `getCategoryBadIdIs400` | same | error paths; service not called for a bad id |
| `SecurityConfigTest.writeMethodsOnCategoriesWithoutTokenAre401` (POST, PUT, DELETE on both paths) | existing slice, add only | AC-10 |
| `SecurityConfigTest.deeperPathUnderCategoryIs401` | same | AC-10 |
| `SecurityConfigTest.getCategoryRoutesAreOnAllowList` | same | C-1: not 401/403 |
| `BrowseCategoriesIntegrationTest.pagingAndSortParamsAreIgnored` | `@SpringBootTest` | AC-2, spec section 3 (added during the build) |
| `CategoryControllerTest.listCategoriesUnexpectedFailureIs500` | `@WebMvcTest` | spec section 3, 500 (added during the build) |
| all existing tests, unchanged | | AC-13 |

**Changes**
- `CategoryResponse`: `record(UUID id, String name, String slug, String description, String imageUrl)`.
- `CategoryMapper`, `@Mapper(config = CentralMapperConfig.class)`: `CategoryResponse toResponse(Category category)` and `List<CategoryResponse> toResponses(List<Category> categories)`.
- `CategoryService` (`@Slf4j`, `@Service`, `@RequiredArgsConstructor`, both methods `@Transactional(readOnly = true)`):
  - `List<CategoryResponse> listCategories()`. Javadoc: "Lists the categories of baked goods customers can browse, in display order." Debug-log the count.
  - `CategoryResponse getCategory(UUID categoryId)`. Javadoc: "Gets an active category's name, slug, description and image." and `@throws ResourceNotFoundException if no active category has this id`. Empty result: debug log, `throw new ResourceNotFoundException("Category", categoryId)`.
- `CategoryController` (`@Slf4j`, `@RestController`, `@RequiredArgsConstructor`, `@RequestMapping(ApiPaths.V1 + "/categories")`):
  `@GetMapping listCategories()` and `@GetMapping("/{categoryId}") getCategory(@PathVariable UUID categoryId)`, each returning `ApiResponse.of(...)`.
- `SecurityConfig`: add `ApiPaths.V1 + "/categories"` and `ApiPaths.V1 + "/categories/*"` to the GET `permitAll()` matchers; list both in the class Javadoc.

**Done when**
- [x] Tests above written and passing
- [x] `bash scripts/check-api-rules.sh` and `bash scripts/check-schema-rules.sh` end with `OK`
- [x] `./mvnw verify` green and `./mvnw spotless:check` clean
- [ ] App run (verifier): list gives 200 with 5 categories; get `cakes` 200; random UUID 404; `/abc` 400; `DELETE` 401; `GET /api/v1/stores` still 200. Status and body shown for each.

## Risks
- **What it could break:** only `SecurityConfig` changes among existing files, by two matchers. No existing endpoint, table or row changes. `V020` adds an index to a 5-row table.
- **Riskiest step: the allow-list (B2).** A loose `/categories/**` would expose future sub-resources. Use exactly `/categories` and `/categories/*`, GET only; `SecurityConfigTest` covers write methods and a deeper path.
- **Migration number:** `V020` is next today. If another branch adds `V020` first, renumber before merging.
- **Local database:** a local database applies `V020` on the next start. Switching back to a branch without it makes Flyway report a missing migration; reset with `docker compose down -v && docker compose up -d`.
- **Entity drift:** a wrong column mapping fails `ddl-auto: validate`; B1 catches it before any endpoint exists.
- **Index test:** the planner ignores the index on 5 rows, so the `EXPLAIN` test turns sequential scans off.

## Alternatives not taken
- **`getRequired(id, "Category")`:** it would return inactive categories.
- **Paged list:** the intent asks for the whole list (spec C-2).
- **No index:** the product owner chose to follow the data standard (spec C-4).
- **One block:** B1 proves the migration and mapping on their own, as in 004.
- **Native or `@Query` queries:** derived methods are enough.

## Proof
- Tests per AC as listed; `./mvnw verify` green; `spotless:check` clean; both rule scripts end with `OK`.
- The verifier's run of both endpoints (happy and error paths) matches spec section 3.

## Coverage check
| Spec AC | Block |
|---------|-------|
| AC-1 to AC-11 | B2 |
| AC-12 | B1 |
| AC-13 | B2 |

## Assumptions
- Before `/build-feature 007`, the working tree must be clean apart from the 007 docs: the uncommitted `application.yaml` change (spec C-5) and the untracked 008 and 009 docs need to be stashed or committed elsewhere. The engineer decides; the build does not commit them.
- Running the app needs `DB_PASSWORD` set in the environment if the `application.yaml` default is stashed.
- Docker is running (Testcontainers).
