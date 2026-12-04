INSERT INTO store_delivery_zones (store_id, pincode, delivery_fee, minimum_order_amount, is_active) VALUES
  ((SELECT id FROM stores WHERE code = 'sector-15'),  '121007',  0.00, 299.00, TRUE),
  ((SELECT id FROM stores WHERE code = 'sector-15'),  '121006', 40.00, 499.00, TRUE),
  ((SELECT id FROM stores WHERE code = 'nit-1'),      '121001',  0.00, 299.00, TRUE),
  ((SELECT id FROM stores WHERE code = 'ballabgarh'), '121004', 30.00, 399.00, FALSE);
