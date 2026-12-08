CREATE TABLE allergens (
  id          UUID         NOT NULL DEFAULT uuidv7(),
  name        VARCHAR(100) NOT NULL,
  description VARCHAR(500),
  created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
  updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
  CONSTRAINT pk_allergens PRIMARY KEY (id),
  CONSTRAINT uq_allergens_name UNIQUE (name)
);
