CREATE TABLE product_variants (
  id         UUID          NOT NULL DEFAULT uuidv7(),
  product_id UUID          NOT NULL,
  name       VARCHAR(100)  NOT NULL,
  sku        VARCHAR(50)   NOT NULL,
  price      NUMERIC(10,2) NOT NULL,
  is_active  BOOLEAN       NOT NULL DEFAULT TRUE,
  created_at TIMESTAMPTZ   NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ   NOT NULL DEFAULT now(),
  CONSTRAINT pk_product_variants PRIMARY KEY (id),
  CONSTRAINT fk_product_variants_product_id FOREIGN KEY (product_id) REFERENCES products (id),
  CONSTRAINT uq_product_variants_product_id_name UNIQUE (product_id, name),
  CONSTRAINT uq_product_variants_sku UNIQUE (sku),
  CONSTRAINT ck_product_variants_price CHECK (price >= 0)
);
CREATE INDEX idx_product_variants_product_id ON product_variants (product_id);
