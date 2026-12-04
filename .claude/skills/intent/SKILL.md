---
name: intent
description: Use when someone describes a problem, idea or change they want in their own words and needs it turned into a concrete, reviewable intent.md. Runs a short analyst-style brainstorm (scope, users, constraints, success), then writes intent.md from the organization's template (intent-template.md) for the product owner to pick up. Use for requests such as "I have an idea for...", "write up this problem", or "create an intent for...".
---

# Intent

Turn an originator's plain-language problem description into `intent.md`, using the organization's template in `intent-template.md` (beside this file). The template is set up by a technical team member and signed off by a lead. Follow its headings, order and style exactly.

## How to execute

1. **The originator describes the problem in their own words.** They may describe what they cannot do today, who is affected by the idea, what better looks like, or what is out of scope. No formal language is required. Do not interrupt with a template or jargon.

2. **Brainstorm until the idea is concrete.** Ask the questions an analyst would ask: scope, users, constraints, and what success looks like. Keep it conversational, 2-4 questions at a time. Stop when the problem, outcome and affected parties are clear enough for a product owner to act on. Whatever is still unknown goes under Open questions; never invent answers.

3. **Write the result as `intent.md` using the template.** Read `intent-template.md` and produce `intent.md` with the same structure:
   - `# Intent: <short title>`
   - `Author: <originator name> (<team>). Status: draft.`
   - `## Problem`
   - `## Proposed outcome`
   - `## Affected users and systems`
   - `## Constraints`
   - `## Open questions`

   The template file contains a worked example (claims status self-service). Copy its shape and tone, never its content. Rules:
   - Use the originator's facts and wording. Do not add requirements, solutions or technology choices they did not state.
   - Describe the problem and outcome, not the implementation.
   - Short, plain sentences. Include numbers the originator gave.
   - Status is always `draft`. The author is the originator, not Claude.

4. **The originator corrects anything Claude misunderstood.** Show the draft, ask what is wrong or missing, and revise until they confirm. Ask specifically about anything you inferred; silence is not agreement.

5. **Commit `intent.md` to the shared home.** After the originator approves, save it only at `docs/features/<NNN>-<slug>/intent.md` (next free three-digit number, kebab-case slug, e.g. `docs/features/001-catalog-stores/intent.md`). Never write it to the repo root or anywhere else. Then commit it so author and timestamp join the record. Ask before committing or pushing. The product owner picks the idea up from there.
