---
name: spec
description: Step 2 of the feature pipeline. Use when an approved intent.md needs to become spec.md, a requirements and design spec for integrating it into the existing codebase, applying the organization's policies (CLAUDE.md conventions, security, API and data standards) and flagging concerns, especially contradicting policies. Use for requests such as "write the spec", "spec this intent" or when the intent has been accepted.
argument-hint: <feature folder or NNN, e.g. 002 or docs/features/002-catalog-read-api>
---

# Spec (intent -> requirements and design spec)

`intent.md` says **what** is wanted. `spec.md` says how it fits **our existing codebase**: API contract,
data model, behaviour, errors and acceptance criteria precise enough to test, written so it can be
handed straight to engineering. Layout and headings come from `spec-template.md` (beside this file).
Follow its structure exactly.

**Input:** `docs/features/<NNN>-<slug>/intent.md`. `$ARGUMENTS` picks the feature; if empty, use the most
recent feature folder with an intent but no spec, and say which one.
**Output:** `docs/features/<NNN>-<slug>/spec.md`

## Headless mode

When the prompt says **HEADLESS** (the `feature-handoff` workflow), nobody can answer. Do not use
`AskUserQuestion`. Every decision you would have asked about becomes a flagged concern or an open question,
carried forward with a recommended answer. Write `spec.md` with **Status: Draft** and stop; a human approves
it in the PR by setting Status to Approved. Never set Approved yourself. If the intent is not accepted or
cannot be specified, write nothing and say why in your final message.

Do not write code or the task plan in this step.

## How to execute

1. **Read everything first.** The intent in full, `CLAUDE.md`, earlier specs in `docs/features/`, the
   existing entities, services, endpoints and **all migrations**. The spec must build on the real schema
   and API, not an imagined one. The intent's Status is `draft` until the product owner accepts it; if it
   is not accepted yet, stop and say so.

2. **Apply the organization's policies.** Check every requirement against the standards that bind this
   project, and make the spec conform:
   - **Conventions**: `CLAUDE.md` (module rules, controller -> service -> repository, DTO records,
     MapStruct, Problem Details errors, `/api/v1`, NUMERIC money, UTC time, Flyway naming, schema naming).
   - **API standard**: the `api-endpoint` skill (flow, Problem Details errors, `@SafeText` input rejection,
     no sensitive data in responses, MapStruct). Load it for any feature that adds or changes an endpoint.
   - **Data standard**: the `data-schema` skill for any table, column, migration, seed or query.
   - **Auth standard**: the `auth-security` skill for anything about who may call what (login, JWT, public
     routes, customer-owned data). A new public route or a new dependency is a flagged concern.
   - **Security**: auth on every endpoint, no secrets in code or config, no new PII beyond what the intent
     allows, no entities in responses, input validation on every request record.
   - **Scope**: the build order and "keep the MVP minimal" in `CLAUDE.md`; no admin API, no new dependency
     unless the user agrees.
   Cite the rule behind a decision when it is not obvious.

3. **Design every intent item, and ask only about real gaps.** Cover each statement in the intent's
   Problem, Proposed outcome and Constraints. Where a technical choice is open, **propose an answer with a
   one-line reason**, and ask the user in one short round (use `AskUserQuestion` for choices). Typical
   gaps: endpoint shape, field names, paging and sorting defaults, validation limits, index choices,
   migration strategy. Do not reopen decisions the intent already records. Carry each of the intent's Open
   questions into the spec as either **answered** (with the answer and who decided) or **carried forward**.
   Never invent an answer.

4. **Flag concerns.** Collect everything an analyst would have escalated into the **Flagged concerns**
   section, most serious first. Always flag:
   - two policies or requirements that **contradict** each other and cannot both be satisfied. State both
     sides, what you chose provisionally, and who must decide. Do not silently pick a winner.
   - an intent item that conflicts with existing code, schema, or `CLAUDE.md`.
   - security, privacy, data-migration or performance risk.
   - anything in the intent that is vague, untestable or would need scope beyond the MVP.
   Each concern gets an ID (`C-1`...), a severity (blocker / high / medium / low), the affected spec
   section, and a **policy owner or decider** to resolve it with. If there are none, write "None found".

5. **Write `spec.md` from the template.** Rules:
   - **Trace everything.** Give each requirement in the intent an ID (`R-1`...) in the traceability table,
     quoting its source heading. Map it to the spec sections and acceptance criteria that cover it. No
     orphans either way.
   - **Be exact.** Real paths, JSON field names and types, HTTP status codes, table and column names,
     constraint names, validation limits.
   - **Acceptance criteria** are `AC-1`..., written Given / When / Then, one behaviour each, each testable
     by an automated test. Include error and edge cases, not just the happy path.
   - State **non-goals** so the implementer does not wander.
   - Set **Status: Draft**. Only the product owner sets Approved.

6. **Self-check, then hand over.** Check: every intent item traced; every endpoint has success and error
   responses; every new column has a type and nullability; every AC is testable; every concern has an
   owner. Fix gaps. Show the file path, a short summary, and the **flagged concerns first**, then
   stop. Do not commit or push unless asked.

## What happens after (for the product owner)

1. Review the spec against the idea: does it solve the stated problem, and are the intent's open questions
   answered or carried forward?
2. Resolve each flagged concern with its policy owner before engineering sees the spec.
3. Commit `spec.md` alongside `intent.md`. The pair records what was asked for and what was decided.
4. A human decides whether the spec progresses to build, consulting a technical lead for higher-risk
   work, and sets **Status: Approved**. Only then run `/plan`.
