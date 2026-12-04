# Plan: <feature name> (from intent.md YYYY-MM-DD)

- **Status:** Draft | Approved
- **Spec:** [spec.md](./spec.md) · **Intent:** [intent.md](./intent.md)
- **Branch:** `feat/<NNN>-<slug>`

## Files that change
List every file, marked (new) or (changed), grouped by area.
- `src/main/resources/db/migration/V00N__create_example.sql` (new)
- `com/bakeby/catalog/{entity,repository,service,dto,mapper,controller}/Example*.java` (new)
- `com/bakeby/catalog/.../ExistingService.java` (changed)
- `src/test/java/com/bakeby/catalog/.../ExampleControllerTest.java` (new)

## Order of work
| # | Block | Covers | Depends on | Status |
|---|-------|--------|------------|--------|
| B1 | Schema for examples | AC-1 | - | todo |
| B2 | List examples endpoint | AC-2, AC-3 | B1 | todo |

---

### B1 <title>
**Goal:** One sentence of behaviour, in user or API terms.
**Covers:** AC-1 (R-1)
**Depends on:** none

**Tests**
| Test | Type | Proves |
|------|------|--------|
| `ExampleRepositoryTest.savesExample` | `@DataJpaTest` + Testcontainers | AC-1 |

**Changes**
- `V00N__create_example.sql`: ...

**Done when**
- [ ] Tests above written and passing
- [ ] `./mvnw verify` green

---

### B2 <title>
...

## Risks
- What the change could break, the riskiest step and how it is reduced.
- Example: the migration alters a table with seed data; run it against a copy first (B1).

## Alternatives not taken
- Option, and why it was not chosen.

## Proof
Which tests and checks show the work is done: tests per AC, `./mvnw verify` green, and the verifier's run of each
new endpoint (happy and error path) matching the spec.

## Coverage check
| Spec AC | Block |
|---------|-------|
| AC-1 | B1 |

## Assumptions
- ...
