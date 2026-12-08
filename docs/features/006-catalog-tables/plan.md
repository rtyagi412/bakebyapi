# Plan: remaining catalog tables

Written after the build, as a record. Each table was built with the `/table-migration` skill from columns
and seed rows agreed in conversation, so there is no `intent.md` or `spec.md`.

## Scope

Catalog schema and seed data only. No entity, repository or endpoint.

## product_variants

### Files that change

- `src/main/resources/db/migration/V012__create_product_variants.sql`: the table, referencing `products`.
- `src/main/resources/db/migration/V013__seed_product_variants.sql`: 30 sample variants, three per product.

### Decisions

- `sku` is unique and lowercase; `(product_id, name)` is unique.
- `price` is `NUMERIC(10,2)`, `>= 0`. Seeded prices are sample values.
- `is_active` defaults to `TRUE`.

### Verification (2026-12-08)

- `V001` to `V013` applied to an empty `postgres:18` container; 30 rows seeded, each with a product.
- `NOT NULL`, primary key, foreign key, unique and check constraints each rejected a bad row; a valid row was accepted.

## allergens

### Files that change

- `src/main/resources/db/migration/V014__create_allergens.sql`: the table.
- `src/main/resources/db/migration/V015__seed_allergens.sql`: eight allergens.

### Decisions

- `name` is unique (case-sensitive).
- `description` is a nullable `VARCHAR(500)`.

### Verification (2026-12-08)

- `V001` to `V015` applied to an empty `postgres:18` container; 8 rows seeded.
- `NOT NULL`, primary key, unique and length limits each rejected a bad row; a valid row was accepted.
