---
name: build-feature
description: Step 4 (last) of the feature pipeline. Build an approved feature by looping implement -> test -> review per plan block using the implementer, tester and reviewer subagents, verify the running app with the verifier, then push the branch and open a GitHub PR once everything is done. Use after intent, spec and plan are approved.
argument-hint: <feature folder or NNN, e.g. 002>
disable-model-invocation: true
---

# Build feature (implement -> test -> review loop, verify, then PR)

This skill runs, per plan block, **implement** (implementer) -> **test** (tester) -> **review** (reviewer).
When every block passes, a **verifier** runs the app against the spec, then the skill pushes the branch and
opens a pull request.

You are the orchestrator: you call the subagents, pass them the right inputs, read their reports, enforce
the guards below and decide what happens next. You do not write feature code or tests yourself. You only
update `plan.md`, stage files and commit.

**Input:** `docs/features/<NNN>-<slug>/` with `intent.md`, `spec.md` and `plan.md`, all **Status: Approved**.
`$ARGUMENTS` picks the feature; if empty, use the latest feature with an approved plan and say which one.
**Output:** the implemented and tested feature on `feat/<NNN>-<slug>`, and an open GitHub PR.

**Evidence rule:** a block is only "done" with literal tool output behind it: the tester's `./mvnw` result
and the reviewer's verdict. Never accept "should pass" or a summary without it.

## 0. Pre-flight
1. Check that all three docs exist and are Approved. If any is not, stop and tell the user which step to run.
2. **Always build on your own branch, cut from `main`.** Run `git fetch`. The build branch is always
   `feat/<NNN>-<slug>`, created by this skill from up-to-date `origin/main`. Never build on `main`, and
   never build on or branch from any other branch, such as the one the intent and spec were written on.
   - If `feat/<NNN>-<slug>` doesn't exist: the working tree must be clean. Run
     `git switch -c feat/<NNN>-<slug> origin/main`. If `docs/features/<NNN>-<slug>/` is not on
     `origin/main` yet, bring only that folder over from the branch it was written on
     (`git checkout <that-branch> -- docs/features/<NNN>-<slug>/`). Then commit it as the first commit,
     `docs(<NNN>): intent, spec and plan`. Nothing else comes from that branch.
   - If `feat/<NNN>-<slug>` exists, it is a resume of this skill's own earlier run: switch to it. A dirty
     tree is allowed only here; treat uncommitted changes as the in-progress block. Check it with
     `git log --oneline origin/main..feat/<NNN>-<slug>`: every commit listed must be this skill's own
     (`docs(<NNN>): ...` or a block commit). If any other commit is there, stop and ask the user, and
     don't build on it.
3. Check that Docker is running (Testcontainers) and that `origin` exists and `gh auth status` succeeds.
   If anything is missing, stop and tell the user now, not after the build.
4. Read `plan.md`. Blocks already marked `done` are skipped, so a stopped build can be resumed.

## 1. The loop, one block at a time
For each block in plan order (B1, B2, ...), whose dependencies are done:

```
attempt = 1
loop:
  if attempt > 3: stop and ask the user (see "When to stop")
  IMPLEMENT -> implementer(block, intent, spec, plan, feedback from last round if any)
  GUARD     -> git add -A; git diff --cached --name-only
               (the role-guard hook already blocks implementer edits to src/test/**; reject the round
               if one got through. A test that no longer compiles goes to the tester.)
  TEST      -> tester(block, spec ACs, changed files)
  GUARD     -> reject the round if the tester changed src/main/** (also blocked by the hook)
               if tests fail because of a code bug: feedback = failures; attempt++; continue loop
               (a failure caused by a bad test is fixed inside the tester and does not use an attempt)
  REVIEW    -> reviewer(block, intent, spec, plan, `git diff --cached`, test report)
               if verdict = CHANGES REQUIRED: feedback = blocking findings; attempt++; continue loop
  done: update plan.md, commit, next block
```

The inputs for each agent:
- **implementer**: the block id, the paths to `intent.md`, `spec.md` and `plan.md`, and the feedback from
  the previous round, quoted exactly (test failures or blocking review findings).
- **tester**: the block id, the paths to `spec.md` and `plan.md`, and the list of files the implementer changed.
- **reviewer**: the block id, the paths to all three docs, the block's staged diff (`git diff --cached`,
  after `git add -A` so new files are included) and the tester's report.

Fix rounds: the implementer fixes production code only. If a review finding says a test is wrong or missing,
send that finding to the **tester**, not the implementer.

After a block passes:
1. Update `plan.md`: set the block's Status to `done` and tick its Done-when boxes. If the implementer
   reported a deviation (extra or missing file, different approach) that you accepted, update the plan's
   "Files that change" and the block in the same commit.
2. Commit with a Conventional Commit message, e.g. `feat(catalog): B2 list products for a store`.
3. Give the user a one-line progress note, e.g. "B2 done (AC-3, AC-4), 2 of 5 blocks, 1 review round."

Non-blocking review findings don't hold up a block. Collect them for the PR description.

## 2. Final check once all blocks are done
1. Run the full build: `./mvnw -B verify`. It must be green. Keep the output tail as evidence.
2. Plan sync: compare `git diff --name-only main...HEAD` with the plan's "Files that change". Reconcile
   any difference in `plan.md` and commit it.
3. Call the **reviewer** on the whole branch (`git diff main...HEAD`) in **final** mode. It checks that every
   spec AC is implemented and tested and that every intent requirement is traced.
4. Call the **verifier**. It starts the app, exercises each endpoint the feature added (happy path and one
   error path) against `spec.md`, and reports what it ran and saw. It fixes nothing.
5. If the reviewer or verifier finds a gap, loop again on the block that owns it (implement, test, review),
   then repeat this final check. Allow **3** final-check rounds, then stop and ask the user.

## 3. Push and open the PR
Only when the final check passes:
1. Push the branch: `git push -u origin feat/<NNN>-<slug>`. Branch protection means the agent never pushes
   to `main`, and never force-pushes.
2. Open a PR into `main` with `gh pr create`. If `gh` isn't available, give the user the compare URL and the
   PR text to paste.
   - **Title:** `feat(<area>): <feature name>`
   - **Body:**
     ```markdown
     ## Summary
     <2-3 sentences from intent.md>

     Docs: [intent](docs/features/<NNN>-<slug>/intent.md) · [spec](...spec.md) · [plan](...plan.md)

     ## Blocks
     | Block | Covers | Tests | Review rounds |
     |-------|--------|-------|---------------|
     | B1 ... | AC-1, AC-2 | 3 passing | 2 |

     ## Acceptance criteria
     - [x] AC-1 ... (`TestClass.method`)

     ## Verification
     - `./mvnw -B verify`: <tests run, failures, final line>
     - Verifier: <endpoints run, status codes seen, anything that differed from the spec>

     ## Plan sync
     - Departures from plan.md and why (or "none")

     ## Review
     - What changed after review
     - Non-blocking findings left for later

     ## For the reviewer to judge
     - Intent met? Risk acceptable? (a human code owner approves; the agent never merges)

     ## How to test
     `./mvnw verify`, then <endpoint> with curl or the Postman CLI
     ```
3. Give the user the PR link and a short summary. Don't merge. Merging is the user's call.

## When to stop and ask the user
- A block, or the final check, still fails after **3 rounds**. Show what was tried, the remaining failures
  or findings, and your recommendation.
- The implementer or reviewer reports that the spec or plan is wrong, contradictory or missing something.
  Don't guess. Propose a change to the doc and wait for approval.
- A change would touch a migration that is already on `main`, add a new dependency, or go beyond the spec.
- A guard fails twice in a row (tests edited by the implementer, production code edited by the tester).
- Docker, the build tool or GitHub isn't available.

## Hooks you will meet (`.claude/hooks`)
- `role-guard.sh` blocks implementer edits to tests, tester edits to production code, and any edit by the
  reviewer or verifier. On a block, follow the route in its message; don't look for a way around it.
- `git-gate.sh` blocks the block commit if `src/main` changed without `plan.md` (so update `plan.md` first,
  as step 1 above says), runs `./mvnw -B verify` before `git push` and `gh pr create`, and blocks
  `gh pr merge` and pushes to `main`.

## Rules
- The intent, spec and plan are the source of truth. Code never silently diverges from them. When it does
  by agreement, `plan.md` is updated in the same commit.
- Tests are never weakened, skipped or deleted to make the build pass. If a check fails, fix the code.
- Roles stay separate: the implementer writes `src/main`, the tester writes `src/test`, the reviewer and
  verifier change nothing. The agent that wrote the code never approves it.
- Keep `plan.md` current, so the build can be resumed with `/build-feature <NNN>` at any time.
