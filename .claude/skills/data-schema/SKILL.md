---
name: data-schema
description: The data and schema standard for Bakeby. Use whenever creating or changing a Flyway migration, seed data, table, column, constraint, index, JPA entity or repository query, and when a spec or plan touches the database or reviews schema code. Covers naming, types (money, time, text), named constraints, indexes, seed data, migration safety and keeping entities in step with the schema.
---

# Data and schema standard

Policy owner: the repo owner (rtyagi412). Change this file when the policy changes. Rules marked
**(enforced)** are checked by `scripts/check-schema-rules.sh` (migrations) or `scripts/check-api-rules.sh`
(entities). Both run after each edit via `.claude/hooks/api-rules.sh` and in CI. The rest is checked in review.

## Migrations

- Flyway owns the schema, `ddl-auto` stays `validate`. Files: `src/main/resources/db/migration/`.
- Name: `V<NNN>__<snake_case>.sql` with the next free number **(enforced)**. A table's seed
  comes right after its schema (`V011__recreate_stores.sql`, then `V012__seed_stores.sql`); there is no separate
  seed range. A new version is always above the highest one on `main`: Flyway rejects a lower one there. One concern per file: do not mix DDL and seed data.
- Never edit a migration that is already on `main`; add a new one (a hook blocks it). Forward-only: there
  is no undo script, so a fix is a new migration.
- No `DROP TABLE`, `DROP COLUMN` or `TRUNCATE` without an explicit `-- allow-destructive: <reason>`
  comment on that line, and the spec must call it out **(enforced)**.
- Make a risky change in steps: add nullable column, backfill, then add `NOT NULL` in a later migration.

## Tables and columns

- Tables: snake_case, **plural** (`products`, `store_products`) **(enforced)**. Columns: snake_case.
- Primary key: `id UUID NOT NULL DEFAULT uuidv7()` (PostgreSQL 18). Entities extend `BaseEntity`, so every
  table also has `created_at TIMESTAMPTZ NOT NULL DEFAULT now()` and `updated_at TIMESTAMPTZ NOT NULL DEFAULT now()`.
  `BaseEntity` has no id generator: read-only entities get ids from the database default; a writable entity
  must add one (e.g. Hibernate `@UuidGenerator(style = VERSION_7)`), decided in its spec.
- Foreign keys: `<singular_table>_id` (`product_id`), `UUID NOT NULL` unless the relation is optional.
- Money: `NUMERIC(10,2)`, column names containing `price`, `amount`, `total`, `cost`, `fee` or `discount`
  **(enforced)**. Add `CHECK (price >= 0)`. Never `FLOAT`, `REAL` or `DOUBLE PRECISION` **(enforced)**.
- Time: `TIMESTAMPTZ`, never plain `TIMESTAMP` **(enforced)**. Stored and compared in UTC.
- Text: `VARCHAR(n)` with `n` equal to the `@Size(max = n)` on the request record, so the database never
  accepts more than the API does. `TEXT` only for genuinely unbounded content, and then cap it in the API.
- Enumerated values: `VARCHAR(n)` plus a `CHECK` constraint, mapped with `@Enumerated(EnumType.STRING)`.
  No PostgreSQL `ENUM` types and no ordinal mapping.
- Booleans are `BOOLEAN NOT NULL DEFAULT ...`. Avoid nullable booleans.
- Slugs and codes used for lookups: `VARCHAR`, lowercase, with a unique constraint.
- Do not store secrets or card data. Passwords only as a hash (see the `auth-security` skill).

## Constraints and indexes: always named, one per line

Name every constraint and index **(enforced)**: `pk_<table>`, `fk_<table>_<column>` (or `fk_<table>_<ref>`),
`uq_<table>_<columns>`, `ck_<table>_<rule>`, `idx_<table>_<columns>`. Write each constraint on a single line
so the check can see its name:

```sql
CREATE TABLE products (
  id          UUID          NOT NULL DEFAULT uuidv7(),
  category_id UUID          NOT NULL,
  slug        VARCHAR(80)   NOT NULL,
  name        VARCHAR(120)  NOT NULL,
  base_price  NUMERIC(10,2) NOT NULL,
  created_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
  updated_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
  CONSTRAINT pk_products PRIMARY KEY (id),
  CONSTRAINT fk_products_category_id FOREIGN KEY (category_id) REFERENCES categories (id),
  CONSTRAINT uq_products_slug UNIQUE (slug),
  CONSTRAINT ck_products_base_price CHECK (base_price >= 0)
);
CREATE INDEX idx_products_category_id ON products (category_id);
```

- PostgreSQL does **not** index foreign keys. Add `idx_` for every FK and for every column used to filter or
  sort in a list endpoint. Use a composite index in the order the query filters. Do not add indexes nobody
  queries.
- Business uniqueness belongs in the database (`uq_`), not only in service code. A race that breaks it
  surfaces as `DataIntegrityViolationException`, which `GlobalExceptionHandler` turns into a 409.

## Seed data

- Seed data is reference catalog data only (stores, categories, products, variants, allergens,
  availability). No customers, passwords or real personal data.
- Do not hard-code generated ids. Insert parents first, then resolve ids by natural key:
  `(SELECT id FROM categories WHERE slug = 'cakes')`.
- Seeds run once and are never edited afterwards. To change catalog data, add a new migration.

## Entities and queries

- Entities match the table exactly (`@Table(name = ...)`, `@Column(length = n, nullable = false)`),
  extend `BaseEntity`, use `@ManyToOne(fetch = LAZY)`, and have no `@Data`, `@EqualsAndHashCode` or
  `@ToString` **(enforced)**.
- List endpoints use `@EntityGraph` or a fetch join, never lazy loading in a loop (N+1). Page with
  `Pageable` and return an `ApiResponse` with paging info.
- Queries are derived methods or `@Query` with `:named` parameters. Never concatenate input into a query.
- Services own transactions; `@Transactional(readOnly = true)` for reads. No `open-in-view`.

## Tests and proof

`@DataJpaTest` with Testcontainers (never H2) proves: the migration applies on an empty database, the entity
mapping validates against it, unique and check constraints reject bad rows, and each new query uses its index
for the access pattern in the spec. Run `bash scripts/check-schema-rules.sh` and paste the output; it must
end with `OK`.
