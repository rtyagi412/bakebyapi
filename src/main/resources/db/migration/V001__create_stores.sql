CREATE TABLE stores (
  id             UUID         NOT NULL DEFAULT uuidv7(),
  name           VARCHAR(150) NOT NULL,
  code           VARCHAR(30)  NOT NULL,
  address_line_1 VARCHAR(255) NOT NULL,
  address_line_2 VARCHAR(255),
  city           VARCHAR(100) NOT NULL,
  state          VARCHAR(100) NOT NULL,
  pincode        VARCHAR(10)  NOT NULL,
  phone          VARCHAR(20)  NOT NULL,
  is_active      BOOLEAN      NOT NULL DEFAULT TRUE,
  created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
  updated_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
  CONSTRAINT pk_stores PRIMARY KEY (id),
  CONSTRAINT uq_stores_code UNIQUE (code),
  CONSTRAINT ck_stores_code CHECK (code = lower(code)),
  CONSTRAINT ck_stores_pincode CHECK (pincode ~ '^[0-9]{6}$')
);
