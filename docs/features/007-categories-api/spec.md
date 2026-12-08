# 007 Browse categories: Spec

- **Status:** Approved
- **Date:** 2026-12-08
- **Intent:** [intent.md](./intent.md)

## 1. Flagged concerns
| ID | Severity | Concern | Affects | Decider |
|----|----------|---------|---------|---------|
| C-1 | medium | **Two new public routes.** `GET /api/v1/categories` and `GET /api/v1/categories/*` join the single public allow-list in `SecurityConfig`. auth-security says a new public route is a spec decision and a review item. The intent requires no login. Both matchers are GET only; `*` matches one segment. Other methods and deeper paths stay default deny (401). | 3, 5, AC-1, AC-10 | rtyagi412 (policy owner of auth-security) |
| C-2 | medium | **Policy conflict: unpaged list.** data-schema (Queries) says list endpoints page with `Pageable` and return paging info. The intent says the category list is returned whole. **Provisional choice:** follow the intent. Categories are a small seeded set (5 rows) with no write API, so the response is bounded. Revisit if categories ever become writable. | 3, AC-2 | rtyagi412 (policy owner of data-schema) |
| C-3 | medium | **Placeholder images.** V009 seeds `image_url` as `1` to `5`, not URLs. The API returns the stored value unchanged, so clients cannot load images from it. Fixing it means a new seed migration and real image hosting, neither of which is in the intent. **Provisional choice:** return as stored. | 3, 4 | rtyagi412 |
| C-4 | low | **Index on a tiny table.** data-schema (Indexes) asks for an index on every column a list filters or sorts by. With 5 rows the planner will not use it. **Decided:** add it in `V020` (rtyagi412, 2026-12-08). | 4, AC-12 | rtyagi412 (decided) |
| C-5 | low | **Uncommitted change in the checkout.** `src/main/resources/application.yaml` now defaults `DB_PASSWORD` to `bakeby`. auth-security (Secrets) says nothing sensitive in `application.yml` defaults. It is not part of this feature. **Provisional choice:** leave it out of 007 commits. The checkout is also still on `feat/006-catalog-tables`; cut the 007 branch from the updated `main` (PR #7 is merged). | 2 | rtyagi412 |

## 2. Overview
Adds two public, read-only endpoints: `GET /api/v1/categories` lists all active categories in display order, and `GET /api/v1/categories/{categoryId}` returns one active category. An unknown or inactive category gives 404. No existing endpoint changes.

Components touched:
- **`catalog` module:** new `Category` entity, `CategoryRepository`, `CategoryResponse`, `CategoryMapper`, `CategoryService`, `CategoryController`.
- **`common` module:** `SecurityConfig`: two allow-list entries and the class Javadoc (C-1).
- **Database:** `categories` (V008, seeded by V009) is read; one new index migration, `V020`.

## 3. API contract
Both endpoints:
- **Auth:** none (public, GET only). (R-1, C-1)
- **Success:** `200`, `application/json`, wrapped in `ApiResponse`, no `page` key.
- **Category object** (`CategoryResponse`), all five keys always present:
  | Field | Type | Null |
  |-------|------|------|
  | `id` | string (UUID) | no |
  | `name` | string | no |
  | `slug` | string | no |
  | `description` | string | yes (`null` when absent) |
  | `imageUrl` | string | yes (`null` when absent) |

  No `displayOrder`, `isActive`, `createdAt` or `updatedAt`.

### `GET /api/v1/categories`
- **Purpose:** list the categories a customer can browse. (R-2, R-4)
- **Service capability:** `CategoryService.listCategories()`; the controller method has the same name. Javadoc: "Lists the categories of baked goods customers can browse, in display order."
- **Query params:** none. Any sent (including `page`, `size`, `sort`) are ignored.
- **Response 200:**
  ```json
  {
    "data": [
      {
        "id": "0193a1b2-0000-7000-8000-000000000001",
        "name": "Cakes",
        "slug": "cakes",
        "description": "Celebration and everyday cakes.",
        "imageUrl": "1"
      }
    ]
  }
  ```
  With no active category, `data` is `[]` (still 200).
- **Order:** `display_order` ascending, then `name` ascending.
- **Errors:**
  | Status | When | `code` |
  |--------|------|--------|
  | 500 | unexpected failure (fixed message) | `INTERNAL_ERROR` |

### `GET /api/v1/categories/{categoryId}`
- **Purpose:** show one category's details. (R-3, R-4, R-5)
- **Service capability:** `CategoryService.getCategory(UUID categoryId)`; the controller method has the same name. Javadoc: "Gets an active category's name, slug, description and image." plus `@throws ResourceNotFoundException if no active category has this id`.
- **Path params:**
  | Name | Type | Required | Default | Rules |
  |------|------|----------|---------|-------|
  | `categoryId` | UUID | yes | none | Bound as `java.util.UUID`; anything else gives 400 |
- **Response 200:** `data` is one category object, as above.
- **Errors** (body is `ErrorDetails`):
  | Status | When | `code` |
  |--------|------|--------|
  | 400 | `categoryId` is not a UUID. `errors[0]` is `{ "field": "categoryId", "message": "must be a valid UUID" }`; the value is not echoed. | `VALIDATION_FAILED` |
  | 404 | unknown or inactive category. Same body for both: `detail` "Category not found" | `NOT_FOUND` |
  | 500 | unexpected failure | `INTERNAL_ERROR` |

Without a token, any non-GET method on either path, and any deeper path such as `/categories/{categoryId}/x`, gets `401 UNAUTHENTICATED`.

## 4. Data model
No new tables or columns. Existing table (V008):

| Table | Column | Type | Null | Default | Constraint / index |
|-------|--------|------|------|---------|--------------------|
| categories | id | UUID | no | `uuidv7()` | `pk_categories` |
| categories | name | VARCHAR(100) | no | | `uq_categories_name` |
| categories | slug | VARCHAR(120) | no | | `uq_categories_slug` |
| categories | description | VARCHAR(500) | yes | | |
| categories | image_url | VARCHAR(500) | yes | | |
| categories | display_order | INTEGER | no | 0 | `ck_categories_display_order` >= 0 |
| categories | is_active | BOOLEAN | no | TRUE | |
| categories | created_at, updated_at | TIMESTAMPTZ | no | `now()` | |

- **Migrations:** `V020__add_categories_display_order_index.sql` (C-4):
  ```sql
  CREATE INDEX idx_categories_display_order_name ON categories (display_order, name) WHERE is_active;
  ```
- **Entity:** `Category extends BaseEntity`, fields `name`, `slug`, `description`, `imageUrl`, `int displayOrder`, `boolean active`, with lengths and nullability matching V008. `@Getter` and `@NoArgsConstructor(access = PROTECTED)` only. No relation to products in this feature.
- **Repository:** `CategoryRepository extends BaseRepository<Category>` with `List<Category> findByActiveTrueOrderByDisplayOrderAscNameAsc()` and `Optional<Category> findByIdAndActiveTrue(UUID id)` (the latter uses `pk_categories`).
- **Seed data:** none added (V009 seeds Cakes, Pastries, Breads, Cookies, Desserts, all active).
- **Existing data impact:** none; the index only.

## 5. Behaviour and business rules
- **Visibility (R-5):** only rows with `is_active = TRUE` are returned, enforced in the repository queries. `getRequired(id, ...)` is not used because it would return inactive rows.
- **Not found (R-5):** `getCategory` throws `ResourceNotFoundException("Category", categoryId)` when the query is empty. No new `ErrorCode` or handler.
- **Layers:** `CategoryController` -> `CategoryService` (`@Transactional(readOnly = true)`) -> `CategoryRepository`. `CategoryMapper` (`CentralMapperConfig`) maps entity to `CategoryResponse`. No `try/catch` in the controller or service.
- **Security (R-1, C-1):** add `ApiPaths.V1 + "/categories"` and `ApiPaths.V1 + "/categories/*"` to the GET `permitAll()` matchers.
- **Logging:** debug, the count for the list and `categoryId` for one category.
- No state transitions.

## 6. Edge cases and error handling
| Req | Situation | System behaviour | Response |
|-----|-----------|------------------|----------|
| R-2 | No active category | empty list | 200, `data: []` |
| R-2 | Two categories share a `display_order` | ordered by `name` | 200 |
| R-4 | `description` or `imageUrl` is null | key kept | 200, `null` |
| R-5 | Inactive category requested by id | not found | 404 "Category not found" |
| R-5 | Random UUID | not found | 404, identical body |
| R-3 | `categoryId` = `abc`, `123`, `<script>` | rejected | 400, value not echoed |
| R-1 | `POST`/`PUT`/`DELETE` without a token | default deny | 401 |
| — | database failure | generic handler | 500, no internals |

## 7. Policy and non-functional compliance
| Policy / requirement | Source | How the spec meets it |
|----------------------|--------|-----------------------|
| Default deny; one allow-list, GET only | auth-security: Routes | two GET entries (C-1) |
| Controller -> service -> repository; no entities out | api-endpoint: Flow | section 5 |
| Capability naming and Javadoc | api-endpoint: Service methods | `listCategories`, `getCategory` |
| `ApiPaths.V1`, plural paths, camelCase, `ApiResponse` | CLAUDE.md, api-endpoint | section 3 |
| Typed exceptions, `ErrorDetails` only from the global handler | api-endpoint: Errors | `ResourceNotFoundException` |
| Input rejected, not echoed | api-endpoint: Input | the only input is a typed `UUID` |
| No internal fields in responses | api-endpoint: Output | five-field record |
| MapStruct, no hand mapping | api-endpoint: Mapping | `CategoryMapper` |
| Named index, new migration, no edits to old ones | data-schema | `V020`, `idx_categories_display_order_name` |
| List paging | data-schema: Queries | deviation, see C-2 |
| No new dependency, no write API | CLAUDE.md | none added |
| Tests: Testcontainers, `@WebMvcTest` happy and error paths | CLAUDE.md | section 8 |

## 8. Acceptance criteria
Seed data from V009 is assumed unless a criterion changes rows.

- **AC-1** (R-1) Given no `Authorization` header, when `GET /api/v1/categories` and `GET /api/v1/categories/{id of cakes}` are called, then each returns 200 `application/json`.
- **AC-2** (R-2) Given the seeded categories, when listed, then `data` holds Cakes, Pastries, Breads, Cookies, Desserts in that order and the response has no `page` key.
- **AC-3** (R-2) Given two active categories with the same `display_order`, when listed, then they appear in `name` order.
- **AC-4** (R-5) Given a category with `is_active = FALSE`, when listed, then it is absent.
- **AC-5** (R-2) Given no active category, when listed, then the status is 200 and `data` is `[]`.
- **AC-6** (R-3) Given seeded `cakes`, when fetched by id, then `data` has `name` "Cakes", `slug` "cakes", `description` "Celebration and everyday cakes." and `imageUrl` "1".
- **AC-7** (R-4) Given either successful response, then each category object has exactly the keys `id`, `name`, `slug`, `description`, `imageUrl`, with `null` for an absent description or image.
- **AC-8** (R-5) Given a random UUID, when fetched, then the status is 404 with `code` `NOT_FOUND` and `detail` "Category not found".
- **AC-9** (R-5) Given an inactive category, when fetched by its id, then the response is identical to AC-8.
- **AC-10** (R-1) When `POST`, `PUT` or `DELETE` is sent to either path, or `GET` to `/api/v1/categories/{categoryId}/x`, without a token, then each gets 401 `UNAUTHENTICATED`.
- **AC-11** (R-3) When `categoryId` is `abc`, `123` or URL-encoded `<script>`, then the status is 400 `VALIDATION_FAILED` with `errors[0].field` "categoryId", and the value is not echoed.
- **AC-12** (R-6) Given an empty database, when migrations run, then `idx_categories_display_order_name` exists as a partial index on `(display_order, name) WHERE is_active`, the list query can use it (`EXPLAIN` with sequential scans off), and the `Category` entity passes `ddl-auto: validate`.
- **AC-13** (R-7) The existing store endpoints and all existing tests stay green and unchanged.

## 9. Traceability
| Req | Intent source | Spec section | Acceptance criteria |
|-----|---------------|--------------|---------------------|
| R-1 Public, no JWT, read-only, GET only, base `/api/v1` | Proposed outcome; Constraints | 3, 5, 7 | AC-1, AC-10 |
| R-2 List active categories, whole, in display order | Problem; Proposed outcome | 3, 4, 5 | AC-2, AC-3, AC-5 |
| R-3 Get one category by id | Proposed outcome | 3, 5 | AC-6, AC-11 |
| R-4 Each shows id, name, slug, description, image | Proposed outcome | 3 | AC-6, AC-7 |
| R-5 Inactive never listed; inactive or unknown id gives 404 | Proposed outcome | 3, 5, 6 | AC-4, AC-8, AC-9 |
| R-6 Follow API, security and data standards | Constraints | 4, 7 | AC-12 |
| R-7 Products are not part of this; separate PR | Proposed outcome; Constraints | 2, 10 | AC-13 |

## 10. Non-goals
- Products, variants, allergens or product counts per category (008, 009).
- Lookup by slug, search, filtering, paging or client-chosen sorting.
- Any write API or admin UI, new table or column, seed change or new dependency.
- Real image URLs or image hosting (C-3).
- Caching or rate limiting.

## 11. Open questions from the intent
| Question (from intent.md) | Status | Answer / owner |
|---------------------------|--------|----------------|
| None | n/a | The intent lists no open questions. |
