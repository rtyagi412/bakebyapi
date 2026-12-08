# Intent: browse categories
Author: rtyagi412 (Bakeby API). Status: accepted.
## Problem
Customers cannot see which categories of baked goods Bakeby sells.
The categories exist in the data, but no endpoint shows them.
## Proposed outcome
Anyone can list active categories from `GET /api/v1/categories` without logging in.
The list is returned whole, not paged, in display order.
Anyone can get one category's details from `GET /api/v1/categories/{categoryId}`.
Each category shows its id, name, slug, description and image.
An inactive category is never listed, and asking for it or for an unknown category by id returns 404.
Products are not part of this (see 008 and 009).
## Affected users and systems
Customers browsing the Bakeby app without logging in, Bakeby API, categories data.
## Constraints
Base path `/api/v1`. Public (no JWT), read-only and GET only.
Follows the Bakeby API, security and data standards.
First of three features: 007 categories, 008 products, 009 store products. Each has its own PR.
## Open questions
None.
