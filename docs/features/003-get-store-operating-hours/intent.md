# Intent: get store operating hours
Author: rtyagi412 (Bakeby API). Status: accepted.

## Summary
Add a public, lightweight `GET /api/v1/stores/{storeId}/operating-hours` that returns only a store's weekly operating hours, for clients that already hold the store and just need the hours.

## Problem & Motivation
`GET /api/v1/stores/{storeId}` (feature 002) returns hours only as part of the full store details. A client that already has the store has to fetch all of it again to see or refresh the hours.

## Users & Stakeholders
Customers browsing the Bakeby app without logging in; Bakeby API.

## Desired Outcome
Anyone can call `GET /api/v1/stores/{storeId}/operating-hours` without logging in and get the 7 days of that store, Monday to Sunday, in order. A closed day is shown as closed.

## Scope
### In scope
- New read-only endpoint returning the weekly hours of one active store.
- Reuse of the same day rules and the same per-day shape as feature 002.

### Out of scope (non-goals)
- Changing `GET /api/v1/stores/{storeId}` (it keeps returning hours).
- "Open now" indicator, next-opening time, timezone, delivery zones, fees, minimum order amounts.
- Any write API or admin UI.

## Requirements
- [Must] `GET /api/v1/stores/{storeId}/operating-hours` is public (no login), read-only, GET only.
- [Must] `data` is a list of 7 entries, Monday to Sunday, each `{dayOfWeek, closed, opensAt, closesAt}` (same as `OpeningHoursResponse`); times are the store's local time as `HH:mm`, both `null` when closed.
- [Must] A day with no hours row for the store is shown as closed.
- [Must] An unknown or inactive store gives 404, indistinguishable from each other; a `storeId` that is not a valid UUID gives 400.
- [Must] Response is wrapped in `ApiResponse`; errors use `ErrorDetails` via `GlobalExceptionHandler`.

## Constraints
Base path `/api/v1`. Follows the Bakeby API, security and data standards. Controller -> service -> repository; reuse `StoreService` and `StoreMapper` logic rather than duplicating the 7-day building.

## Success Criteria
- [ ] Active store id returns 200 with exactly 7 entries, Monday to Sunday in order.
- [ ] A closed day has `closed: true` and null `opensAt` / `closesAt`.
- [ ] A store missing a day's row still returns 7 entries, the missing day closed.
- [ ] Unknown id and inactive store both return 404 with the same body shape.
- [ ] Non-UUID `storeId` returns 400.
- [ ] Works without an Authorization header.
- [ ] `GET /api/v1/stores/{storeId}` response is unchanged.

## Risks & Edge Cases
- Duplicated 7-day assembly logic between this and feature 002; extract and share it.
- Inactive store must not be revealed by a different status or message.

## Assumptions
- Hours data and `StoreOperatingHours` persistence from feature 002 are reused as is.
- The response is the bare 7-day list, not an object wrapper.

## Open Questions
None.
