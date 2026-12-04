---
name: plan
description: Step 3 of the feature pipeline. Use in plan mode when an approved intent.md and spec.md need an implementation plan (plan.md) that names the files that change, the order of the work, the risks, and the tests that prove it. Interrogates the plan until an engineer who never saw the conversation could build from it alone. Use for requests such as "plan this feature", "write the plan" or after the spec is approved.
argument-hint: <feature folder or NNN, e.g. 002 or docs/features/002-catalog-read-api>
---

# Plan (intent + spec -> implementation plan)

`intent.md` says what is wanted and `spec.md` says how it behaves. `plan.md` says **how we build it**:
which files change, in what order, what could go wrong, and which tests prove it. Layout and headings come
from `plan-template.md` (beside this file). Follow its structure exactly.

**Input:** `docs/features/<NNN>-<slug>/intent.md` and `spec.md` (spec Status: Approved). `$ARGUMENTS`
picks the feature; if empty, use the latest feature with an approved spec but no plan, and say which one.
**Output:** `docs/features/<NNN>-<slug>/plan.md`

## Headless mode

When the prompt says **HEADLESS** (the `feature-handoff` workflow), nobody can answer and plan mode cannot
be accepted. Skip `EnterPlanMode` and any questions: read the code, interrogate the plan yourself (what could
break, riskiest step, options not taken) and record the answers under Risks. Write `plan.md` with
**Status: Draft** and stop; the engineer approves it in the PR by setting Status to Approved. Never set
Approved yourself, and never write feature code. If the spec is not Approved, write nothing and say why.

Do not write feature code in this step.

## How to execute

1. **Work in plan mode.** Start in plan mode (`EnterPlanMode`) so nothing is changed while the plan is
   being shaped. Leave it only when the engineer accepts the plan.

2. **Read the inputs.** `intent.md` and `spec.md` in full, `CLAUDE.md`, the `api-endpoint`, `data-schema` and
   `auth-security` skills that apply to the feature, and the code and migrations the feature touches. If the spec is not Approved, still has unresolved blocker concerns, or an acceptance
   criterion is not testable as written, stop and say so.

3. **Draft the plan.** It must name the **files that change**, the **order of the work**, and the **tests
   that prove it**. Cut the order of work into blocks (B1, B2 ...):
   - **Testable**: owns one or more spec ACs and names the tests that prove them. A block with no AC is
     allowed only for groundwork (e.g. a migration) and still needs a check.
   - **Small**: about one sitting, a handful of files (split above about 8).
   - **Vertical where possible**: "list products for a store, end to end" beats "all entities, then all
     controllers". Groundwork (schema, shared errors) goes first only when later blocks need it.
   - **Ordered and green**: a block depends only on blocks above it, and everything compiles and passes
     after each one.
   Every spec AC belongs to exactly one block. Every block traces to the spec.

4. **Interrogate the plan.** Before showing it as final, challenge it yourself, and invite the engineer to
   do the same. Answer in the plan, not just in chat:
   - What could this change break? (existing endpoints, migrations, data, other modules)
   - Which step is the most risky, and why? How is that risk reduced?
   - What other options were considered and not chosen, and why?
   Record the answers under **Risks** and **Alternatives not taken**.

5. **Iterate until it stands alone.** Keep revising until an engineer who has never seen the conversation
   could implement the change from `plan.md`, `spec.md` and `intent.md` alone. Test it: no step may depend
   on something said only in chat, and no file or test may be left as "etc.".

6. **Commit the approved plan.** After the engineer approves, set **Status: Approved** and ask before
   committing. Commit `plan.md` with the spec so the plan joins the audit trail. The PR review checks the
   eventual diff against it.

7. **Hand over.** Show the file path, the block titles, the top risks and anything you assumed, then stop.
   The next step is `/build-feature`, only after approval. With a solid plan, implementation is often a
   single pass.

## Keeping the plan true
When implementation departs from the plan, **update `plan.md` in the same commit** and note why. The
`build-feature` skill already updates each block's Status and Done-when boxes. A plan that no longer matches
the code is worse than none.
