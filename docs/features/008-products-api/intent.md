# Intent: browse and search products
Author: rtyagi412 (Bakeby API). Status: accepted.
## Problem
Customers cannot see, search or filter the products Bakeby sells, or check a product's sizes, prices and allergens.
## Proposed outcome
Anyone can list products from `GET /api/v1/products` without logging in.
The list can be filtered by `categoryId` and `vegetarian`, and searched by `search`.
Search is a case-insensitive partial match on the product name.
The list is paged with `page` and `size`: 20 products per page by default, at most 100.
`sort` accepts `name,asc` (default), `name,desc`, `price,asc` and `price,desc`. Anything else returns 400.
Each listed product shows its id, name, slug, description, image, vegetarian flag, category and from-price.
The from-price is the lowest price among its active variants. Sorting by price uses it.
If no product matches, the list is empty.
Anyone can get one product from `GET /api/v1/products/{productId}`, with its variants, prices and allergens. Variant SKUs are not shown.
Inactive products, inactive variants and products in an inactive category are never shown. Neither are products with no active variant.
Asking for a hidden or unknown product by id returns 404.
Store availability is not part of this (see 009).
## Affected users and systems
Customers browsing the Bakeby app without logging in, Bakeby API, products, variants, allergens and categories data.
## Constraints
Base path `/api/v1`. Public (no JWT), read-only and GET only.
Prices are in INR.
Follows the Bakeby API, security and data standards.
Depends on 007.
## Open questions
None.
