-- =====================================================================
-- V2: pravidla vynucená databází (README I23). Aplikace je kontroluje také
-- (kvůli srozumitelným hláškám), ale rozhoduje DB — platí i při souběhu
-- a při zápisu mimo aplikaci.
-- =====================================================================

-- ---------- Unikátnost bez ohledu na velikost písmen ----------
-- Aplikace kontroluje kód / název case-insensitive; DB to teď hlídá stejně.

ALTER TABLE product DROP CONSTRAINT product_code_key;
CREATE UNIQUE INDEX ux_product_code_ci ON product (lower(code));

ALTER TABLE category DROP CONSTRAINT category_name_key;
CREATE UNIQUE INDEX ux_category_name_ci ON category (lower(name));

-- ---------- Povolené přechody stavu objednávky (README 5.1) ----------

CREATE FUNCTION check_order_status_transition() RETURNS trigger AS
$$
BEGIN
    IF NEW.status IS DISTINCT FROM OLD.status AND NOT (
           (OLD.status = 'NEW'       AND NEW.status IN ('CONFIRMED', 'REJECTED', 'CANCELLED'))
        OR (OLD.status = 'CONFIRMED' AND NEW.status IN ('PAID', 'CANCELLED'))
        OR (OLD.status = 'PAID'      AND NEW.status IN ('SHIPPED', 'CANCELLED'))) THEN
        RAISE EXCEPTION 'order % cannot move from % to %', OLD.id, OLD.status, NEW.status;
    END IF;
    IF NEW.number IS DISTINCT FROM OLD.number OR NEW.customer_id IS DISTINCT FROM OLD.customer_id
        OR NEW.created_at IS DISTINCT FROM OLD.created_at THEN
        RAISE EXCEPTION 'order % header (number, customer, created_at) is immutable', OLD.id;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER tr_customer_order_status
    BEFORE UPDATE ON customer_order
    FOR EACH ROW EXECUTE FUNCTION check_order_status_transition();

-- ---------- Položky objednávky ----------
-- Přidat / odebrat lze jen ve stavu NEW (I12); produkt, množství a cena jsou pak neměnné (R2);
-- storno položky je nevratné a vrácené množství jen roste (O5, I5).

CREATE FUNCTION check_order_item_change() RETURNS trigger AS
$$
DECLARE
    order_status VARCHAR(20);
BEGIN
    SELECT status INTO order_status
    FROM customer_order
    WHERE id = CASE WHEN TG_OP = 'DELETE' THEN OLD.order_id ELSE NEW.order_id END;

    IF TG_OP IN ('INSERT', 'DELETE') THEN
        IF order_status <> 'NEW' THEN
            RAISE EXCEPTION '% of order item is allowed only for NEW order (order is %)', TG_OP, order_status;
        END IF;
        RETURN CASE WHEN TG_OP = 'DELETE' THEN OLD ELSE NEW END;
    END IF;

    IF NEW.order_id <> OLD.order_id OR NEW.product_id <> OLD.product_id
        OR NEW.quantity <> OLD.quantity OR NEW.unit_price <> OLD.unit_price THEN
        RAISE EXCEPTION 'order item % (order, product, quantity, unit_price) is immutable', OLD.id;
    END IF;
    IF OLD.cancelled AND NOT NEW.cancelled THEN
        RAISE EXCEPTION 'order item % cannot be un-cancelled', OLD.id;
    END IF;
    IF NEW.returned_quantity < OLD.returned_quantity THEN
        RAISE EXCEPTION 'returned quantity of order item % cannot decrease', OLD.id;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER tr_order_item_change
    BEFORE INSERT OR UPDATE OR DELETE ON order_item
    FOR EACH ROW EXECUTE FUNCTION check_order_item_change();

-- ---------- Stav zásob odpovídá deníku pohybů a rezervacím (README 4.4) ----------
-- Kontroluje se až při COMMIT (DEFERRABLE INITIALLY DEFERRED): uvnitř transakce se stav
-- a pohyby zapisují postupně, na konci ale musí platit
--   on_hand  = SUM(pohyby) pro (produkt, sklad)                                    (R3)
--   reserved = SUM(alokace aktivních položek potvrzených / zaplacených objednávek) (O2)
-- Funkce čte aktuální řádek z tabulky, ne NEW — ten může být z dřívější změny v téže transakci.

CREATE FUNCTION check_stock_level_consistency() RETURNS trigger AS
$$
DECLARE
    cur_on_hand   INTEGER;
    cur_reserved  INTEGER;
    movement_sum  INTEGER;
    allocated_sum INTEGER;
BEGIN
    SELECT on_hand, reserved INTO cur_on_hand, cur_reserved
    FROM stock_level
    WHERE product_id = NEW.product_id AND warehouse_id = NEW.warehouse_id;

    SELECT COALESCE(SUM(quantity), 0) INTO movement_sum
    FROM stock_movement
    WHERE product_id = NEW.product_id AND warehouse_id = NEW.warehouse_id;

    SELECT COALESCE(SUM(a.quantity), 0) INTO allocated_sum
    FROM order_item_allocation a
    JOIN order_item oi ON oi.id = a.order_item_id
    JOIN customer_order o ON o.id = oi.order_id
    WHERE oi.product_id = NEW.product_id AND a.warehouse_id = NEW.warehouse_id
      AND NOT oi.cancelled AND o.status IN ('CONFIRMED', 'PAID');

    IF cur_on_hand <> movement_sum THEN
        RAISE EXCEPTION 'stock_level (product %, warehouse %): on_hand % does not match movements %',
            NEW.product_id, NEW.warehouse_id, cur_on_hand, movement_sum;
    END IF;
    IF cur_reserved <> allocated_sum THEN
        RAISE EXCEPTION 'stock_level (product %, warehouse %): reserved % does not match allocations %',
            NEW.product_id, NEW.warehouse_id, cur_reserved, allocated_sum;
    END IF;
    RETURN NULL;
END;
$$ LANGUAGE plpgsql;

CREATE CONSTRAINT TRIGGER tr_stock_level_consistency
    AFTER INSERT OR UPDATE ON stock_level
    DEFERRABLE INITIALLY DEFERRED
    FOR EACH ROW EXECUTE FUNCTION check_stock_level_consistency();

CREATE INDEX ix_stock_movement_product_warehouse ON stock_movement (product_id, warehouse_id);
CREATE INDEX ix_order_item_allocation_warehouse ON order_item_allocation (warehouse_id);
