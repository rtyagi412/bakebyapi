CREATE TABLE store_product_availabilities (
  id                 UUID        NOT NULL DEFAULT uuidv7(),
  store_id           UUID        NOT NULL,
  product_variant_id UUID        NOT NULL,
  is_available       BOOLEAN     NOT NULL DEFAULT TRUE,
  created_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT pk_store_product_availabilities PRIMARY KEY (id),
  CONSTRAINT fk_store_product_availabilities_store_id FOREIGN KEY (store_id) REFERENCES stores (id),
  CONSTRAINT fk_store_product_availabilities_product_variant_id FOREIGN KEY (product_variant_id) REFERENCES product_variants (id),
  CONSTRAINT uq_store_product_availabilities_store_id_product_variant_id UNIQUE (store_id, product_variant_id)
);
CREATE INDEX idx_store_product_availabilities_store_id ON store_product_availabilities (store_id);
CREATE INDEX idx_store_product_availabilities_product_variant_id ON store_product_availabilities (product_variant_id);
