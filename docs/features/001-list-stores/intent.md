# Intent: list stores
Author: rtyagi412 (Bakeby API). Status: accepted.
## Problem
Customers cannot see which Bakeby stores exist or which ones serve them.
Without that they cannot choose a store to order from, and choosing a store is the first step of ordering.
## Proposed outcome
Anyone can get a list of stores from `GET /api/v1/stores` without logging in.
The list shows active stores only, sorted by name.
Each store shows its id, name, code, address, city, state, pincode and phone.
A customer can filter by pincode to see only the stores that deliver to it through an active delivery zone.
The list is paged: 20 stores per page by default, at most 100.
If no store matches, the list is empty.
Opening hours, delivery fees, minimum order amounts and inactive stores are not part of this.
## Affected users and systems
Customers browsing the Bakeby app without logging in, Bakeby API, stores and store delivery zones data.
## Constraints
Base path `/api/v1`. Public, read-only and GET only.
Follows the Bakeby API, security and data standards.
Clients cannot choose the sort order.
## Open questions
None.
