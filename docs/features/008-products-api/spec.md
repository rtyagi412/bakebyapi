# 008 Browse and search products: Spec

- **Status:** Approved
- **Date:** 2026-12-08
- **Intent:** [intent.md](./intent.md)

## 1. Flagged concerns
| ID | Severity | Concern | Affects | Decider |
|----|----------|---------|---------|---------|
| C-1 | medium | **Two new public routes.** `GET /api/v1/products` and `GET /api/v1/products/*` join the single public allow-list in `SecurityConfig`. auth-security says a new public route is a spec decision and a review item. The intent requires no login. Both matchers are GET only; `*` matches one segment. Other methods and deeper paths stay default deny (401). | 3, 5, AC-1, AC-24 | rtyagi412 (policy owner of auth-security) |
| C-2 | medium | **Public free-text search with no rate limit.** `search` is a partial match that no ordinary index can serve, so each call scans `products`. Input is capped at 150 characters, bound as a parameter and wildcard-escaped, and page size is capped at 100. Rate limiting is outside the MVP (auth-security). **Provisional choice:** accept for a seeded catalog; revisit if the catalog grows or becomes writable. | 3, 5 | rtyagi412 |
| C-3 | medium | **Policy conflict: indexes.** data-schema (Indexes) asks for an index on every column a list filters or sorts by. Here that includes the partial name search, `is_vegetarian` and the price sort (a computed minimum, which a plain index cannot serve). **Decided:** add only a partial index on product name for the default sort (rtyagi412, 2026-12-08). No `pg_trgm`. | 4, AC-27 | rtyagi412 (decided) |
| C-4 | low | **An empty allergen list does not mean allergen-free.** `allergens: []` means none is recorded. All 10 seeded products have at least one. Clients should not label an empty list "allergen-free". **Provisional choice:** return `[]`; no extra field. | 3, 6, AC-20 | rtyagi412 |
| C-5 | low | **Placeholder images.** V011 seeds `image_url` as `101` to `110`, not URLs. As in 007, the API returns the stored value unchanged, so clients cannot load images from it. | 3 | rtyagi412 |
| C-6 | low | **One capability for list and search.** api-endpoint (Service methods) gives `list` for filtered collections and `search` for free-text queries, and names `searchProducts` as an example. The intent puts both on one endpoint, and the controller calls one method with the same name. **Provisional choice:** `listProducts`, with `search` as one filter in `ProductQuery`. | 3, 5 | rtyagi412 (policy owner of api-endpoint) |
| C-7 | low | **Very large `page` values.** The row offset (`page` x `size`) must fit a 32-bit integer or the query can fail with a 500. This spec caps `page` at 21474836 and returns 400 above it. `GET /api/v1/stores` has no such cap; from reading the code it may be affected, which was not tested and is not changed here. | 3, AC-14 | rtyagi412 |

## 2. Overview
Adds two public, read-only endpoints: `GET /api/v1/products` lists visible products with filtering, name search, sorting and paging, and `GET /api/v1/products/{productId}` returns one visible product with its variants and allergens. A product is visible only if it is active, its category is active and it has at least one active variant. No existing endpoint changes.

Components touched:
- **`catalog` module:** new entities `Product`, `ProductVariant`, `Allergen`, `ProductAllergen`; their repositories as needed; `ProductQuery`, `ProductSort`, `ProductResponse`, `ProductDetailResponse`, `ProductCategoryResponse`, `ProductVariantResponse`, `AllergenResponse`; `ProductMapper`, `ProductService`, `ProductController`. The existing `Category` entity is referenced, not changed.
- **`common` module:** `SecurityConfig`: two allow-list entries and the class Javadoc (C-1).
- **Database:** `categories`, `products`, `product_variants`, `allergens`, `product_allergens` are read; one new index migration, `V021`.

## 3. API contract
Both endpoints:
- **Auth:** none (public, GET only). (R-1, C-1)
- **Success:** `200`, `application/json`, wrapped in `ApiResponse`.
- **Money:** `price` and `fromPrice` are JSON numbers in INR with two decimal places in the stored value (for example `550.00`). No currency field.
- **Never returned:** `sku`, active flags, `categoryId` as a top-level field, `createdAt`, `updatedAt`, availability. (R-10, R-13)

**Product object** (`ProductResponse`), all keys always present:
| Field | Type | Null |
|-------|------|------|
| `id` | string (UUID) | no |
| `name` | string | no |
| `slug` | string | no |
| `description` | string | yes |
| `imageUrl` | string | yes |
| `vegetarian` | boolean | no |
| `category` | object `{ "id": UUID, "name": string, "slug": string }` | no |
| `fromPrice` | number | no |

### `GET /api/v1/products`
- **Purpose:** browse, filter and search products. (R-2 to R-8)
- **Service capability:** `ProductService.listProducts(ProductQuery query)`, returning `Page<ProductResponse>`; the controller method has the same name. Javadoc: "Lists the products customers can buy, one page at a time, optionally filtered by category, vegetarian flag and part of the name, sorted by name or lowest price."
- **Query params:**
  | Name | Type | Required | Default | Rules |
  |------|------|----------|---------|-------|
  | `categoryId` | UUID | no | none | Exact match. Not a UUID: 400. Unknown or inactive category: empty list |
  | `vegetarian` | boolean | no | none | `true` returns only vegetarian, `false` only non-vegetarian. Standard Spring boolean values (`true/false`, `on/off`, `yes/no`, `1/0`); anything else: 400 |
  | `search` | string | no | none | `@Size(max = 150)` and `@SafeText` on the value as sent, then leading and trailing spaces are stripped. Blank means no search. Case-insensitive partial match on `products.name` only. `%`, `_` and `\` match literally |
  | `page` | int | no | 0 | zero-based, `@Min(0)`, `@Max(21474836)` (C-7) |
  | `size` | int | no | 20 | `@Min(1)`, `@Max(100)`; above 100 is rejected, not clamped |
  | `sort` | string | no | `name,asc` | `@SinglePattern` (one value only): exactly `name,asc`, `name,desc`, `price,asc` or `price,desc`, case-sensitive |

  An empty value (`sort=`, `page=`, `categoryId=`) counts as not sent. Unknown parameters are ignored. Filters combine with AND.
- **Order:**
  | `sort` | Order |
  |--------|-------|
  | `name,asc` | name ascending, id ascending |
  | `name,desc` | name descending, id ascending |
  | `price,asc` | fromPrice ascending, name ascending, id ascending |
  | `price,desc` | fromPrice descending, name ascending, id ascending |
- **Response 200:**
  ```json
  {
    "data": [
      {
        "id": "0193a1b2-0000-7000-8000-000000000101",
        "name": "Chocolate Truffle Cake",
        "slug": "chocolate-truffle-cake",
        "description": "Eggless chocolate sponge layered with truffle cream.",
        "imageUrl": "101",
        "vegetarian": true,
        "category": {
          "id": "0193a1b2-0000-7000-8000-000000000001",
          "name": "Cakes",
          "slug": "cakes"
        },
        "fromPrice": 550.00
      }
    ],
    "page": { "number": 0, "size": 20, "totalElements": 1, "totalPages": 1 }
  }
  ```
  With no match, or a page past the end, `data` is `[]` (still 200). `page` is always present.
- **Errors** (body is `ErrorDetails`; rejected values are not echoed):
  | Status | When | `code` |
  |--------|------|--------|
  | 400 | any parameter breaks its rule above; `errors[].field` is the parameter name | `VALIDATION_FAILED` |
  | 500 | unexpected failure (fixed message) | `INTERNAL_ERROR` |

### `GET /api/v1/products/{productId}`
- **Purpose:** show one product with sizes, prices and allergens. (R-9 to R-12)
- **Service capability:** `ProductService.getProduct(UUID productId)`; the controller method has the same name. Javadoc: "Gets a product's description, category, available sizes with prices, and recorded allergens." plus `@throws ResourceNotFoundException if no visible product has this id`.
- **Path params:**
  | Name | Type | Required | Default | Rules |
  |------|------|----------|---------|-------|
  | `productId` | UUID | yes | none | Bound as `java.util.UUID`; anything else gives 400 |
- **Response 200** (`ProductDetailResponse`): every field of the product object, plus:
  | Field | Type | Null | Rules |
  |-------|------|------|-------|
  | `variants` | array of `{ "id": UUID, "name": string, "price": number }` | no, at least one | active variants only; price ascending, then name ascending |
  | `allergens` | array of `{ "id": UUID, "name": string, "description": string or null }` | no, may be `[]` | name ascending |

  ```json
  {
    "data": {
      "id": "0193a1b2-0000-7000-8000-000000000109",
      "name": "Walnut Brownie",
      "slug": "walnut-brownie",
      "description": "Fudgy brownie with walnuts, made with eggs.",
      "imageUrl": "109",
      "vegetarian": false,
      "category": { "id": "0193a1b2-0000-7000-8000-000000000005", "name": "Desserts", "slug": "desserts" },
      "fromPrice": 110.00,
      "variants": [
        { "id": "0193a1b2-0000-7000-8000-000000000201", "name": "Single", "price": 110.00 },
        { "id": "0193a1b2-0000-7000-8000-000000000202", "name": "Box of 6", "price": 600.00 }
      ],
      "allergens": [
        { "id": "0193a1b2-0000-7000-8000-000000000301", "name": "Eggs", "description": "Whole eggs, whites, yolks and egg powder." }
      ]
    }
  }
  ```
  (Arrays are shortened in this example.)
- **Errors:**
  | Status | When | `code` |
  |--------|------|--------|
  | 400 | `productId` is not a UUID; `errors[0]` is `{ "field": "productId", "message": "must be a valid UUID" }` | `VALIDATION_FAILED` |
  | 404 | unknown or hidden product. Same body for every cause: `detail` "Product not found" | `NOT_FOUND` |
  | 500 | unexpected failure | `INTERNAL_ERROR` |

Without a token, any non-GET method on either path, and any deeper path such as `/products/{productId}/x`, gets `401 UNAUTHENTICATED`.

## 4. Data model
No new tables or columns. Existing columns read (V008, V010, V012, V014, V016):

| Table | Column | Type | Null | Constraint / index |
|-------|--------|------|------|--------------------|
| products | id | UUID | no | `pk_products` |
| products | category_id | UUID | no | `fk_products_category_id`, `idx_products_category_id` |
| products | name | VARCHAR(150) | no | new `idx_products_name` |
| products | slug | VARCHAR(180) | no | `uq_products_slug` |
| products | description | VARCHAR(1000) | yes | |
| products | image_url | VARCHAR(500) | yes | |
| products | is_vegetarian, is_active | BOOLEAN | no | |
| product_variants | id, product_id | UUID | no | `pk_product_variants`, `idx_product_variants_product_id` |
| product_variants | name | VARCHAR(100) | no | `uq_product_variants_product_id_name` |
| product_variants | sku | VARCHAR(50) | no | mapped on the entity, never returned |
| product_variants | price | NUMERIC(10,2) | no | `ck_product_variants_price` |
| product_variants | is_active | BOOLEAN | no | |
| allergens | id, name | UUID, VARCHAR(100) | no | `pk_allergens`, `uq_allergens_name` |
| allergens | description | VARCHAR(500) | yes | |
| product_allergens | product_id, allergen_id | UUID | no | `uq_product_allergens_product_id_allergen_id`, `idx_product_allergens_product_id` |
| categories | id, name, slug, is_active | as in 007 | no | `pk_categories` |

All tables also have `created_at` and `updated_at` (`TIMESTAMPTZ NOT NULL`).

- **Migrations:** `V021__add_products_name_index.sql` (C-3). Take the next free number if `main` has moved.
  ```sql
  CREATE INDEX idx_products_name ON products (name, id) WHERE is_active;
  ```
- **Entities:** `Product`, `ProductVariant`, `Allergen`, `ProductAllergen` extend `BaseEntity`, match V010 to V016 exactly (lengths, nullability, `precision = 10, scale = 2` for `price` as `BigDecimal`), use lazy `@ManyToOne`, and have only `@Getter` and `@NoArgsConstructor(access = PROTECTED)`.
- **Seed data:** none added (V011: 10 products; V013: 3 variants each; V015 and V017: allergens). All seeded rows are active.
- **Existing data impact:** none; the index only.

## 5. Behaviour and business rules
- **Visibility (R-11):** a product is visible only when `products.is_active`, its `categories.is_active`, and at least one of its `product_variants.is_active` are all true. The list, its total count and the detail lookup apply the same rule in the query. `getRequired(id, ...)` is not used because it would return hidden rows.
- **From-price (R-8):** the minimum `price` over the product's active variants. Inactive variants never count, in the value, the sort or the detail.
- **Sorting (R-6):** `sort` is converted to a `ProductSort` enum with four values; only the enum reaches the service. The client string never goes into `Sort.by(...)` or query text. Sorting by price happens in the database, before paging.
- **Filtering and search (R-3, R-4):** queries use `:named` parameters. The search term has `\`, `%` and `_` escaped before it is wrapped in `%...%`.
- **Query input:** `ProductQuery` record (api-endpoint: more than three filters): `categoryId`, `vegetarian`, `search`, `sort`, `page`, `size`. The controller validates each `@RequestParam` (as `StoreController` does) and builds the record; `search` in the record carries the same `@Size` and `@SafeText`. Binding the record as a model attribute is not used, because Spring's default binding messages repeat the rejected value.
- **No N+1:** the list reads category and from-price with the page rows, plus one count query. The number of SQL statements does not grow with the number of products returned. The detail loads variants and allergens in a fixed number of queries.
- **Not found (R-12):** `getProduct` throws `ResourceNotFoundException("Product", productId)`. No new `ErrorCode` or handler.
- **Layers:** `ProductController` -> `ProductService` (`@Transactional(readOnly = true)`) -> repositories. `ProductMapper` (`CentralMapperConfig`) builds all response records. No `try/catch` in the controller or service.
- **Security (R-1, C-1):** add `ApiPaths.V1 + "/products"` and `ApiPaths.V1 + "/products/*"` to the GET `permitAll()` matchers.
- **Logging:** debug, page, size and result count for the list and `productId` for one product. The search text is not logged.
- No state transitions.

## 6. Edge cases and error handling
| Req | Situation | System behaviour | Response |
|-----|-----------|------------------|----------|
| R-7 | Nothing matches the filters | empty list | 200, `data: []`, `totalElements` 0 |
| R-5 | Page past the end | empty list, true totals | 200 |
| R-3 | Unknown or inactive `categoryId` | no match | 200, `data: []` |
| R-4 | `search` is all spaces | treated as no search | 200 |
| R-4 | `search` is `%` or `_` | matched literally (no seeded name contains either) | 200, `data: []` |
| R-4 | `search` has `<`, `>`, a control character, or 151 characters | rejected | 400, `field` "search" |
| R-6 | `sort` is `name`, `NAME,ASC`, `id,asc` or sent twice | rejected | 400, `field` "sort" |
| R-8 | Cheapest variant is inactive | next cheapest active price is used | 200 |
| R-11 | Product has no active variant | hidden | absent from list; 404 by id |
| R-9 | Product has no allergen rows | empty array (C-4) | 200, `allergens: []` |
| R-9 | `description` or `imageUrl` is null | key kept | 200, `null` |
| R-12 | Random UUID, or any hidden product | not found | 404 "Product not found" |
| — | database failure | generic handler | 500, no internals |

## 7. Policy and non-functional compliance
| Policy / requirement | Source | How the spec meets it |
|----------------------|--------|-----------------------|
| Default deny; one allow-list, GET only | auth-security: Routes | two GET entries (C-1) |
| Controller -> service -> repository; no entities out | api-endpoint: Flow | section 5 |
| Capability naming, Javadoc, `*Query` record | api-endpoint: Service methods | `listProducts`, `getProduct`, `ProductQuery` (C-6) |
| `ApiPaths.V1`, plural paths, camelCase, `ApiResponse` | CLAUDE.md, api-endpoint | section 3 |
| Input rejected not cleaned, size cap, sort allow-list | api-endpoint: Input | section 3. Stripping spaces from `search` happens after validation |
| Typed exceptions; `ErrorDetails` only from the global handler | api-endpoint: Errors | `ResourceNotFoundException` |
| No internal fields in responses | api-endpoint: Output | SKU, flags and audit columns omitted |
| MapStruct, no hand mapping | api-endpoint: Mapping | `ProductMapper` |
| Money as `NUMERIC(10,2)` / `BigDecimal` | CLAUDE.md, data-schema | sections 3 and 4 |
| Paged list with paging info; no N+1 | data-schema: Queries | sections 3 and 5 |
| Named index, new migration, no edits to old ones | data-schema | `V021`, `idx_products_name` |
| Index on every filter and sort column | data-schema: Indexes | deviation, see C-3 |
| No new dependency, no write API | CLAUDE.md | none added |
| Tests: Testcontainers, `@WebMvcTest` happy and error paths | CLAUDE.md | section 8 |

## 8. Acceptance criteria
Seed data from V009 to V017 is assumed unless a criterion changes rows.

- **AC-1** (R-1) Given no `Authorization` header, when the list and the detail of a seeded product are requested, then each returns 200 `application/json`.
- **AC-2** (R-2, R-5, R-6) Given the seeded products, when listed with no parameters, then `data` holds in order Butter Croissant, Chicken Puff, Choco Chip Cookies, Chocolate Truffle Cake, Classic Vanilla Sponge Cake, Garlic Bread, Mango Mousse Cup, Oat Raisin Cookies, Walnut Brownie, Whole Wheat Loaf, and `page` is number 0, size 20, totalElements 10, totalPages 1.
- **AC-3** (R-2, R-8) Given a successful list, then each item has exactly the keys `id`, `name`, `slug`, `description`, `imageUrl`, `vegetarian`, `category`, `fromPrice`, `category` has exactly `id`, `name`, `slug`, and Chocolate Truffle Cake has `fromPrice` 550.00 and category slug `cakes`.
- **AC-4** (R-3) When listed with `categoryId` of `cakes`, then only the two cakes are returned; with a random UUID, `data` is `[]`.
- **AC-5** (R-3) When listed with `vegetarian=false`, then exactly Chicken Puff, Classic Vanilla Sponge Cake and Walnut Brownie are returned; with `vegetarian=true`, the other seven.
- **AC-6** (R-4) When listed with `search=CHOC`, then exactly Choco Chip Cookies and Chocolate Truffle Cake are returned; `search=%20choc%20` gives the same result.
- **AC-7** (R-4) Given a product whose description, but not name, contains a term, when searched for that term, then it is not returned.
- **AC-8** (R-4) When `search` is `%` or `_`, then `data` is `[]`; when it is all spaces, then all 10 products are returned.
- **AC-9** (R-3, R-4) When `categoryId` of `cakes`, `vegetarian=true` and `search=cake` are combined, then only Chocolate Truffle Cake is returned.
- **AC-10** (R-6) When `sort=name,desc`, then the order is the reverse of AC-2.
- **AC-11** (R-6, R-8) When `sort=price,asc`, then the from-prices are 60, 70, 90, 110, 120, 130, 170, 180, 400, 550; `sort=price,desc` gives the reverse.
- **AC-12** (R-6) Given two products with the same from-price, when sorted by price in either direction, then they appear in name order.
- **AC-13** (R-5) When `size=3&page=1&sort=price,asc`, then `data` holds the 4th to 6th cheapest and totalElements is 10, totalPages 4; `page=9` gives `[]` with the same totals.
- **AC-14** (R-5) When `size` is `0` or `101`, `page` is `-1` or `21474837`, or either is `abc`, then the status is 400 `VALIDATION_FAILED` naming that parameter; `size=100` is accepted.
- **AC-15** (R-6) When `sort` is `name`, `price`, `NAME,ASC`, `id,asc`, `name,up` or two `sort` parameters are sent, then the status is 400 with `errors[].field` "sort".
- **AC-16** (R-3, R-4) When `categoryId=abc`, `vegetarian=maybe`, `search=<script>`, or `search` is 151 characters, then the status is 400 naming the parameter and the value is not echoed; 150 characters is accepted.
- **AC-17** (R-7) Given filters that match nothing, then the status is 200, `data` is `[]` and totalElements is 0.
- **AC-18** (R-8, R-11) Given a product whose cheapest variant is inactive, then its list `fromPrice`, its price-sort position and its detail use only the active variants.
- **AC-19** (R-9, R-10) Given seeded Walnut Brownie, when fetched by id, then `variants` are Single 110.00, Box of 6 600.00, Box of 12 1140.00 in that order, `allergens` are Eggs, Gluten, Milk, Soy, Tree Nuts in that order, `fromPrice` is 110.00, each variant has exactly `id`, `name`, `price`, and no `sku` appears anywhere in the body.
- **AC-20** (R-9) Given a visible product with no allergen rows, when fetched, then `allergens` is `[]`.
- **AC-21** (R-11) Given in turn an inactive product, a product in an inactive category and a product with no active variant, when listed, then it is absent and not counted in totalElements.
- **AC-22** (R-12) Given each of those three products, when fetched by id, then the status is 404 `NOT_FOUND` with `detail` "Product not found", identical to a random UUID.
- **AC-23** (R-9) When `productId` is `abc`, `123` or URL-encoded `<script>`, then the status is 400 `VALIDATION_FAILED` with `errors[0].field` "productId", and the value is not echoed.
- **AC-24** (R-1) When `POST`, `PUT` or `DELETE` is sent to either path, or `GET` to `/api/v1/products/{productId}/x`, without a token, then each gets 401 `UNAUTHENTICATED`.
- **AC-25** (R-2) Given the seeded products, when listed with `size=1` and with `size=5`, then both requests run the same number of SQL statements.
- **AC-26** (R-14) The existing store and category endpoints and all existing tests stay green and unchanged.
- **AC-27** (R-14) Given an empty database, when migrations run, then `idx_products_name` exists as a partial index on `(name, id) WHERE is_active`, an ordered query over active products can use it (`EXPLAIN` with sequential scans off), and the four new entities pass `ddl-auto: validate`.

## 9. Traceability
| Req | Intent source | Spec section | Acceptance criteria |
|-----|---------------|--------------|---------------------|
| R-1 Public, no JWT, read-only, GET only, base `/api/v1` | Proposed outcome; Constraints | 3, 5, 7 | AC-1, AC-24 |
| R-2 List products with id, name, slug, description, image, vegetarian, category, from-price | Problem; Proposed outcome | 3, 4 | AC-2, AC-3, AC-25 |
| R-3 Filter by `categoryId` and `vegetarian` | Proposed outcome | 3, 5 | AC-4, AC-5, AC-9, AC-16 |
| R-4 Case-insensitive partial name search | Proposed outcome | 3, 5, 6 | AC-6, AC-7, AC-8, AC-9, AC-16 |
| R-5 Paged, default 20, at most 100 | Proposed outcome | 3 | AC-2, AC-13, AC-14 |
| R-6 Four sort values, default `name,asc`, others 400 | Proposed outcome | 3, 5 | AC-2, AC-10, AC-11, AC-12, AC-15 |
| R-7 No match gives an empty list | Proposed outcome | 3, 6 | AC-17 |
| R-8 From-price is the lowest active variant price, used for price sort | Proposed outcome | 3, 5 | AC-3, AC-11, AC-18 |
| R-9 Get one product with variants, prices and allergens | Problem; Proposed outcome | 3, 5 | AC-19, AC-20, AC-23 |
| R-10 Variant SKUs not shown | Proposed outcome | 3 | AC-19 |
| R-11 Inactive products, variants, categories and variant-less products never shown | Proposed outcome | 5, 6 | AC-18, AC-21 |
| R-12 Hidden or unknown id gives 404 | Proposed outcome | 3, 5 | AC-22 |
| R-13 Store availability not included; prices in INR | Proposed outcome; Constraints | 3, 10 | AC-3, AC-19 |
| R-14 Follow API, security and data standards; builds on 007 | Constraints | 4, 7 | AC-26, AC-27 |

## 10. Non-goals
- Store availability and `/api/v1/stores/{storeId}/products` (009).
- Lookup by slug, search over description or allergens, typo-tolerant or ranked search.
- Filtering by price or allergen, several categories at once, or other sort fields.
- Any write API or admin UI, new table or column, seed change, database extension or new dependency.
- Real image URLs or image hosting (C-5).
- Caching or rate limiting (C-2).

## 11. Open questions from the intent
| Question (from intent.md) | Status | Answer / owner |
|---------------------------|--------|----------------|
| None | n/a | The intent lists no open questions. Decided while specifying (rtyagi412, 2026-12-08): nested `category` object; `search` stripped, blank ignored, at most 150 characters; name index only; detail includes all list fields, with `id`, `name`, `description` per allergen. |
