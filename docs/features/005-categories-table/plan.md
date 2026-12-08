# Plan: categories table

Written after the build, as a record. The table was built with the `/table-migration` skill from columns
and seed rows agreed in conversation, so there is no `intent.md` or `spec.md`.

## Scope

Catalog schema and seed data for `categories`. No entity, repository or endpoint.

## Files that change

- `src/main/resources/db/migration/V008__create_categories.sql`: the table.
- `src/main/resources/db/migration/V009__seed_categories.sql`: Cakes, Pastries, Breads, Cookies, Desserts.

## Decisions

- `name` and `slug` are unique.
- `description` and `image_url` are `VARCHAR(500)`.
- `display_order` is `NOT NULL`, `>= 0`, and has no index until a query needs one.
- `image_url` holds an image number (`1` to `5`); the front end builds the file name from it.

## Verification (2026-12-08)

- `V001` to `V009` applied to an empty `postgres:18` container; 5 rows seeded.
- `NOT NULL`, primary key, unique, check and length limits each rejected a bad row; a valid row was accepted.
- `check-schema-rules.sh` and `check-api-rules.sh`: `OK`.
- `./mvnw verify`: 135 tests, 0 failures, 0 errors, `BUILD SUCCESS`.
