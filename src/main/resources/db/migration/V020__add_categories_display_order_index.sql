CREATE INDEX idx_categories_display_order_name ON categories (display_order, name) WHERE is_active;
