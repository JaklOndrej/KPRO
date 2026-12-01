-- =====================================================================
-- Demo data (T6) — pouze syntetická data, žádné reálné osoby.
-- Spouští se jen s výchozí konfigurací (umístění classpath:db/demo),
-- integrační testy je nenačítají.
-- =====================================================================

-- ---------- Sklady ----------
INSERT INTO warehouse (code, name, address, priority) VALUES
    ('HK',  'Hradec (hlavní sklad)', 'Skladová 1, Hradec Králové', 1),
    ('TRB', 'Třebechovice (garáž)',  'Garážová 7, Třebechovice pod Orebem', 2);

-- ---------- Kategorie ----------
INSERT INTO category (name, description) VALUES
    ('Pro batolata',      'Hračky pro děti od 1 do 3 let'),
    ('Stavebnice',        'Kostky a stavebnice'),
    ('Káči a hlavolamy',  'Tradiční hry a hlavolamy'),
    ('Dárky do 500 Kč',   'Tipy na drobné dárky'),
    ('Sezónní zboží',     'Vánoce, Velikonoce, léto'),
    ('Kuchyňky a obchod', 'Hry na vaření a nakupování');

-- ---------- Produkty (varianta barvy = samostatný produkt, O4) ----------
INSERT INTO product (code, name, description, purchase_price, sale_price, min_stock) VALUES
    ('KAC-CER', 'Káča červená',            'Dřevěná káča se šňůrkou, červená', 45.00,  129.00, 10),
    ('KAC-MOD', 'Káča modrá',              'Dřevěná káča se šňůrkou, modrá',   45.00,  129.00, 10),
    ('KAC-ZEL', 'Káča zelená',             'Dřevěná káča se šňůrkou, zelená',  45.00,  129.00, 10),
    ('KOST-50', 'Kostky 50 ks',            'Barevné kostky v plátěném pytli',  220.00, 549.00, 5),
    ('KOST-100','Kostky 100 ks',           'Velká sada kostek v bedýnce',      390.00, 899.00, 3),
    ('VLAK-01', 'Vláček s vagóny',         'Tahací vláček, 3 vagóny',          310.00, 690.00, 4),
    ('KONIK',   'Houpací koník',           'Masivní buk, do 30 kg',            1450.00, 3290.00, 1),
    ('PUZ-ZOO', 'Vkládačka zvířátka',      'Puzzle s úchyty, 8 dílů',          95.00,  249.00, 6),
    ('PUZ-AUT', 'Vkládačka dopravní',      'Puzzle s úchyty, 8 dílů',          95.00,  249.00, 6),
    ('HLAV-01', 'Hlavolam kostka',         'Skládací hlavolam 3x3',            60.00,  179.00, 5),
    ('HLAV-02', 'Hlavolam hvězda',         'Rozkládací hlavolam',              70.00,  199.00, 5),
    ('KUCH-01', 'Kuchyňka malá',           'Dřevěná kuchyňka s plotýnkami',    1900.00, 4290.00, 1),
    ('KUCH-NAD','Sada nádobí',             'Hrnce, pánev, vařečky',            180.00, 449.00, 4),
    ('OBCH-POK','Pokladna s penězi',       'Dřevěná pokladna, mince a bankovky', 350.00, 790.00, 2),
    ('VAN-OZD', 'Vánoční ozdoby 6 ks',     'Ručně malované ozdoby',            80.00,  259.00, 10),
    ('VAN-BET', 'Betlém skládací',         'Betlém z překližky, 12 figurek',   420.00, 990.00, 2),
    ('VEL-VAJ', 'Velikonoční vajíčka 6 ks','Dřevěná vajíčka k malování',       40.00,  119.00, 8),
    ('KOR-01',  'Korálky na provlékání',   'Velké korálky a šňůrky',           75.00,  199.00, 6),
    ('PAST-01', 'Pastelky v dřevěné krabičce', '12 barev',                     55.00,  149.00, 8),
    ('JOJO',    'Jojo',                    'Klasické dřevěné jojo',            25.00,  79.00,  15);

-- ---------- Zařazení do kategorií (M:N) ----------
INSERT INTO product_category (product_id, category_id)
SELECT p.id, c.id
FROM (VALUES
          ('KAC-CER', 'Káči a hlavolamy'), ('KAC-CER', 'Dárky do 500 Kč'),
          ('KAC-MOD', 'Káči a hlavolamy'), ('KAC-MOD', 'Dárky do 500 Kč'),
          ('KAC-ZEL', 'Káči a hlavolamy'), ('KAC-ZEL', 'Dárky do 500 Kč'),
          ('KOST-50', 'Stavebnice'), ('KOST-50', 'Pro batolata'),
          ('KOST-100','Stavebnice'),
          ('VLAK-01', 'Pro batolata'),
          ('KONIK',   'Pro batolata'),
          ('PUZ-ZOO', 'Pro batolata'), ('PUZ-ZOO', 'Dárky do 500 Kč'),
          ('PUZ-AUT', 'Pro batolata'), ('PUZ-AUT', 'Dárky do 500 Kč'),
          ('HLAV-01', 'Káči a hlavolamy'), ('HLAV-01', 'Dárky do 500 Kč'),
          ('HLAV-02', 'Káči a hlavolamy'), ('HLAV-02', 'Dárky do 500 Kč'),
          ('KUCH-01', 'Kuchyňky a obchod'),
          ('KUCH-NAD','Kuchyňky a obchod'), ('KUCH-NAD', 'Dárky do 500 Kč'),
          ('OBCH-POK','Kuchyňky a obchod'),
          ('VAN-OZD', 'Sezónní zboží'), ('VAN-OZD', 'Dárky do 500 Kč'),
          ('VAN-BET', 'Sezónní zboží'),
          ('VEL-VAJ', 'Sezónní zboží'), ('VEL-VAJ', 'Dárky do 500 Kč'),
          ('KOR-01',  'Pro batolata'), ('KOR-01', 'Dárky do 500 Kč'),
          ('PAST-01', 'Dárky do 500 Kč'),
          ('JOJO',    'Káči a hlavolamy'), ('JOJO', 'Dárky do 500 Kč')
     ) AS m(code, category)
JOIN product p ON p.code = m.code
JOIN category c ON c.name = m.category;

-- ---------- Stav zásob: řádek pro každou kombinaci produkt × sklad ----------
INSERT INTO stock_level (product_id, warehouse_id, on_hand, reserved)
SELECT p.id, w.id, 0, 0 FROM product p CROSS JOIN warehouse w;

-- ---------- Počáteční příjem (pohyby RECEIPT) ----------
INSERT INTO stock_movement (product_id, warehouse_id, type, quantity, created_at, reason)
SELECT p.id, w.id, 'RECEIPT', r.qty, TIMESTAMPTZ '2026-10-01 08:00:00+02', 'Počáteční stav (převod z Excelu)'
FROM (VALUES
          ('KAC-CER', 'HK', 25), ('KAC-MOD', 'HK', 6), ('KAC-ZEL', 'HK', 14), ('KAC-ZEL', 'TRB', 10),
          ('KOST-50', 'HK', 12), ('KOST-100', 'HK', 2), ('KOST-100', 'TRB', 4),
          ('VLAK-01', 'HK', 9),  ('KONIK', 'TRB', 2),
          ('PUZ-ZOO', 'HK', 15), ('PUZ-AUT', 'HK', 3),
          ('HLAV-01', 'HK', 20), ('HLAV-02', 'HK', 4),
          ('KUCH-01', 'TRB', 1), ('KUCH-NAD', 'HK', 7),
          ('VAN-OZD', 'TRB', 60), ('VAN-OZD', 'HK', 8), ('VAN-BET', 'TRB', 6),
          ('VEL-VAJ', 'TRB', 40),
          ('KOR-01', 'HK', 11), ('PAST-01', 'HK', 30), ('JOJO', 'HK', 40)
     ) AS r(code, wh, qty)
JOIN product p ON p.code = r.code
JOIN warehouse w ON w.code = r.wh;

-- ---------- Zákazníci (smyšlení) ----------
INSERT INTO customer (name, email, phone, address, created_at) VALUES
    ('Jana Testovací',    'jana.testovaci@example.com',  '+420 600 000 001', 'Ukázková 1, Praha',   TIMESTAMPTZ '2026-10-02 10:00:00+02'),
    ('Petr Vzorový',      'petr.vzorovy@example.com',    '+420 600 000 002', 'Modelová 2, Brno',    TIMESTAMPTZ '2026-10-03 10:00:00+02'),
    ('Školka Sluníčko',   'skolka.slunicko@example.com', '+420 600 000 003', 'Dětská 3, Pardubice', TIMESTAMPTZ '2026-10-05 10:00:00+02'),
    ('Eva Fiktivní',      'eva.fiktivni@example.com',    '+420 600 000 004', 'Smyšlená 4, Ostrava', TIMESTAMPTZ '2026-10-10 10:00:00+02');

-- ---------- Ukázkové objednávky ----------
-- Objednávky se vkládají přímo (ne přes aplikaci), proto se tu ručně udržuje
-- konzistence: alokace + pohyby ISSUE + stav zásob.

INSERT INTO customer_order (number, customer_id, created_at, status, status_changed_at, shipped_at, note)
SELECT o.number, c.id, o.created_at, o.status, o.changed_at, o.shipped_at, o.note
FROM (VALUES
          ('OBJ-2026-000001', 'jana.testovaci@example.com',  TIMESTAMPTZ '2026-11-03 09:00:00+01', 'SHIPPED',   TIMESTAMPTZ '2026-11-04 14:00:00+01', TIMESTAMPTZ '2026-11-04 14:00:00+01', NULL),
          ('OBJ-2026-000002', 'skolka.slunicko@example.com', TIMESTAMPTZ '2026-11-10 09:00:00+01', 'SHIPPED',   TIMESTAMPTZ '2026-11-12 11:00:00+01', TIMESTAMPTZ '2026-11-12 11:00:00+01', 'Fakturovat na školku'),
          ('OBJ-2026-000003', 'petr.vzorovy@example.com',    TIMESTAMPTZ '2026-11-28 18:00:00+01', 'CONFIRMED', TIMESTAMPTZ '2026-11-29 08:00:00+01', NULL, NULL),
          ('OBJ-2026-000004', 'eva.fiktivni@example.com',    TIMESTAMPTZ '2026-11-30 20:00:00+01', 'NEW',       TIMESTAMPTZ '2026-11-30 20:00:00+01', NULL, NULL)
     ) AS o(number, email, created_at, status, changed_at, shipped_at, note)
JOIN customer c ON c.email = o.email;

SELECT setval('customer_order_number_seq', 4);

INSERT INTO order_item (order_id, product_id, quantity, unit_price)
SELECT o.id, p.id, i.qty, p.sale_price
FROM (VALUES
          ('OBJ-2026-000001', 'KAC-CER', 2), ('OBJ-2026-000001', 'PUZ-ZOO', 1),
          ('OBJ-2026-000002', 'KOST-50', 3), ('OBJ-2026-000002', 'KOR-01', 4), ('OBJ-2026-000002', 'PAST-01', 10),
          ('OBJ-2026-000003', 'VLAK-01', 1), ('OBJ-2026-000003', 'KAC-MOD', 2),
          ('OBJ-2026-000004', 'KONIK', 1)
     ) AS i(number, code, qty)
JOIN customer_order o ON o.number = i.number
JOIN product p ON p.code = i.code;

-- všechny ukázkové alokace jsou z Hradce
INSERT INTO order_item_allocation (order_item_id, warehouse_id, quantity)
SELECT oi.id, w.id, oi.quantity
FROM order_item oi
JOIN customer_order o ON o.id = oi.order_id
JOIN warehouse w ON w.code = 'HK'
WHERE o.status IN ('CONFIRMED', 'SHIPPED');

-- výdej expedovaných objednávek
INSERT INTO stock_movement (product_id, warehouse_id, type, quantity, created_at, reason, order_item_allocation_id)
SELECT oi.product_id, a.warehouse_id, 'ISSUE', -a.quantity, o.shipped_at, 'Expedice ' || o.number, a.id
FROM order_item_allocation a
JOIN order_item oi ON oi.id = a.order_item_id
JOIN customer_order o ON o.id = oi.order_id
WHERE o.status = 'SHIPPED';

-- stav = součet pohybů (invariant z kap. 4.4)
UPDATE stock_level sl
SET on_hand = m.total
FROM (SELECT product_id, warehouse_id, SUM(quantity) AS total
      FROM stock_movement GROUP BY product_id, warehouse_id) m
WHERE sl.product_id = m.product_id AND sl.warehouse_id = m.warehouse_id;

-- rezervace potvrzené objednávky
UPDATE stock_level sl
SET reserved = r.total
FROM (SELECT oi.product_id, a.warehouse_id, SUM(a.quantity) AS total
      FROM order_item_allocation a
      JOIN order_item oi ON oi.id = a.order_item_id
      JOIN customer_order o ON o.id = oi.order_id
      WHERE o.status IN ('CONFIRMED', 'PAID')
      GROUP BY oi.product_id, a.warehouse_id) r
WHERE sl.product_id = r.product_id AND sl.warehouse_id = r.warehouse_id;

-- historie stavů ukázkových objednávek
INSERT INTO order_status_history (order_id, from_status, to_status, changed_at, note)
SELECT o.id, NULL, 'NEW', o.created_at, 'Založení' FROM customer_order o;

INSERT INTO order_status_history (order_id, from_status, to_status, changed_at, note)
SELECT o.id, 'NEW', 'CONFIRMED', o.created_at + INTERVAL '1 hour', 'Potvrzení'
FROM customer_order o WHERE o.status IN ('CONFIRMED', 'SHIPPED');

INSERT INTO order_status_history (order_id, from_status, to_status, changed_at, note)
SELECT o.id, 'CONFIRMED', 'PAID', o.created_at + INTERVAL '2 hours', 'Zaplaceno'
FROM customer_order o WHERE o.status = 'SHIPPED';

INSERT INTO order_status_history (order_id, from_status, to_status, changed_at, note)
SELECT o.id, 'PAID', 'SHIPPED', o.shipped_at, 'Expedice'
FROM customer_order o WHERE o.status = 'SHIPPED';
