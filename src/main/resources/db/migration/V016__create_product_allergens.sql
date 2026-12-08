CREATE TABLE product_allergens (
  id          UUID        NOT NULL DEFAULT uuidv7(),
  product_id  UUID        NOT NULL,
  allergen_id UUID        NOT NULL,
  created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT pk_product_allergens PRIMARY KEY (id),
  CONSTRAINT fk_product_allergens_product_id FOREIGN KEY (product_id) REFERENCES products (id),
  CONSTRAINT fk_product_allergens_allergen_id FOREIGN KEY (allergen_id) REFERENCES allergens (id),
  CONSTRAINT uq_product_allergens_product_id_allergen_id UNIQUE (product_id, allergen_id)
);
CREATE INDEX idx_product_allergens_product_id ON product_allergens (product_id);
CREATE INDEX idx_product_allergens_allergen_id ON product_allergens (allergen_id);
