-- Every store carries every variant. The (store code, sku) pairs listed below are seeded as unavailable.
INSERT INTO store_product_availabilities (store_id, product_variant_id, is_available)
SELECT s.id, v.id, (s.code, v.sku) NOT IN (
  VALUES
    ('sector-86',  'cake-choc-truffle-2kg'),
    ('sector-86',  'cake-vanilla-sponge-2kg'),
    ('ballabgarh', 'dessert-mango-mousse-1pc'),
    ('ballabgarh', 'dessert-mango-mousse-4pc'),
    ('ballabgarh', 'dessert-mango-mousse-6pc'),
    ('sector-9',   'pastry-chicken-puff-1pc'),
    ('sector-9',   'pastry-chicken-puff-4pc'),
    ('sector-9',   'pastry-chicken-puff-6pc'),
    ('nit-1',      'dessert-walnut-brownie-12pc'),
    ('sector-37',  'bread-whole-wheat-1200g')
)
FROM stores s
CROSS JOIN product_variants v;
