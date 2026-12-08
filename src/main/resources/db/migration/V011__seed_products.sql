INSERT INTO products (category_id, name, slug, description, image_url, is_vegetarian, is_active) VALUES
  ((SELECT id FROM categories WHERE slug = 'cakes'),    'Chocolate Truffle Cake',      'chocolate-truffle-cake',      'Eggless chocolate sponge layered with truffle cream.', '101', TRUE,  TRUE),
  ((SELECT id FROM categories WHERE slug = 'cakes'),    'Classic Vanilla Sponge Cake', 'classic-vanilla-sponge-cake', 'Light vanilla sponge made with eggs.',                 '102', FALSE, TRUE),
  ((SELECT id FROM categories WHERE slug = 'pastries'), 'Butter Croissant',            'butter-croissant',            'Flaky, layered butter croissant.',                     '103', TRUE,  TRUE),
  ((SELECT id FROM categories WHERE slug = 'pastries'), 'Chicken Puff',                'chicken-puff',                'Puff pastry with a spiced chicken filling.',           '104', FALSE, TRUE),
  ((SELECT id FROM categories WHERE slug = 'breads'),   'Whole Wheat Loaf',            'whole-wheat-loaf',            'Soft loaf made with whole wheat flour.',               '105', TRUE,  TRUE),
  ((SELECT id FROM categories WHERE slug = 'breads'),   'Garlic Bread',                'garlic-bread',                'Bread baked with garlic butter and herbs.',            '106', TRUE,  TRUE),
  ((SELECT id FROM categories WHERE slug = 'cookies'),  'Choco Chip Cookies',          'choco-chip-cookies',          'Crisp cookies with chocolate chips.',                  '107', TRUE,  TRUE),
  ((SELECT id FROM categories WHERE slug = 'cookies'),  'Oat Raisin Cookies',          'oat-raisin-cookies',          'Chewy oat cookies with raisins.',                      '108', TRUE,  TRUE),
  ((SELECT id FROM categories WHERE slug = 'desserts'), 'Walnut Brownie',              'walnut-brownie',              'Fudgy brownie with walnuts, made with eggs.',          '109', FALSE, TRUE),
  ((SELECT id FROM categories WHERE slug = 'desserts'), 'Mango Mousse Cup',            'mango-mousse-cup',            'Eggless mango mousse in a cup.',                       '110', TRUE,  TRUE);
