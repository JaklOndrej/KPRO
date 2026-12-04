-- =====================================================================
-- Další demo data (T6) — pouze syntetická data, žádné reálné osoby.
-- Doplňuje V1_1 o objednávky ve všech stavech (včetně rozdělené alokace,
-- storna položky, odmítnutí a vratky), přesun, inventuru a obrat za
-- říjen–prosinec. Běží před V2 (pojistky v DB), proto si konzistenci stavů
-- zásob, alokací a pohybů udržuje sama — viz přepočet na konci.
-- =====================================================================

-- ---------- Kategorie ----------
INSERT INTO category (name, description) VALUES
    ('Hudební nástroje', 'Xylofony, bubínky a další nástroje'),
    ('Společenské hry',  'Pexeso, šachy, labyrinty'),
    ('Venkovní hračky',  'Odrážedla, meče a hračky na ven');

-- ---------- Produkty ----------
INSERT INTO product (code, name, description, purchase_price, sale_price, min_stock) VALUES
    ('DOM-01',   'Domeček pro panenky',  'Třípatrový domeček s nábytkem',  1200.00, 2790.00, 1),
    ('PANEN-01', 'Dřevěná panenka',      'Kloubová panenka, 20 cm',          150.00,  390.00, 5),
    ('AUTO-01',  'Autíčko závodní',      'Malé závodní auto',                 60.00,  159.00, 10),
    ('AUTO-02',  'Nákladní auto',        'Sklápěčka s pohyblivou korbou',    140.00,  349.00, 5),
    ('XYL-01',   'Xylofon',              '8 kovových tónů, paličky',         180.00,  449.00, 4),
    ('BUB-01',   'Bubínek',              'Bubínek s paličkami',              210.00,  520.00, 3),
    ('LAB-01',   'Labyrint kuličkový',   'Náklonný labyrint',                160.00,  399.00, 4),
    ('PEXE-01',  'Pexeso zvířátka',      '32 dřevěných dvojic',               50.00,  139.00, 10),
    ('SACHY-01', 'Šachy',                'Šachovnice s figurkami',           300.00,  690.00, 2),
    ('VAN-SAN',  'Saně pro panenky',     'Sezónní, ruční výroba',            250.00,  590.00, 2),
    ('KOLO-01',  'Odrážedlo',            'Bukové odrážedlo od 2 let',        900.00, 1990.00, 2),
    ('MEC-01',   'Meč a štít',           'Sada pro malé rytíře',             120.00,  299.00, 6);

INSERT INTO product_category (product_id, category_id)
SELECT p.id, c.id
FROM (VALUES
          ('DOM-01',   'Kuchyňky a obchod'),
          ('PANEN-01', 'Pro batolata'),      ('PANEN-01', 'Dárky do 500 Kč'),
          ('AUTO-01',  'Dárky do 500 Kč'),   ('AUTO-01',  'Venkovní hračky'),
          ('AUTO-02',  'Venkovní hračky'),   ('AUTO-02',  'Dárky do 500 Kč'),
          ('XYL-01',   'Hudební nástroje'),  ('XYL-01',   'Pro batolata'),
          ('BUB-01',   'Hudební nástroje'),
          ('LAB-01',   'Společenské hry'),   ('LAB-01',   'Dárky do 500 Kč'),
          ('PEXE-01',  'Společenské hry'),   ('PEXE-01',  'Dárky do 500 Kč'),
          ('SACHY-01', 'Společenské hry'),
          ('VAN-SAN',  'Sezónní zboží'),
          ('KOLO-01',  'Venkovní hračky'),
          ('MEC-01',   'Venkovní hračky'),   ('MEC-01',   'Dárky do 500 Kč')
     ) AS m(code, category)
JOIN product p ON p.code = m.code
JOIN category c ON c.name = m.category;

-- řádek stavu pro každou novou dvojici produkt × sklad (I3)
INSERT INTO stock_level (product_id, warehouse_id, on_hand, reserved)
SELECT p.id, w.id, 0, 0
FROM product p CROSS JOIN warehouse w
WHERE NOT EXISTS (SELECT 1 FROM stock_level s WHERE s.product_id = p.id AND s.warehouse_id = w.id);

-- ---------- Příjmy ----------
INSERT INTO stock_movement (product_id, warehouse_id, type, quantity, created_at, reason)
SELECT p.id, w.id, 'RECEIPT', r.qty, r.at, r.reason
FROM (VALUES
          ('DOM-01',   'HK',  3,  TIMESTAMPTZ '2026-10-01 08:00:00+02', 'Počáteční stav (převod z Excelu)'),
          ('PANEN-01', 'HK',  20, TIMESTAMPTZ '2026-10-01 08:00:00+02', 'Počáteční stav (převod z Excelu)'),
          ('AUTO-01',  'HK',  30, TIMESTAMPTZ '2026-10-01 08:00:00+02', 'Počáteční stav (převod z Excelu)'),
          ('AUTO-01',  'TRB', 10, TIMESTAMPTZ '2026-10-01 08:00:00+02', 'Počáteční stav (převod z Excelu)'),
          ('AUTO-02',  'HK',  6,  TIMESTAMPTZ '2026-10-01 08:00:00+02', 'Počáteční stav (převod z Excelu)'),
          ('XYL-01',   'HK',  8,  TIMESTAMPTZ '2026-10-01 08:00:00+02', 'Počáteční stav (převod z Excelu)'),
          ('BUB-01',   'TRB', 5,  TIMESTAMPTZ '2026-10-01 08:00:00+02', 'Počáteční stav (převod z Excelu)'),
          ('LAB-01',   'HK',  3,  TIMESTAMPTZ '2026-10-01 08:00:00+02', 'Počáteční stav (převod z Excelu)'),
          ('PEXE-01',  'HK',  25, TIMESTAMPTZ '2026-10-01 08:00:00+02', 'Počáteční stav (převod z Excelu)'),
          ('SACHY-01', 'HK',  4,  TIMESTAMPTZ '2026-10-01 08:00:00+02', 'Počáteční stav (převod z Excelu)'),
          ('VAN-SAN',  'TRB', 6,  TIMESTAMPTZ '2026-10-01 08:00:00+02', 'Počáteční stav (převod z Excelu)'),
          ('KOLO-01',  'TRB', 3,  TIMESTAMPTZ '2026-10-01 08:00:00+02', 'Počáteční stav (převod z Excelu)'),
          ('MEC-01',   'HK',  12, TIMESTAMPTZ '2026-10-01 08:00:00+02', 'Počáteční stav (převod z Excelu)'),
          ('KAC-MOD',  'HK',  10, TIMESTAMPTZ '2026-11-16 09:30:00+01', 'Dodávka od výrobce, dodací list DL-2026-118'),
          ('JOJO',     'TRB', 20, TIMESTAMPTZ '2026-11-16 09:30:00+01', 'Dodávka od výrobce, dodací list DL-2026-118')
     ) AS r(code, wh, qty, at, reason)
JOIN product p ON p.code = r.code
JOIN warehouse w ON w.code = r.wh;

-- ---------- Přesun garáž → Hradec (F6) ----------
INSERT INTO stock_transfer (from_warehouse_id, to_warehouse_id, created_at, note)
SELECT f.id, t.id, TIMESTAMPTZ '2026-11-20 15:00:00+01', 'Vánoční ozdoby do hlavního skladu'
FROM warehouse f, warehouse t
WHERE f.code = 'TRB' AND t.code = 'HK';

INSERT INTO stock_movement (product_id, warehouse_id, type, quantity, created_at, reason, transfer_id)
SELECT p.id, w.id, x.type, x.qty, tr.created_at, NULL, tr.id
FROM stock_transfer tr
JOIN product p ON p.code = 'VAN-OZD'
JOIN (VALUES ('TRB', 'TRANSFER_OUT', -12), ('HK', 'TRANSFER_IN', 12)) AS x(wh, type, qty) ON TRUE
JOIN warehouse w ON w.code = x.wh
WHERE tr.note = 'Vánoční ozdoby do hlavního skladu';

-- ---------- Inventura v garáži (O3) ----------
INSERT INTO stock_count (warehouse_id, created_at, note)
SELECT id, TIMESTAMPTZ '2026-11-30 17:00:00+01', 'Měsíční inventura garáže' FROM warehouse WHERE code = 'TRB';

INSERT INTO stock_count_line (stock_count_id, product_id, expected, counted)
SELECT sc.id, p.id, l.expected, l.counted
FROM stock_count sc
JOIN (VALUES ('KAC-ZEL', 10, 9), ('VEL-VAJ', 40, 40)) AS l(code, expected, counted) ON TRUE
JOIN product p ON p.code = l.code
WHERE sc.note = 'Měsíční inventura garáže';

INSERT INTO stock_movement (product_id, warehouse_id, type, quantity, created_at, reason, stock_count_id)
SELECT l.product_id, sc.warehouse_id, 'ADJUSTMENT', l.counted - l.expected, sc.created_at,
       'Inventura TRB: ' || sc.note, sc.id
FROM stock_count sc
JOIN stock_count_line l ON l.stock_count_id = sc.id
WHERE sc.note = 'Měsíční inventura garáže' AND l.counted <> l.expected;

-- ---------- Zákazníci (smyšlení) ----------
INSERT INTO customer (name, email, phone, address, created_at) VALUES
    ('Martin Smyšlený',           'martin.smysleny@example.com',  '+420 600 000 005', 'Neexistující 5, Liberec',       TIMESTAMPTZ '2026-10-12 10:00:00+02'),
    ('Lucie Vymyšlená',           'lucie.vymyslena@example.com',  '+420 600 000 006', 'Pohádková 6, Olomouc',          TIMESTAMPTZ '2026-10-14 10:00:00+02'),
    ('Mateřské centrum Pastelka', 'mc.pastelka@example.com',      '+420 600 000 007', 'Hravá 7, Hradec Králové',       TIMESTAMPTZ '2026-10-20 10:00:00+02'),
    ('Tomáš Ukázkový',            'tomas.ukazkovy@example.com',   '+420 600 000 008', 'Testovací 8, Plzeň',            TIMESTAMPTZ '2026-11-02 10:00:00+01'),
    ('Hračkářství U Medvídka',    'u.medvidka@example.com',       '+420 600 000 009', 'Obchodní 9, Jičín',             TIMESTAMPTZ '2026-11-05 10:00:00+01');

-- deaktivovaný zákazník (R4 — nemaže se); nejde mu založit novou objednávku
INSERT INTO customer (name, email, phone, address, active, created_at) VALUES
    ('Karel Neaktivní', 'karel.neaktivni@example.com', NULL, 'Zrušená 10, Kolín', FALSE, TIMESTAMPTZ '2026-10-08 10:00:00+02');

-- ---------- Objednávky ve všech stavech ----------
INSERT INTO customer_order (number, customer_id, created_at, status, status_changed_at, shipped_at, note)
SELECT o.number, c.id, o.created_at, o.status, o.changed_at, o.shipped_at, o.note
FROM (VALUES
          ('OBJ-2026-000005', 'skolka.slunicko@example.com', TIMESTAMPTZ '2026-10-14 09:00:00+02', 'SHIPPED',   TIMESTAMPTZ '2026-10-15 13:00:00+02', TIMESTAMPTZ '2026-10-15 13:00:00+02', 'Doplnění herny'),
          ('OBJ-2026-000006', 'petr.vzorovy@example.com',    TIMESTAMPTZ '2026-10-27 19:00:00+01', 'SHIPPED',   TIMESTAMPTZ '2026-10-28 10:00:00+01', TIMESTAMPTZ '2026-10-28 10:00:00+01', NULL),
          ('OBJ-2026-000007', 'martin.smysleny@example.com', TIMESTAMPTZ '2026-11-17 08:00:00+01', 'SHIPPED',   TIMESTAMPTZ '2026-11-18 14:00:00+01', TIMESTAMPTZ '2026-11-18 14:00:00+01', 'Dárek k narozeninám'),
          ('OBJ-2026-000008', 'tomas.ukazkovy@example.com',  TIMESTAMPTZ '2026-11-24 21:00:00+01', 'SHIPPED',   TIMESTAMPTZ '2026-11-25 11:00:00+01', TIMESTAMPTZ '2026-11-25 11:00:00+01', NULL),
          ('OBJ-2026-000009', 'mc.pastelka@example.com',     TIMESTAMPTZ '2026-12-01 10:00:00+01', 'SHIPPED',   TIMESTAMPTZ '2026-12-02 09:00:00+01', TIMESTAMPTZ '2026-12-02 09:00:00+01', 'Vyzvednou osobně'),
          ('OBJ-2026-000010', 'u.medvidka@example.com',      TIMESTAMPTZ '2026-12-03 08:00:00+01', 'PAID',      TIMESTAMPTZ '2026-12-03 12:00:00+01', NULL, 'Velkoodběr, rozděleno mezi sklady'),
          ('OBJ-2026-000011', 'jana.testovaci@example.com',  TIMESTAMPTZ '2026-12-03 16:00:00+01', 'CONFIRMED', TIMESTAMPTZ '2026-12-03 17:00:00+01', NULL, NULL),
          ('OBJ-2026-000012', 'eva.fiktivni@example.com',    TIMESTAMPTZ '2026-12-01 18:00:00+01', 'REJECTED',  TIMESTAMPTZ '2026-12-01 19:00:00+01', NULL, NULL),
          ('OBJ-2026-000013', 'lucie.vymyslena@example.com', TIMESTAMPTZ '2026-11-19 10:00:00+01', 'CANCELLED', TIMESTAMPTZ '2026-11-20 09:00:00+01', NULL, NULL),
          ('OBJ-2026-000014', 'martin.smysleny@example.com', TIMESTAMPTZ '2026-12-04 08:30:00+01', 'NEW',       TIMESTAMPTZ '2026-12-04 08:30:00+01', NULL, 'Čeká na potvrzení')
     ) AS o(number, email, created_at, status, changed_at, shipped_at, note)
JOIN customer c ON c.email = o.email;

SELECT setval('customer_order_number_seq', 14);

-- položky; cena = snapshot ceníku (R2), u velkoodběru sleva (I12)
INSERT INTO order_item (order_id, product_id, quantity, unit_price, cancelled, returned_quantity)
SELECT o.id, p.id, i.qty, COALESCE(i.price, p.sale_price), i.cancelled, i.returned
FROM (VALUES
          ('OBJ-2026-000005', 'PEXE-01',  5,  NULL::NUMERIC, FALSE, 0),
          ('OBJ-2026-000005', 'XYL-01',   2,  NULL, FALSE, 0),
          ('OBJ-2026-000006', 'AUTO-01',  4,  NULL, FALSE, 0),
          ('OBJ-2026-000006', 'LAB-01',   1,  NULL, FALSE, 0),
          ('OBJ-2026-000007', 'PANEN-01', 3,  NULL, FALSE, 0),
          ('OBJ-2026-000007', 'DOM-01',   1,  NULL, FALSE, 0),
          ('OBJ-2026-000008', 'MEC-01',   2,  NULL, FALSE, 1),
          ('OBJ-2026-000008', 'AUTO-02',  2,  NULL, FALSE, 0),
          ('OBJ-2026-000009', 'KOLO-01',  1,  NULL, FALSE, 0),
          ('OBJ-2026-000009', 'BUB-01',   1,  NULL, FALSE, 0),
          ('OBJ-2026-000010', 'AUTO-01',  30, 129.00, FALSE, 0),
          ('OBJ-2026-000011', 'VAN-SAN',  2,  NULL, FALSE, 0),
          ('OBJ-2026-000011', 'SACHY-01', 1,  NULL, TRUE,  0),
          ('OBJ-2026-000012', 'KUCH-01',  3,  NULL, FALSE, 0),
          ('OBJ-2026-000013', 'PEXE-01',  4,  NULL, FALSE, 0),
          ('OBJ-2026-000014', 'LAB-01',   2,  NULL, FALSE, 0),
          ('OBJ-2026-000014', 'PANEN-01', 1,  NULL, FALSE, 0)
     ) AS i(number, code, qty, price, cancelled, returned)
JOIN customer_order o ON o.number = i.number
JOIN product p ON p.code = i.code;

-- alokace podle pravidla O1 (u OBJ-10 a OBJ-11 žádný sklad nemá vše → rozdělení)
INSERT INTO order_item_allocation (order_item_id, warehouse_id, quantity)
SELECT oi.id, w.id, a.qty
FROM (VALUES
          ('OBJ-2026-000005', 'PEXE-01',  'HK',  5),
          ('OBJ-2026-000005', 'XYL-01',   'HK',  2),
          ('OBJ-2026-000006', 'AUTO-01',  'HK',  4),
          ('OBJ-2026-000006', 'LAB-01',   'HK',  1),
          ('OBJ-2026-000007', 'PANEN-01', 'HK',  3),
          ('OBJ-2026-000007', 'DOM-01',   'HK',  1),
          ('OBJ-2026-000008', 'MEC-01',   'HK',  2),
          ('OBJ-2026-000008', 'AUTO-02',  'HK',  2),
          ('OBJ-2026-000009', 'KOLO-01',  'TRB', 1),
          ('OBJ-2026-000009', 'BUB-01',   'TRB', 1),
          ('OBJ-2026-000010', 'AUTO-01',  'HK',  26),
          ('OBJ-2026-000010', 'AUTO-01',  'TRB', 4),
          ('OBJ-2026-000011', 'VAN-SAN',  'TRB', 2),
          ('OBJ-2026-000011', 'SACHY-01', 'HK',  1),
          ('OBJ-2026-000013', 'PEXE-01',  'HK',  4)
     ) AS a(number, code, wh, qty)
JOIN customer_order o ON o.number = a.number
JOIN product p ON p.code = a.code
JOIN order_item oi ON oi.order_id = o.id AND oi.product_id = p.id
JOIN warehouse w ON w.code = a.wh;

-- výdej expedovaných objednávek z této migrace
INSERT INTO stock_movement (product_id, warehouse_id, type, quantity, created_at, reason, order_item_allocation_id)
SELECT oi.product_id, a.warehouse_id, 'ISSUE', -a.quantity, o.shipped_at, 'Expedice ' || o.number, a.id
FROM order_item_allocation a
JOIN order_item oi ON oi.id = a.order_item_id
JOIN customer_order o ON o.id = oi.order_id
WHERE o.status = 'SHIPPED' AND o.number >= 'OBJ-2026-000005';

-- vratka (reklamace) jednoho meče do Hradce
INSERT INTO stock_movement (product_id, warehouse_id, type, quantity, created_at, reason, order_item_id)
SELECT oi.product_id, w.id, 'RETURN', 1, TIMESTAMPTZ '2026-12-01 10:00:00+01',
       'Vratka OBJ-2026-000008: prasklá rukojeť štítu', oi.id
FROM order_item oi
JOIN customer_order o ON o.id = oi.order_id
JOIN product p ON p.id = oi.product_id
JOIN warehouse w ON w.code = 'HK'
WHERE o.number = 'OBJ-2026-000008' AND p.code = 'MEC-01';

-- ---------- Stav zásob přepočtený z pohybů a rezervací (README 4.4) ----------
-- on_hand = součet pohybů; reserved = alokace aktivních položek potvrzených / zaplacených objednávek
UPDATE stock_level sl
SET on_hand  = COALESCE((SELECT SUM(m.quantity) FROM stock_movement m
                         WHERE m.product_id = sl.product_id AND m.warehouse_id = sl.warehouse_id), 0),
    reserved = COALESCE((SELECT SUM(a.quantity)
                         FROM order_item_allocation a
                         JOIN order_item oi ON oi.id = a.order_item_id
                         JOIN customer_order o ON o.id = oi.order_id
                         WHERE oi.product_id = sl.product_id AND a.warehouse_id = sl.warehouse_id
                           AND NOT oi.cancelled AND o.status IN ('CONFIRMED', 'PAID')), 0);

-- ---------- Historie stavů objednávek z této migrace ----------
INSERT INTO order_status_history (order_id, from_status, to_status, changed_at, note)
SELECT o.id, h.from_status, h.to_status, h.at, h.note
FROM (VALUES
          ('OBJ-2026-000005', NULL,        'NEW',       TIMESTAMPTZ '2026-10-14 09:00:00+02', 'Založení'),
          ('OBJ-2026-000005', 'NEW',       'CONFIRMED', TIMESTAMPTZ '2026-10-14 10:00:00+02', 'Potvrzení, zboží rezervováno'),
          ('OBJ-2026-000005', 'CONFIRMED', 'PAID',      TIMESTAMPTZ '2026-10-15 08:00:00+02', 'Zaplaceno'),
          ('OBJ-2026-000005', 'PAID',      'SHIPPED',   TIMESTAMPTZ '2026-10-15 13:00:00+02', 'Expedováno'),
          ('OBJ-2026-000006', NULL,        'NEW',       TIMESTAMPTZ '2026-10-27 19:00:00+01', 'Založení'),
          ('OBJ-2026-000006', 'NEW',       'CONFIRMED', TIMESTAMPTZ '2026-10-27 20:00:00+01', 'Potvrzení, zboží rezervováno'),
          ('OBJ-2026-000006', 'CONFIRMED', 'PAID',      TIMESTAMPTZ '2026-10-28 08:00:00+01', 'Zaplaceno'),
          ('OBJ-2026-000006', 'PAID',      'SHIPPED',   TIMESTAMPTZ '2026-10-28 10:00:00+01', 'Expedováno'),
          ('OBJ-2026-000007', NULL,        'NEW',       TIMESTAMPTZ '2026-11-17 08:00:00+01', 'Založení'),
          ('OBJ-2026-000007', 'NEW',       'CONFIRMED', TIMESTAMPTZ '2026-11-17 09:00:00+01', 'Potvrzení, zboží rezervováno'),
          ('OBJ-2026-000007', 'CONFIRMED', 'PAID',      TIMESTAMPTZ '2026-11-18 08:00:00+01', 'Zaplaceno'),
          ('OBJ-2026-000007', 'PAID',      'SHIPPED',   TIMESTAMPTZ '2026-11-18 14:00:00+01', 'Expedováno'),
          ('OBJ-2026-000008', NULL,        'NEW',       TIMESTAMPTZ '2026-11-24 21:00:00+01', 'Založení'),
          ('OBJ-2026-000008', 'NEW',       'CONFIRMED', TIMESTAMPTZ '2026-11-24 22:00:00+01', 'Potvrzení, zboží rezervováno'),
          ('OBJ-2026-000008', 'CONFIRMED', 'PAID',      TIMESTAMPTZ '2026-11-25 08:00:00+01', 'Zaplaceno'),
          ('OBJ-2026-000008', 'PAID',      'SHIPPED',   TIMESTAMPTZ '2026-11-25 11:00:00+01', 'Expedováno'),
          ('OBJ-2026-000008', 'SHIPPED',   'SHIPPED',   TIMESTAMPTZ '2026-12-01 10:00:00+01', 'Vratka MEC-01 (1 ks) do skladu HK'),
          ('OBJ-2026-000009', NULL,        'NEW',       TIMESTAMPTZ '2026-12-01 10:00:00+01', 'Založení'),
          ('OBJ-2026-000009', 'NEW',       'CONFIRMED', TIMESTAMPTZ '2026-12-01 11:00:00+01', 'Potvrzení, zboží rezervováno'),
          ('OBJ-2026-000009', 'CONFIRMED', 'PAID',      TIMESTAMPTZ '2026-12-01 15:00:00+01', 'Zaplaceno'),
          ('OBJ-2026-000009', 'PAID',      'SHIPPED',   TIMESTAMPTZ '2026-12-02 09:00:00+01', 'Expedováno'),
          ('OBJ-2026-000010', NULL,        'NEW',       TIMESTAMPTZ '2026-12-03 08:00:00+01', 'Založení'),
          ('OBJ-2026-000010', 'NEW',       'CONFIRMED', TIMESTAMPTZ '2026-12-03 09:00:00+01', 'Potvrzení, zboží rezervováno'),
          ('OBJ-2026-000010', 'CONFIRMED', 'PAID',      TIMESTAMPTZ '2026-12-03 12:00:00+01', 'Zaplaceno'),
          ('OBJ-2026-000011', NULL,        'NEW',       TIMESTAMPTZ '2026-12-03 16:00:00+01', 'Založení'),
          ('OBJ-2026-000011', 'NEW',       'CONFIRMED', TIMESTAMPTZ '2026-12-03 17:00:00+01', 'Potvrzení, zboží rezervováno'),
          ('OBJ-2026-000011', 'CONFIRMED', 'CONFIRMED', TIMESTAMPTZ '2026-12-03 18:00:00+01', 'Storno položky SACHY-01 (1 ks): zákazník už šachy má'),
          ('OBJ-2026-000012', NULL,        'NEW',       TIMESTAMPTZ '2026-12-01 18:00:00+01', 'Založení'),
          ('OBJ-2026-000012', 'NEW',       'REJECTED',  TIMESTAMPTZ '2026-12-01 19:00:00+01', 'Nedostatek zásob: KUCH-01 Kuchyňka malá (požadováno 3, dostupné 1)'),
          ('OBJ-2026-000013', NULL,        'NEW',       TIMESTAMPTZ '2026-11-19 10:00:00+01', 'Založení'),
          ('OBJ-2026-000013', 'NEW',       'CONFIRMED', TIMESTAMPTZ '2026-11-19 11:00:00+01', 'Potvrzení, zboží rezervováno'),
          ('OBJ-2026-000013', 'CONFIRMED', 'CANCELLED', TIMESTAMPTZ '2026-11-20 09:00:00+01', 'Storno: zákazník si to rozmyslel'),
          ('OBJ-2026-000014', NULL,        'NEW',       TIMESTAMPTZ '2026-12-04 08:30:00+01', 'Založení')
     ) AS h(number, from_status, to_status, at, note)
JOIN customer_order o ON o.number = h.number;
