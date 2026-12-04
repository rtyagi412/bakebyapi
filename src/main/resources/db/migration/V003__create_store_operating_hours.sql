-- Weekly opening hours per store. day_of_week is ISO 8601: 1 = Monday ... 7 = Sunday.
-- Times are the store's local time. A closed day has is_closed = TRUE and no times; no overnight opening.
-- uq_store_operating_hours_store_id_day_of_week leads with store_id, so it also serves lookups by store.
CREATE TABLE store_operating_hours (
  id           UUID        NOT NULL DEFAULT uuidv7(),
  store_id     UUID        NOT NULL,
  day_of_week  SMALLINT    NOT NULL,
  opening_time TIME,
  closing_time TIME,
  is_closed    BOOLEAN     NOT NULL DEFAULT FALSE,
  created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT pk_store_operating_hours PRIMARY KEY (id),
  CONSTRAINT fk_store_operating_hours_store_id FOREIGN KEY (store_id) REFERENCES stores (id) ON DELETE RESTRICT,
  CONSTRAINT uq_store_operating_hours_store_id_day_of_week UNIQUE (store_id, day_of_week),
  CONSTRAINT ck_store_operating_hours_day_of_week CHECK (day_of_week BETWEEN 1 AND 7),
  CONSTRAINT ck_store_operating_hours_closed_times CHECK ((is_closed AND opening_time IS NULL AND closing_time IS NULL) OR (NOT is_closed AND opening_time IS NOT NULL AND closing_time IS NOT NULL)),
  CONSTRAINT ck_store_operating_hours_closing_after_opening CHECK (closing_time > opening_time)
);
