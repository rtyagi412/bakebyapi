---
name: auth-security
description: The authentication, authorization and security standard for Bakeby. Use whenever building or changing sign-up, login, JWT handling, Spring Security configuration, password storage, access to customer-owned data (cart, checkout, orders), CORS, logging of sensitive values, or when a spec, plan or review involves who may call what. Covers default-deny routes, password hashing, JWT rules, ownership checks, login error behaviour and ErrorDetails for 401 and 403.
---

# Auth and security standard

Policy owner: the repo owner (rtyagi412). Change this file when the policy changes. Rules marked
**(enforced)** are checked by `scripts/check-api-rules.sh` after each Java edit and in CI. The rest is
checked in review (`REVIEW.md`). See also `api-endpoint` (input, output, errors) and `data-schema`
(password column, constraints).

## Dependencies and scope

- Spring Security is in `pom.xml` (`spring-boot-starter-security`). A JWT library is not added yet. Adding it
  is a **new dependency, so ask the user first** and record it as a concern in `spec.md`. Preferred:
  `spring-boot-starter-oauth2-resource-server` (Nimbus). It validates JWTs without a hand-rolled filter.
- MVP scope is customer sign-up and login with access tokens. No refresh tokens, social login, roles beyond
  `CUSTOMER`, or admin write APIs unless the spec asks.

## Routes: default deny

- `anyRequest().authenticated()`. Every public route is listed in **one** allow-list in `SecurityConfig`:
  sign-up, login, the read-only catalog endpoints if the spec makes them public, and the health endpoint.
  Adding a public route is a spec decision and a review item, never a quiet change. The public catalog
  allow-list starts with `GET /api/v1/stores` (feature 001); it is GET-only.
- Stateless: `SessionCreationPolicy.STATELESS`, no cookies, no server session. CSRF protection may be off only
  because of that. CORS uses an explicit origin allow-list from config, never `*` with credentials.
- Method security for anything owner-specific is not a substitute for the ownership checks below.
- Secure defaults on responses: no stack traces, no server banners, `server.error.include-*` stays `never`.

## Authentication failures are ErrorDetails too

Spring Security answers 401 and 403 **before** controllers run, so the global handler never sees them. Wire an
`AuthenticationEntryPoint` and an `AccessDeniedHandler` that delegate to `GlobalExceptionHandler` (via
`HandlerExceptionResolver`) and add `UNAUTHENTICATED` (401) and `FORBIDDEN` (403) to `ErrorCode`. The body is
the same `ErrorDetails` shape with a `code`. No custom JSON built in the security config.

## Passwords

- Hash with the delegating encoder (`PasswordEncoderFactories.createDelegatingPasswordEncoder()`) using
  BCrypt or Argon2. Never `NoOpPasswordEncoder`, MD5, SHA-1 or a home-made hash **(enforced)**.
- Column `password_hash`. The hash and the raw password never appear in a response DTO, log line or error
  **(enforced by name and by the log rule below)**.
- Sign-up validation: `@Size(min = 8, max = 64)` (BCrypt truncates at 72 bytes), `@NotBlank`. Do not trim the
  password. Email: `@Email`, lowercased and trimmed before storing, unique constraint `uq_customers_email`.

## Login

- One failure for every cause: `401 UNAUTHENTICATED`, detail "Invalid email or password". Unknown email and
  wrong password are indistinguishable, in body and in timing (compare against a dummy hash when the
  email is unknown).
- Never reveal whether an account exists, whether it is locked, or why a token failed.
- Rate limiting and lockout are out of MVP scope unless the spec asks; note it as a known gap.

## JWT

- Signed with a secret or key read from an environment variable (`JWT_SECRET`, at least 256 bits). **No
  default value in `application.yml`, and the app must fail to start if it is missing.** Never a literal in
  code **(enforced)**.
- Allowed algorithms are fixed in config (HS256 or RS256). Reject `none` **(enforced)** and any algorithm
  switch. Validate signature, `exp`, `iss` and `aud` on every request.
- Short-lived: 15 to 60 minutes. Claims: `sub` = customer id, `iat`, `exp`, `iss`. **No PII** (email, name,
  phone) and no password-related data in the token.
- The token appears only in the login response body and the `Authorization: Bearer` header. Never log it,
  never put it in a URL or query string **(enforced: log lines mentioning password/token/authorization)**.

## Authorization: ownership comes from the token

- The current customer is resolved from the authenticated principal (`@AuthenticationPrincipal` or
  `Authentication`), **never** from the request body, a query parameter or a path variable. A `customerId` or
  `userId` in a `*Request` record, `@RequestParam` or `@PathVariable` is a violation **(enforced)**.
- Customer-owned data is always queried by owner: `findByIdAndCustomerId(id, customerId)`. When the row exists
  but belongs to someone else, return **404**, not 403, so ids cannot be probed.
- Services, not controllers, apply the ownership rule, so every caller gets it.

## Secrets and config

- Secrets come from environment variables only. Nothing sensitive in git, in `application.yml` defaults, in
  test fixtures or in docs. `.env.example` lists names with fake values. Hooks block reading real secret files.
- Randomness for tokens, codes or ids that must be unguessable uses `SecureRandom`, never `java.util.Random`
  or `Math.random()` **(enforced)**.

## Logging and errors

- Log ids, codes and outcomes (`customerId=42 login=failed`), never passwords, tokens, the `Authorization`
  header, emails or addresses.
- Client-facing errors are generic. Details go to the log, not the response.

## Tests and proof

Every protected endpoint has tests for: no token (401), expired token (401), tampered token (401),
a token for another customer asking for someone else's resource (404), and the happy path. Login tests assert
the same status **and** body for an unknown email and a wrong password. Assert that no response JSON contains
`password`, `hash` or the token outside the login response. Then run the app, call a protected endpoint with and
without a token, and show both status codes and bodies. Run `bash scripts/check-api-rules.sh` and paste the
output; it must end with `OK`.
