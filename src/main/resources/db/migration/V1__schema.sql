-- =====================================================================
-- V1: schéma skladu (viz README kap. 4)
-- =====================================================================

-- ---------- Katalog ----------

CREATE TABLE category (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(100) NOT NULL UNIQUE,
    description TEXT
);

CREATE TABLE product (
    id             BIGSERIAL PRIMARY KEY,
    code           VARCHAR(50)   NOT NULL UNIQUE,
    name           VARCHAR(200)  NOT NULL,
    description    TEXT,
    purchase_price NUMERIC(12, 2) NOT NULL CHECK (purchase_price >= 0),
    sale_price     NUMERIC(12, 2) NOT NULL CHECK (sale_price >= 0),
    min_stock      INTEGER       NOT NULL DEFAULT 0 CHECK (min_stock >= 0),
    active         BOOLEAN       NOT NULL DEFAULT TRUE
);

-- vazba M:N produkt <-> kategorie
CREATE TABLE product_category (
    product_id  BIGINT NOT NULL REFERENCES product (id),
    category_id BIGINT NOT NULL REFERENCES category (id),
    PRIMARY KEY (product_id, category_id)
);
CREATE INDEX ix_product_category_category ON product_category (category_id);

-- ---------- Sklady a zásoby ----------

CREATE TABLE warehouse (
    id       BIGSERIAL PRIMARY KEY,
    code     VARCHAR(10)  NOT NULL UNIQUE,
    name     VARCHAR(100) NOT NULL,
    address  VARCHAR(255),
    -- pořadí při výběru skladu pro objednávku (nižší = preferovaný), viz O1
    priority INTEGER      NOT NULL DEFAULT 100
);

-- aktuální stav; mění se jen spolu se zápisem pohybu (R3)
CREATE TABLE stock_level (
    product_id   BIGINT  NOT NULL REFERENCES product (id),
    warehouse_id BIGINT  NOT NULL REFERENCES warehouse (id),
    on_hand      INTEGER NOT NULL DEFAULT 0,
    reserved     INTEGER NOT NULL DEFAULT 0,
    PRIMARY KEY (product_id, warehouse_id),
    CONSTRAINT ck_stock_level_on_hand CHECK (on_hand >= 0),
    CONSTRAINT ck_stock_level_reserved CHECK (reserved >= 0 AND reserved <= on_hand)
);

-- ---------- Zákazníci a objednávky ----------

CREATE TABLE customer (
    id         BIGSERIAL PRIMARY KEY,
    name       VARCHAR(200) NOT NULL,
    email      VARCHAR(200),
    phone      VARCHAR(50),
    address    VARCHAR(255),
    active     BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE SEQUENCE customer_order_number_seq;

CREATE TABLE customer_order (
    id                BIGSERIAL PRIMARY KEY,
    number            VARCHAR(30) NOT NULL UNIQUE,
    customer_id       BIGINT      NOT NULL REFERENCES customer (id),
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    status            VARCHAR(20) NOT NULL,
    status_changed_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    shipped_at        TIMESTAMPTZ,
    note              TEXT,
    CONSTRAINT ck_customer_order_status
        CHECK (status IN ('NEW', 'CONFIRMED', 'PAID', 'SHIPPED', 'CANCELLED', 'REJECTED')),
    CONSTRAINT ck_customer_order_shipped CHECK ((status = 'SHIPPED') = (shipped_at IS NOT NULL))
);
CREATE INDEX ix_customer_order_customer ON customer_order (customer_id);
CREATE INDEX ix_customer_order_shipped_at ON customer_order (shipped_at);

-- vazba M:N objednávka <-> produkt s atributy; unit_price = snapshot ceny (R2)
CREATE TABLE order_item (
    id                BIGSERIAL PRIMARY KEY,
    order_id          BIGINT         NOT NULL REFERENCES customer_order (id),
    product_id        BIGINT         NOT NULL REFERENCES product (id),
    quantity          INTEGER        NOT NULL CHECK (quantity > 0),
    unit_price        NUMERIC(12, 2) NOT NULL CHECK (unit_price >= 0),
    cancelled         BOOLEAN        NOT NULL DEFAULT FALSE,
    returned_quantity INTEGER        NOT NULL DEFAULT 0,
    CONSTRAINT ck_order_item_returned CHECK (returned_quantity >= 0 AND returned_quantity <= quantity)
);
CREATE INDEX ix_order_item_order ON order_item (order_id);
CREATE INDEX ix_order_item_product ON order_item (product_id);

-- ze kterého skladu se položka rezervuje / vydává (F5, O1)
CREATE TABLE order_item_allocation (
    id            BIGSERIAL PRIMARY KEY,
    order_item_id BIGINT  NOT NULL REFERENCES order_item (id),
    warehouse_id  BIGINT  NOT NULL REFERENCES warehouse (id),
    quantity      INTEGER NOT NULL CHECK (quantity > 0)
);
CREATE INDEX ix_order_item_allocation_item ON order_item_allocation (order_item_id);

CREATE TABLE order_status_history (
    id          BIGSERIAL PRIMARY KEY,
    order_id    BIGINT      NOT NULL REFERENCES customer_order (id),
    from_status VARCHAR(20),
    to_status   VARCHAR(20) NOT NULL,
    changed_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    note        TEXT
);
CREATE INDEX ix_order_status_history_order ON order_status_history (order_id);

-- ---------- Přesuny a inventury ----------

CREATE TABLE stock_transfer (
    id                BIGSERIAL PRIMARY KEY,
    from_warehouse_id BIGINT      NOT NULL REFERENCES warehouse (id),
    to_warehouse_id   BIGINT      NOT NULL REFERENCES warehouse (id),
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    note              TEXT,
    CONSTRAINT ck_stock_transfer_distinct CHECK (from_warehouse_id <> to_warehouse_id)
);

CREATE TABLE stock_count (
    id           BIGSERIAL PRIMARY KEY,
    warehouse_id BIGINT      NOT NULL REFERENCES warehouse (id),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    note         TEXT
);

CREATE TABLE stock_count_line (
    id             BIGSERIAL PRIMARY KEY,
    stock_count_id BIGINT  NOT NULL REFERENCES stock_count (id),
    product_id     BIGINT  NOT NULL REFERENCES product (id),
    expected       INTEGER NOT NULL,
    counted        INTEGER NOT NULL CHECK (counted >= 0)
);

-- ---------- Deník pohybů (append-only, R3) ----------

CREATE TABLE stock_movement (
    id                       BIGSERIAL PRIMARY KEY,
    product_id               BIGINT      NOT NULL REFERENCES product (id),
    warehouse_id             BIGINT      NOT NULL REFERENCES warehouse (id),
    type                     VARCHAR(20) NOT NULL,
    quantity                 INTEGER     NOT NULL,
    created_at               TIMESTAMPTZ NOT NULL DEFAULT now(),
    reason                   TEXT,
    order_item_allocation_id BIGINT REFERENCES order_item_allocation (id),
    order_item_id            BIGINT REFERENCES order_item (id),
    transfer_id              BIGINT REFERENCES stock_transfer (id),
    stock_count_id           BIGINT REFERENCES stock_count (id),
    CONSTRAINT ck_stock_movement_type
        CHECK (type IN ('RECEIPT', 'ISSUE', 'TRANSFER_OUT', 'TRANSFER_IN', 'ADJUSTMENT', 'RETURN')),
    CONSTRAINT ck_stock_movement_sign CHECK (
        (type IN ('RECEIPT', 'TRANSFER_IN', 'RETURN') AND quantity > 0)
        OR (type IN ('ISSUE', 'TRANSFER_OUT') AND quantity < 0)
        OR (type = 'ADJUSTMENT' AND quantity <> 0)),
    CONSTRAINT ck_stock_movement_links CHECK (
        (type <> 'ISSUE' OR order_item_allocation_id IS NOT NULL)
        AND (type <> 'RETURN' OR order_item_id IS NOT NULL)
        AND (type NOT IN ('TRANSFER_OUT', 'TRANSFER_IN') OR transfer_id IS NOT NULL)
        AND (type <> 'ADJUSTMENT' OR (reason IS NOT NULL AND length(trim(reason)) > 0)))
);
CREATE INDEX ix_stock_movement_product ON stock_movement (product_id, created_at);
CREATE INDEX ix_stock_movement_warehouse ON stock_movement (warehouse_id, created_at);

-- ---------- Pojistky v DB ----------

-- pohyby se nikdy nemění ani nemažou (R3)
CREATE FUNCTION forbid_change() RETURNS trigger AS
$$
BEGIN
    RAISE EXCEPTION '% on table % is not allowed', TG_OP, TG_TABLE_NAME;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER tr_stock_movement_append_only
    BEFORE UPDATE OR DELETE ON stock_movement
    FOR EACH ROW EXECUTE FUNCTION forbid_change();

-- zákazník se nemaže, jen deaktivuje (R4)
CREATE TRIGGER tr_customer_no_delete
    BEFORE DELETE ON customer
    FOR EACH ROW EXECUTE FUNCTION forbid_change();

-- produkt se nemaže, jen deaktivuje (O12)
CREATE TRIGGER tr_product_no_delete
    BEFORE DELETE ON product
    FOR EACH ROW EXECUTE FUNCTION forbid_change();
