# Intent: get store delivery zone by pincode
Author: rtyagi412 (Bakeby API). Status: accepted.

## Summary
Add a public, read-only `GET /api/v1/stores/{storeId}/delivery-zones/{pinCode}` that tells a customer whether an active store delivers to a pincode, and if so the delivery fee and minimum order amount.

## Problem & Motivation
Feature 001 can list the stores that deliver to a pincode, but no endpoint shows what delivery costs. A client needs the fee and minimum order amount for one store and one pincode before the customer commits to ordering.

## Users & Stakeholders
Customers browsing the Bakeby app without logging in; Bakeby API.

## Desired Outcome
Anyone can call `GET /api/v1/stores/{storeId}/delivery-zones/{pinCode}` without logging in. If the active store has an active delivery zone for that pincode, they get its pincode, delivery fee and minimum order amount.

## Scope
### In scope
- New read-only endpoint returning one active delivery zone of one active store.
- Data comes from the existing `store_delivery_zones` table (seeded by V006).

### Out of scope (non-goals)
- Listing all zones of a store.
- Changing `GET /api/v1/stores` or `GET /api/v1/stores/{storeId}`.
- Any write API or admin UI, new dependency or migration.
- Cart, checkout and order use of the fee (later customer steps).

## Requirements
- [Must] `GET /api/v1/stores/{storeId}/delivery-zones/{pinCode}` is public (no login), read-only, GET only.
- [Must] `data` is `{pincode, deliveryFee, minimumOrderAmount}`; money is `BigDecimal` (INR, 2 decimals). No ids, timestamps or `isActive`.
- [Must] Unknown store, inactive store, no zone for the pincode and inactive zone all give 404 with an identical body shape and message.
- [Must] `storeId` that is not a valid UUID gives 400; `pinCode` that is not exactly 6 digits (`^[0-9]{6}$`) gives 400.
- [Must] Response is wrapped in `ApiResponse`; errors use `ErrorDetails` via `GlobalExceptionHandler`.

## Constraints
Base path `/api/v1`. Follows the Bakeby API, security and data standards. Controller -> service -> repository; MapStruct mapper; reuse `StoreService` active-store existence check from feature 003. Zone lookup stays inside `catalog`.

## Success Criteria
- [ ] Active store + active zone pincode returns 200 with `pincode`, `deliveryFee`, `minimumOrderAmount` (e.g. sector-15 / 121006: 40.00, 499.00).
- [ ] Free-delivery zone returns `deliveryFee` 0.00.
- [ ] Inactive zone (ballabgarh / 121004) returns 404.
- [ ] Pincode with no zone for that store returns 404, same body shape as unknown store.
- [ ] Unknown store id and inactive store return the same 404.
- [ ] Non-UUID `storeId` returns 400; pinCode not 6 digits (letters, 5 or 7 digits) returns 400.
- [ ] Works without an Authorization header.
- [ ] Existing store endpoints are unchanged.

## Risks & Edge Cases
- 404 must not reveal whether the store exists, is inactive, or simply lacks the zone.
- Pincode is a string (leading zeros possible); never parse it as a number.
- Path variable is written `{pinCode}`; the response field is `pincode` (matches existing store DTOs).

## Assumptions
- `store_delivery_zones` and its seed data are reused as is.
- The response is a single object, not a list.

## Open Questions
None.
