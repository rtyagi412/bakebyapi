CREATE TABLE products (
  id            UUID          NOT NULL DEFAULT uuidv7(),
  category_id   UUID          NOT NULL,
  name          VARCHAR(150)  NOT NULL,
  slug          VARCHAR(180)  NOT NULL,
  description   VARCHAR(1000),
  image_url     VARCHAR(500),
  is_vegetarian BOOLEAN       NOT NULL DEFAULT FALSE,
  is_active     BOOLEAN       NOT NULL DEFAULT TRUE,
  created_at    TIMESTAMPTZ   NOT NULL DEFAULT now(),
  updated_at    TIMESTAMPTZ   NOT NULL DEFAULT now(),
  CONSTRAINT pk_products PRIMARY KEY (id),
  CONSTRAINT fk_products_category_id FOREIGN KEY (category_id) REFERENCES categories (id),
  CONSTRAINT uq_products_slug UNIQUE (slug)
);
CREATE INDEX idx_products_category_id ON products (category_id);
