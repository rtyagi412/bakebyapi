# 000 Example feature: Spec

- **Status:** Draft | Approved
- **Date:** YYYY-MM-DD
- **Intent:** [intent.md](./intent.md)

## 1. Flagged concerns
| ID | Severity | Concern | Affects | Decider |
|----|----------|---------|---------|---------|
| C-1 | blocker / high / medium / low | What conflicts or is risky. For a policy conflict, both sides and the provisional choice. | Section 2, AC-3 | Who resolves it |

## 2. Overview
What changes, in 3-5 sentences. Components touched (packages, tables, endpoints).

## 3. API contract
### `GET /api/v1/...`
- **Purpose:** ... (R-1)
- **Auth:** none | customer JWT
- **Path / query params:**
  | Name | Type | Required | Default | Rules |
  |------|------|----------|---------|-------|
- **Response 200:**
  ```json
  { "field": "type and example" }
  ```
- **Errors:**
  | Status | When | Problem `code` |
  |--------|------|----------------|
  | 404 | ... | ... |

## 4. Data model
| Table | Column | Type | Null | Default | Constraint / index |
|-------|--------|------|------|---------|--------------------|

- **Migrations:** `V<NNN>__<name>.sql`: ...
- **Seed data:** ...
- **Existing data impact:** ...

## 5. Behaviour and business rules
- Rule, how it is enforced (layer, check, resulting error).
- State transitions, as a table or simple diagram, if there are states.

## 6. Edge cases and error handling
| Req | Situation | System behaviour | Response |
|-----|-----------|------------------|----------|
| R-2 | ... | ... | 409 ... |

## 7. Policy and non-functional compliance
| Policy / requirement | Source | How the spec meets it |
|----------------------|--------|-----------------------|
| Auth on every endpoint | Security | customer JWT, 401 otherwise |

## 8. Acceptance criteria
- **AC-1** (R-1) Given ..., when ..., then ...
- **AC-2** (R-2) Given ..., when ..., then ...

## 9. Traceability
| Req | Intent source | Spec section | Acceptance criteria |
|-----|---------------|--------------|---------------------|
| R-1 | Proposed outcome | 3, 4 | AC-1, AC-2 |

## 10. Non-goals
- ...

## 11. Open questions from the intent
| Question (from intent.md) | Status | Answer / owner |
|---------------------------|--------|----------------|
| ... | answered / carried forward | ... |
