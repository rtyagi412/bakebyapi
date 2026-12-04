CREATE TABLE store_delivery_zones (
  id                   UUID          NOT NULL DEFAULT uuidv7(),
  store_id             UUID          NOT NULL,
  pincode              VARCHAR(6)    NOT NULL,
  delivery_fee         NUMERIC(10,2) NOT NULL,
  minimum_order_amount NUMERIC(10,2) NOT NULL,
  is_active            BOOLEAN       NOT NULL DEFAULT TRUE,
  created_at           TIMESTAMPTZ   NOT NULL DEFAULT now(),
  updated_at           TIMESTAMPTZ   NOT NULL DEFAULT now(),
  CONSTRAINT pk_store_delivery_zones PRIMARY KEY (id),
  CONSTRAINT fk_store_delivery_zones_store_id FOREIGN KEY (store_id) REFERENCES stores (id) ON DELETE RESTRICT,
  CONSTRAINT uq_store_delivery_zones_store_id_pincode UNIQUE (store_id, pincode),
  CONSTRAINT ck_store_delivery_zones_pincode CHECK (pincode ~ '^[0-9]{6}$'),
  CONSTRAINT ck_store_delivery_zones_delivery_fee CHECK (delivery_fee >= 0),
  CONSTRAINT ck_store_delivery_zones_minimum_order_amount CHECK (minimum_order_amount >= 0)
);
CREATE INDEX idx_store_delivery_zones_store_id ON store_delivery_zones (store_id);
CREATE INDEX idx_store_delivery_zones_pincode ON store_delivery_zones (pincode) WHERE is_active;
