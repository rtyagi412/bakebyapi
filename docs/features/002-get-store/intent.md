# Intent: get store details
Author: rtyagi412 (Bakeby API). Status: accepted.
## Problem
After picking a store from the list, a customer cannot see that store's full details or when it is open.
Without that they cannot tell whether they can order from it now or have to come back later.
## Proposed outcome
Anyone can get one store's details from `GET /api/v1/stores/{storeId}` without logging in.
`storeId` is the store's id, the same id the store list returns.
The details show the store's id, name, code, address, city, state, pincode and phone, plus its opening hours.
Opening hours list all 7 days, Monday to Sunday, in order. A closed day is shown as closed.
Times are the store's local opening and closing times.
An inactive store or an unknown id gives 404. A storeId that is not a valid id gives 400.
Delivery zones, delivery fees, minimum order amounts and an "open now" indicator are not part of this.
## Affected users and systems
Customers browsing the Bakeby app without logging in, Bakeby API, stores and store operating hours data.
## Constraints
Base path `/api/v1`. Public, read-only and GET only.
Follows the Bakeby API, security and data standards.
The response does not reveal whether an inactive store exists.
## Open questions
What should be shown for a day that has no opening hours row for a store? Every seeded store has all 7 days today.
