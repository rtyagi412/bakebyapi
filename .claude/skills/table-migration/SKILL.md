---
name: table-migration
description: Writes the Flyway migrations that create one new table and seed it, following the data-schema standard. The user runs it with a table name (e.g. /table-migration categories); it then asks for the columns, their types and constraints, and the seed rows, writes a schema migration followed by a seed migration, then tests both against PostgreSQL in a throwaway database. Use when the user asks to create a table migration, a create-table plus seed script, or runs /table-migration.
argument-hint: <table_name>
disable-model-invocation: true
---

# Table migration

Create a new table and its seed data as two Flyway migrations, built from what the user tells you.
The `data-schema` skill is the policy: read `.claude/skills/data-schema/SKILL.md` first and apply every rule in it.
This skill only adds the interview and the order of work.

Table name given: `$ARGUMENTS`

## 1. Check the table name

- If no table name was given, ask for one and stop until you have it.
- It must be snake_case and **plural** (`categories`, `store_products`). If it is not, propose the corrected
  name and ask the user to confirm it.
- Search `src/main/resources/db/migration/` for an existing `CREATE TABLE <name>`. If the table already exists,
  say so and stop: changing a table is a new `ALTER` migration, not this skill.

## 2. Ask for the columns

Tell the user that `id`, `created_at` and `updated_at` are added automatically, so they should not list them:

```sql
id          UUID        NOT NULL DEFAULT uuidv7(),
created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
CONSTRAINT pk_<table> PRIMARY KEY (id)
```

Then ask for the other columns, one per line, in this form, and show an example:

```
<column_name>  <type>  <constraints>
```

```
slug         VARCHAR(80)    not null, unique
name         VARCHAR(120)   not null
base_price   NUMERIC(10,2)  not null, >= 0
category_id  UUID           not null, references categories
status       VARCHAR(20)    not null, one of ACTIVE | ARCHIVED, default ACTIVE
is_featured  BOOLEAN        not null, default false
```

Constraints they may use: `not null` / `nullable`, `unique` (or a unique column set), `default <value>`,
`references <table>`, `check <rule>` (such as `>= 0`), `one of A | B | C`, and `index` for columns that list
endpoints filter or sort by.

Wait for the answer. Do not invent columns.

## 3. Check the columns against the standard

Before writing anything, check each column against the `data-schema` rules. Report every problem with a fix and
ask the user to accept or change it. Typical ones:

- Column names not snake_case.
- Money columns (names containing `price`, `amount`, `total`, `cost`, `fee`, `discount`) not `NUMERIC(10,2)`,
  or missing `CHECK (<col> >= 0)`.
- `FLOAT`, `REAL`, `DOUBLE PRECISION`, plain `TIMESTAMP`, PostgreSQL `ENUM` types: not allowed.
- `VARCHAR` with no length. `TEXT` only for genuinely unbounded content; ask if it is really needed.
- Foreign key not named `<singular_table>_id`, or the table it references does not exist yet.
- Nullable `BOOLEAN`, or a `BOOLEAN` without a default.
- Slugs and codes used for lookups without a unique constraint.
- Anything that looks like a secret, password or card data.

Also ask about anything unclear: whether a column is nullable, a missing `VARCHAR` length, or whether a
column is used to filter or sort (it then needs an index).

Then show the finished column list as a table (column, type, null, default, constraints) and get the user's
confirmation before going on.

## 4. Ask for the seed data

Seed data is reference catalog data only: no customers, passwords or real personal data. Ask:

- Does this table need seed data? If not, write only the schema migration.
- If it does, the rows, as a list or a small table, with values for every `NOT NULL` column that has no default.
- For foreign keys, ask for the parent's natural key (such as the category `slug`), never an id.

Check that the values fit the columns: lengths, money with at most 2 decimals, allowed enum values, no
duplicates in unique columns, parent rows that exist in an earlier migration.

## 5. Write the migrations

Find the highest `V<NNN>__` in `src/main/resources/db/migration/` (create the folder if it is missing; the first
version is `V001`). Write two files, the seed right after the schema:

- `V<NNN>__create_<table>.sql`: the `CREATE TABLE`, then its `CREATE INDEX` statements.
- `V<NNN+1>__seed_<table>.sql`: the `INSERT` statements.

Schema rules (from `data-schema`):

- Column order: `id`, then the user's columns in their order, then `created_at`, `updated_at`, then the constraints.
- Name every constraint and index, each on a single line: `pk_<table>`, `fk_<table>_<column>`,
  `uq_<table>_<columns>`, `ck_<table>_<rule>`, `idx_<table>_<columns>`.
- An enum column is `VARCHAR(n)` plus `CONSTRAINT ck_<table>_<column> CHECK (<column> IN ('A', 'B'))`.
- Add `idx_<table>_<column>` for every foreign key and every column the user marked as an index.
- No `DROP` or `TRUNCATE`.

Seed rules:

- One multi-row `INSERT INTO <table> (<columns>) VALUES ...;`. Leave out `id`, `created_at` and `updated_at`,
  so the database defaults fill them in.
- Resolve every foreign key by natural key: `(SELECT id FROM categories WHERE slug = 'cakes')`.
- Quote strings with single quotes and double any single quote inside a value (`'baker''s choice'`).

Example of what the two files look like:

```sql
-- V003__create_products.sql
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

```sql
-- V004__seed_products.sql
INSERT INTO products (category_id, slug, name, base_price) VALUES
  ((SELECT id FROM categories WHERE slug = 'cakes'), 'chocolate-truffle', 'Chocolate Truffle', 24.00),
  ((SELECT id FROM categories WHERE slug = 'cakes'), 'red-velvet',        'Red Velvet',        26.50);
```

## 6. Check the rules

Run `bash scripts/check-schema-rules.sh`. It must end with `OK`; fix anything it reports and run it again.

## 7. Test the migrations against PostgreSQL

Always do this step. It proves that the table is created and the seed data goes in. The test runs in a
throwaway PostgreSQL container that publishes no ports and is removed afterwards, so it never clashes with a
port already in use, and the developer's own database and its Flyway history are never touched. Use the same
image as the `postgres` service in `compose.yaml` (currently `postgres:18`). Run the commands from the project
root with the Bash tool.

1. **Start the throwaway container.** If `docker info` fails, Docker is not running: tell the user and stop the
   test (the files stay written).

   ```bash
   docker run -d --rm --name migration-test-pg -e POSTGRES_USER=bakeby -e POSTGRES_PASSWORD=bakeby postgres:18
   for i in $(seq 1 30); do docker exec migration-test-pg pg_isready -U bakeby -q && break; sleep 1; done
   docker exec -i migration-test-pg psql -U bakeby -d postgres -v ON_ERROR_STOP=1 -c "CREATE DATABASE migration_test_<table>"
   ```

   If a container named `migration-test-pg` is left over from an earlier run, `docker stop migration-test-pg` first.

2. **Apply every migration in version order**, the existing ones first, so foreign keys to earlier tables resolve:

   ```bash
   for f in $(ls src/main/resources/db/migration/V*.sql | sort); do
     echo "== $f"
     docker exec -i migration-test-pg psql -q -v ON_ERROR_STOP=1 -U bakeby -d migration_test_<table> < "$f" || break
   done
   ```

   Any error is a failed test: fix the migration (it is not on `main` yet, so it may still be edited), then drop
   and recreate the scratch database and apply again.

3. **Check the table and the data.** Run these with
   `docker exec -i migration-test-pg psql -U bakeby -d migration_test_<table> -c "<sql>"`:
   - `\d <table>`: every column, type, nullability, default, and every named constraint and index is there.
   - `SELECT count(*) FROM <table>;`: equals the number of seed rows.
   - `SELECT * FROM <table> ORDER BY <natural key>;`: the seeded values are what the user asked for, and
     `id`, `created_at`, `updated_at` were filled in by the defaults.
   - For every foreign key in the seed: `SELECT count(*) FROM <table> WHERE <fk_column> IS NULL;` is `0`
     (a `NULL` means a natural-key lookup found no parent).

4. **Prove the constraints reject bad rows.** For each `NOT NULL`, `UNIQUE`, `CHECK` and foreign key, run one
   insert that breaks it, inside `BEGIN; ... ROLLBACK;`, and confirm PostgreSQL refuses it with the named
   constraint (for example `violates check constraint "ck_stores_pincode"`). Run each bad insert in its own
   `psql` call without `ON_ERROR_STOP`, so one expected failure does not hide the next. An insert that
   succeeds is a failed test: the constraint is missing or wrong. Finish with one valid insert (also rolled back)
   to show good rows are still accepted.

5. **Remove the container**, whatever the result: `docker stop migration-test-pg` (it was started with `--rm`,
   so stopping it deletes it and its data).

## 8. Report

- The two file paths.
- The rules check result (the `OK` line).
- The database test as a short table: each check (migrations applied, columns and constraints present, row
  count, each constraint rejecting a bad row) with pass or fail. Never report a pass for a check that was not run.
- That migrations are never edited once they are on `main`: a later change is a new migration.
- Do not write the JPA entity, repository or anything else unless the user asks.
