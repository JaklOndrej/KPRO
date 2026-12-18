# KKPRO — Sklad pro malý e-shop (Dřevěnka s.r.o.)

Semestrální projekt předmětu **Pokročilé programování (PPRO)**, ZS 2026/2027, FIM UHK.
Zvolené zadání: **B — Sklad pro malý e-shop**.

> Tento soubor je **jediný zdroj pravdy** o projektu: zadání, architektura, datový model,
> rozhodnutí, otevřené otázky, změny a stav. Pravidla spolupráce s AI agentem jsou
> v [AGENTS.md](AGENTS.md).

**Stav:** funkční požadavky F1–F8 a pravidla R1–R4 jsou implementované a otestované (108 testů),
klíčová pravidla hlídá i databáze (I23), testy běží v GitHub Actions při každém push (I24).
PDF dokumentace je v [docs/dokumentace.pdf](docs/dokumentace.pdf) (M6). Zbývá: doplnit studijní obor na
titulní stranu, zkontrolovat protokol o zacyklení a přiznání práce s AI.

---

## Obsah

1. [Zadání](#1-zadání)
2. [Povinné minimum předmětu](#2-povinné-minimum-předmětu)
3. [Architektura](#3-architektura)
4. [Datový model](#4-datový-model)
5. [Klíčové procesy](#5-klíčové-procesy)
6. [Rozhraní (API / UI)](#6-rozhraní-api--ui)
7. [K rozhodnutí](#7-k-rozhodnutí)
8. [Rozhodnutí](#8-rozhodnutí)
9. [Testy](#9-testy)
10. [Spuštění](#10-spuštění)
11. [Struktura repozitáře](#11-struktura-repozitáře)
12. [Termíny](#12-termíny)
13. [Změny požadavků a historie](#13-změny-požadavků-a-historie)

---

## 1. Zadání

**Klient:** Petr Doležal, Dřevěnka s.r.o. — prodej dřevěných hraček, 10 let na trhu, tržby rostou.

**Dnes:** jeden Excel (~400 položek) otevřený na třech počítačích. Dva sklady: **Hradec**
(hlavní) a **Třebechovice** (garáž, sezónní zboží). Objednávky chodí z e-shopu e-mailem
a ručně se přepisují. Dvakrát měsíčně se prodá něco, co není skladem.

### 1.1 Co klient chce (funkční požadavky — musí být hotové)

| # | Požadavek | Poznámka k návrhu |
|---|-----------|-------------------|
| F1 | Produkty a kategorie: název, kód, popis, nákupní a prodejní cena. Produkt ve více kategoriích naráz. | **Vazba M:N** produkt ↔ kategorie |
| F2 | Zásoby po skladech: u produktu vidět stav v Hradci a v garáži. | stav per (produkt, sklad) |
| F3 | Objednávky: zákazník, datum, stav, více položek; u položky množství a prodejní cena. | **Vazba M:N** objednávka ↔ produkt přes položku |
| F4 | Odmítnutí objednávky, na kterou nejsou zásoby. | hlavní důvod projektu |
| F5 | Dohledání pohybu: u každého výdeje vidět, ze kterého skladu se vydalo. | evidence pohybů |
| F6 | Přesun mezi sklady (garáž → Hradec). | pohyb typu převod |
| F7 | Minimální zásoba a seznam „co doobjednat“, ideálně na úvodní stránce. | dashboard |
| F8 | Obrat po kategoriích za měsíc. | report |

### 1.2 Na čem klient trvá (obchodní pravidla — vynucuje aplikace)

| # | Pravidlo | Jak se vynutí (návrh) |
|---|----------|-----------------------|
| R1 | Vydat víc, než je na skladě, nesmí jít. | kontrola v aplikační logice + `CHECK (on_hand >= 0)` v DB + zámek řádku stavu |
| R2 | Cena v odeslané objednávce se zpětně nemění při změně ceníku. | cena se kopíruje do položky objednávky (snapshot) |
| R3 | Každá změna stavu zásob musí být dohledatelná („proč 17 a ne 20“). | append-only tabulka pohybů; stav se mění **jen** zápisem pohybu |
| R4 | Zákazník se nemaže (reklamace). | žádný DELETE; pouze deaktivace |

### 1.3 Co klient prohodí mimochodem (zvážit, nemusí se splnit)

- „Poštovné řešit nemusíme, to počítá e-shop.“ → mimo rozsah.
- „Ať to jde používat i z mobilu.“ → responzivní UI (levné, pokud se zvolí vhodný framework).
- „Faktury zatím ne, ale jednou určitě.“ → nedělat, ale návrh objednávky nezavřít (snapshot cen, zákazník se nemaže).
- „Nejradši bych to měl barevně, ať vidím, co hoří.“ → barevné zvýraznění stavu zásob (pod minimem / nula).

### 1.4 Co klient nemá dořešené

Všechny body jsou rozhodnuty — viz [8.1 Body ze zadání](#81-body-ze-zadání).

**Kde se návrh láme** (podle vyučujícího): *okamžik odečtení zásoby a dohledatelnost pohybů.*

---

## 2. Povinné minimum předmětu

| # | Požadavek | Jak ho splníme | Stav |
|---|-----------|----------------|------|
| M1 | Tři vrstvy, závislosti jen jedním směrem; žádné SQL v obsluze endpointu | balíčky `web` → `service` → `persistence`, hlídá `ArchitectureTest` (kap. 3) | ☑ |
| M2 | Relační DB v Dockeru, schéma ve verzovaných migracích, ≥ 5 entit, ≥ 1 vazba M:N | PostgreSQL 16 + Flyway; 13 tabulek, M:N produkt↔kategorie a objednávka↔produkt (kap. 4) | ☑ |
| M3 | Jednotkové testy aplikační logiky + ≥ 1 integrační test proti DB | 67 jednotkových, 37 integračních (Testcontainers), 4 ArchUnit (kap. 9) | ☑ |
| M4 | `docker compose up` a aplikace běží, bez nepopsaných ručních kroků | kap. 10 | ☑ |
| M5 | Průběžné commity a pushe na GitHub | repozitář na GitHubu, CI v GitHub Actions (I24) | ☑ |
| M6 | Technická dokumentace (PDF v `docs/`, 8–15 stran) | `docs/dokumentace.pdf`, 15 stran (I32), a vyplněná šablona vyučujícího `docs/PPRO-dokumentace-sablona-v1.docx`; chybí jen studijní obor na titulní straně | ☐ |

**Technická dokumentace (`docs/*.pdf`) musí obsahovat:** titulní stranu (název, zadání, autor,
obor, akademický rok) · úvod · datový model (ER diagram s jasně vyznačenou M:N, popis entit) ·
architekturu (tři vrstvy, jak je zajištěn směr závislostí) · technologie (1 věta proč) ·
spuštění (prerekvizity, kroky, adresy, testovací přihlašovací údaje) · testy · **protokol
o zacyklení** (1 strana, konkrétní selhání agenta) · **přiznání práce s AI**.

**Zakázáno v repozitáři:** reálná osobní data · cokoli z práce/stáže · přihlašovací údaje
(jen proměnné prostředí, `.env` v `.gitignore`).

---

## 3. Architektura

### 3.1 Vrstvy

```
┌────────────────────────────────────────────────────────────┐
│ Prezentační vrstva  (web / REST controllery, DTO, validace │
│                      vstupu, mapování na view)             │
└──────────────────────────────┬─────────────────────────────┘
                               │ volá jen služby
┌──────────────────────────────▼─────────────────────────────┐
│ Aplikační vrstva    (služby = use-casy, doménová pravidla, │
│                      transakce, doménové výjimky)          │
└──────────────────────────────┬─────────────────────────────┘
                               │ volá jen repozitáře (rozhraní)
┌──────────────────────────────▼─────────────────────────────┐
│ Perzistentní vrstva (repozitáře, entity/ORM mapování,      │
│                      dotazy pro reporty)                   │
└──────────────────────────────┬─────────────────────────────┘
                               ▼
                       PostgreSQL (Docker)
```

**Pravidla:**

- Controller nikdy nesahá na repozitář ani nepíše SQL; volá pouze aplikační službu.
- Aplikační vrstva nezná HTTP (žádné request/response objekty, žádné stavové kódy).
- Perzistentní vrstva neobsahuje obchodní pravidla (kromě DB constraintů jako pojistky).
- Transakční hranice je na metodě aplikační služby (např. `confirmOrder`, `shipOrder`, `transfer`).
- Doménové chyby (např. `InsufficientStockException`) vznikají v aplikační vrstvě
  a prezentační vrstva je převádí na odpověď (HTTP 409 / hláška v UI).

**Jak se směr závislostí ověří** (pro dokumentaci): oddělené balíčky `web` / `service` /
`persistence` (příp. `domain`) + automatický architektonický test (např. ArchUnit v Javě),
který selže, pokud `persistence` importuje `service`/`web` nebo `web` importuje `persistence`.

### 3.2 Technologie (rozhodnuto — viz T1–T7)

| Oblast | Volba | Proč | Alternativa |
|--------|-------|------|-------------|
| Jazyk / framework | Java 25 + Spring Boot 3.5 | vrstvení, DI, transakce a validace „z krabice“; projekt je v IntelliJ | Kotlin + Spring, Python + FastAPI/Django |
| Build | Maven | rozšířený, jednoduchý pro výuku | Gradle |
| DB | PostgreSQL 16 | robustní, `CHECK` constrainty, řádkové zámky | MySQL/MariaDB |
| Migrace | Flyway | čisté verzované SQL skripty | Liquibase |
| Perzistence | Spring Data JPA (Hibernate) + nativní dotazy pro reporty | méně boilerplate | jOOQ / JdbcTemplate |
| UI | Thymeleaf + Bootstrap (server-side, responzivní) | jeden projekt, žádný build frontendu, mobil zdarma | REST API + React/Vue SPA |
| Testy | JUnit 5, Mockito, Testcontainers, ArchUnit | jednotkové, integrační proti reálnému PostgreSQL, kontrola vrstev | H2 (horší — jiné SQL) |
| Běh | Docker Compose (app + db) | požadavek M4 | — |

---

## 4. Datový model

### 4.1 Entity

| Entita | Klíčové atributy | Poznámka |
|--------|------------------|----------|
| **Category** | id, name (unique), description | kategorie jsou ploché (O11) |
| **Product** | id, code (unique, SKU), name, description, purchase_price, sale_price, min_stock, active | aktuální ceník; `active=false` místo mazání |
| **ProductCategory** | product_id, category_id | **vazba M:N** produkt ↔ kategorie |
| **Warehouse** | id, code (`HK`, `TRB`), name, address, priority | 2 sklady, ale model obecný; `priority` = pořadí při výběru skladu (I4) |
| **StockLevel** | product_id, warehouse_id, on_hand, reserved | aktuální stav; mění se **jen** spolu s pohybem; `CHECK (on_hand >= 0 AND reserved >= 0 AND reserved <= on_hand)`; řádek existuje pro každou dvojici produkt × sklad (I3) |
| **StockMovement** | id, product_id, warehouse_id, type, quantity (±), created_at, reason, order_item_allocation_id?, order_item_id?, transfer_id?, stock_count_id? | **append-only** deník — zdroj pravdy pro dohledatelnost; `ISSUE` → alokace, `RETURN` → položka; znaménko a vazby hlídá `CHECK`, UPDATE/DELETE zakazuje trigger (I2) |
| **Customer** | id, name, email, phone, address, active, created_at | nemaže se (R4) |
| **CustomerOrder** | id, number (unique), customer_id, created_at, status, status_changed_at, shipped_at, note | `ORDER` je klíčové slovo SQL → jiný název tabulky |
| **OrderItem** | id, order_id, product_id, quantity, unit_price, cancelled, returned_quantity | `unit_price` = snapshot ceny (R2); **vazba M:N** objednávka ↔ produkt s atributy; storno položky a vratky (O5, I5) |
| **OrderItemAllocation** | id, order_item_id, warehouse_id, quantity | ze kterého skladu se položka rezervuje/vydává (F5, O1) |
| **StockTransfer** | id, from_warehouse_id, to_warehouse_id, created_at, note | přesun (F6); řádky přesunu = dvojice pohybů `TRANSFER_OUT`/`TRANSFER_IN` (I6) |
| **StockCount** + **StockCountLine** | id, warehouse_id, created_at, note; řádky: product_id, expected, counted | inventura (O3) |
| **OrderStatusHistory** | order_id, from_status, to_status, changed_at, note | audit změn stavu objednávky |

Minimum (≥ 5 entit, ≥ 1 M:N) je splněno s rezervou. Schéma: `src/main/resources/db/migration/V1__schema.sql`.

### 4.2 Typy pohybů (`StockMovement.type`)

| Typ | Znaménko | Kdy |
|-----|----------|-----|
| `RECEIPT` | + | příjem zboží od dodavatele |
| `ISSUE` | − | expedice objednávky (váže se na `OrderItemAllocation`) |
| `TRANSFER_OUT` / `TRANSFER_IN` | − / + | přesun mezi sklady (stejné `transfer_id`) |
| `ADJUSTMENT` | ± | inventurní rozdíl, poškození, ztráta — povinný `reason` |
| `RETURN` | + | vrácení zboží zákazníkem (reklamace) |

Rezervace (`reserved`) se pohybem **nemění fyzický stav**; zda se rezervace také logují,
je součást rozhodnutí O2.

### 4.3 ER diagram

```mermaid
erDiagram
    CATEGORY ||--o{ PRODUCT_CATEGORY : ""
    PRODUCT  ||--o{ PRODUCT_CATEGORY : ""
    PRODUCT  ||--o{ STOCK_LEVEL : ""
    WAREHOUSE ||--o{ STOCK_LEVEL : ""
    PRODUCT  ||--o{ STOCK_MOVEMENT : ""
    WAREHOUSE ||--o{ STOCK_MOVEMENT : ""
    CUSTOMER ||--o{ CUSTOMER_ORDER : places
    CUSTOMER_ORDER ||--|{ ORDER_ITEM : contains
    PRODUCT  ||--o{ ORDER_ITEM : ""
    ORDER_ITEM ||--|{ ORDER_ITEM_ALLOCATION : "allocated from"
    WAREHOUSE ||--o{ ORDER_ITEM_ALLOCATION : ""
    ORDER_ITEM_ALLOCATION ||--o{ STOCK_MOVEMENT : "issued by"
    STOCK_TRANSFER ||--|{ STOCK_MOVEMENT : "generates"
    WAREHOUSE ||--o{ STOCK_TRANSFER : "from / to"
    ORDER_ITEM ||--o{ STOCK_MOVEMENT : "returned by"
    WAREHOUSE ||--o{ STOCK_COUNT : ""
    STOCK_COUNT ||--|{ STOCK_COUNT_LINE : contains
    PRODUCT ||--o{ STOCK_COUNT_LINE : ""
    STOCK_COUNT ||--o{ STOCK_MOVEMENT : "adjusts"
    CUSTOMER_ORDER ||--o{ ORDER_STATUS_HISTORY : ""
```

### 4.4 Invarianty

- `StockLevel.on_hand == SUM(StockMovement.quantity)` pro daný (produkt, sklad) — ověřitelné
  dotazem / testem; stav i pohyb se zapisují v **jedné transakci**.
- `StockLevel.on_hand >= 0` a `StockLevel.reserved <= StockLevel.on_hand` (podle O2/O3).
- Součet `OrderItemAllocation.quantity` = `OrderItem.quantity`.
- Souběh: při změně stavu se řádek `StockLevel` zamyká (`SELECT … FOR UPDATE` nebo optimistický
  `version`), aby dvě souběžné objednávky nevydaly stejný kus.

---

## 5. Klíčové procesy

### 5.1 Životní cyklus objednávky (návrh, závisí na O2 a O5)

```mermaid
stateDiagram-v2
    [*] --> NEW : založení
    NEW --> CONFIRMED : potvrzení\n(kontrola dostupnosti + rezervace)
    NEW --> REJECTED : nedostatek zásob
    NEW --> CANCELLED : storno před potvrzením
    CONFIRMED --> PAID : zaplaceno
    CONFIRMED --> CANCELLED : storno\n(uvolnění rezervace)
    PAID --> SHIPPED : expedice\n(ISSUE pohyby, odečet on_hand)
    PAID --> CANCELLED : storno\n(uvolnění rezervace)
    SHIPPED --> [*]
    CANCELLED --> [*]
    REJECTED --> [*]
```

- **Dostupné množství** = `on_hand − reserved` (navrhovaná varianta O2).
- **Potvrzení:** pro každou položku se vybere sklad (pravidlo podle O1), zkontroluje se
  dostupnost; pokud kterákoli položka nevyjde, objednávka je **odmítnuta celá** a nic se nerezervuje.
- **Expedice:** pro každou alokaci vznikne pohyb `ISSUE`; `on_hand` i `reserved` se sníží.
- **Storno:** rezervace se uvolní; po expedici už jen přes vrácení (`RETURN`).

### 5.2 Přesun mezi sklady

Jedna transakce: kontrola dostupnosti ve zdrojovém skladu → `TRANSFER_OUT` (−) a `TRANSFER_IN` (+)
se stejným `transfer_id` → aktualizace obou `StockLevel`.

### 5.3 Inventura / korekce (závisí na O3)

Zadá se napočítaný stav → systém spočítá rozdíl proti `on_hand` → zapíše `ADJUSTMENT` s důvodem.
Tím se „garáž, kde stav nikdy nesedí“ srovná dohledatelně, bez záporné zásoby.

### 5.4 Reporty

- **Pod minimem:** produkty, kde `SUM(on_hand)` (nebo dostupné) < `min_stock` → úvodní stránka, barevně.
- **Obrat po kategoriích za měsíc:** součet `quantity × unit_price` z expedovaných položek
  (podle data expedice nebo objednávky — viz O8), seskupeno podle kategorie (pozor na M:N — O7).
- **Historie produktu:** chronologický výpis pohybů produktu napříč sklady („kde je ta káča“).

---

## 6. Rozhraní (API / UI)

Server-side UI (Thymeleaf + Bootstrap, T3), vše za přihlášením (O9). Responzivní — funguje i na mobilu.
Na desktopu postranní menu (Provoz / Katalog / Reporty), na mobilu horní lišta s výsuvným menu.

**Barevný kód** („ať vidím, co hoří“, I26) — barvy jsou vyhrazené jen pro stav, nikde jako ozdoba:
červená = není skladem, žlutá = pod minimem, zelená = v pořádku / expedováno, modrá = akce.
Řádky tabulek, které hoří, mají barevný proužek vlevo a podklad; u „co doobjednat“ ukazuje pruh,
kolik z minimální zásoby je dostupné.

| Oblast | Adresa | Funkce |
|--------|--------|--------|
| Přehled | `/` | počty „není skladem“ / „pod minimem“, počty objednávek k vyřízení (k potvrzení / čeká na platbu / k expedici), „co doobjednat“ barevně s pruhem dostupné / minimum (F7), poslední objednávky, rychlé akce |
| Produkty | `/products`, `/products/{id}` | seznam s filtrem podle kategorie a textu, detail se stavem po skladech (F2) a historií pohybů, založení / úprava / deaktivace, přiřazení do více kategorií (F1) |
| Kategorie | `/categories` | přidání, úprava, smazání prázdné kategorie |
| Sklady | `/stock` | matice produkt × sklad (skladem / rezervováno) |
| Příjem | `/stock/receipt` | pohyb `RECEIPT` |
| Přesun | `/stock/transfer` | přesun mezi sklady (F6) |
| Inventura | `/stock/count` | napočítané množství → korekce `ADJUSTMENT` s důvodem (O3) |
| Pohyby | `/stock/movements` | deník pohybů s filtrem produkt (i neaktivní) / sklad / typ / období, po 100 na stránku, odkaz na doklad (F5, R3) |
| Zákazníci | `/customers`, `/customers/{id}` | seznam, detail s objednávkami, úprava, deaktivace (R4) |
| Objednávky | `/orders`, `/orders/{id}` | seznam s hledáním (číslo, zákazník, poznámka), filtrem stavu a částkou, po 50 na stránku; založení, položky, potvrzení (rezervace / odmítnutí, F4), zaplacení, expedice, storno celé objednávky i položky, vratka; alokace po skladech a historie stavů; u nové objednávky upozornění na chybějící zboží (I33) a výběr produktu našeptávačem podle kódu nebo názvu (I37), u odmítnuté „Založit znovu“ (I34) |
| Vychystávací list | `/orders/{id}/picking` | co vzít ze kterého skladu, k vytištění (I35) |
| Obrat | `/reports/turnover?month=2026-11` | obrat po kategoriích za měsíc (F8), vratky přijaté v měsíci zvlášť (I36) |

---

## 7. K rozhodnutí

Každý bod má návrh; po rozhodnutí se přesune do [8. Rozhodnutí](#8-rozhodnutí) (1–2 věty: jak a proč).

Body ze zadání (O1–O5), z návrhu (O6–O13) i technické (T1–T7) byly rozhodnuty 2026-12-01, viz kap. 8. O14 (vratky v obratu, otevřeno 2026-12-04) řeší I36. Teď není otevřené nic.

---

## 8. Rozhodnutí

Formát záznamu: **Kód — Téma** (datum): rozhodnutí v 1–2 větách. Proč.

### 8.1 Body ze zadání

> **O1 — Objednávka ze dvou skladů** (2026-12-01): Model umí rozdělit položku mezi sklady
> (`OrderItemAllocation`). Výchozí pravidlo: celá objednávka z Hradce; když nejde, z jednoho
> skladu, kde je vše; teprve nakonec rozdělit. Změna názoru klienta = změna pravidla, ne schématu.

> **O2 — Kdy se odečítá zásoba** (2026-12-01): Dostupné = `on_hand − reserved`; rezervace při
> potvrzení objednávky, fyzický odečet (`ISSUE`) až při expedici. Odpovídá realitě (zboží leží
> ve skladu, dokud se nezabalí) a brání prodeji téhož kusu dvakrát.

> **O3 — Záporný stav** (2026-12-01): Zakázán; `on_hand >= 0` vynucuje aplikace i DB `CHECK`.
> Nesoulad se řeší inventurou, která zapíše `ADJUSTMENT` s rozdílem a důvodem.

> **O4 — Varianty produktu** (2026-12-01): Varianta (barva) je samostatný produkt s vlastním
> kódem a zásobou, protože zásoba se vede na konkrétní barvu. Volitelně skupina produktů
> (`product_group_id`) pro zobrazení pohromadě.

> **O5 — Změna objednávky po zaplacení** (2026-12-01): Lze jen stornovat položku nebo celou
> objednávku (uvolní rezervaci, zapíše se do historie stavu); přidání = nová objednávka.
> Po expedici jen vratka (`RETURN`). Jednoduché a dohledatelné.

### 8.2 Body z návrhu

> **O6 — Vstup objednávek** (2026-12-01): Ruční zadání v UI; import / API pro e-shop mimo rozsah
> (REST endpoint případně jako bonus).

> **O7 — Obrat při M:N kategoriích** (2026-12-01): Produkt se započítá do každé své kategorie;
> report uvádí, že součet kategorií ≠ celkový obrat, a celkový obrat zobrazuje zvlášť.

> **O8 — Datum pro obrat** (2026-12-01): Podle data expedice, jen objednávky ve stavu `SHIPPED` —
> tehdy je prodej skutečně realizován.

> **O9 — Přihlašování** (2026-12-01): Jednoduché přihlášení se dvěma účty (admin, sklad),
> hesla z proměnných prostředí; bez rozlišení oprávnění, dokud nevznikne požadavek.

> **O10 — Příjem zboží** (2026-12-01): Jen pohyb `RECEIPT` s poznámkou; evidence dodavatelů
> a příjemek mimo rozsah.

> **O11 — Hierarchie kategorií** (2026-12-01): Ploché kategorie — klient je používá spíš jako
> štítky („pro batolata“, „dárky do 500 Kč“).

> **O12 — Deaktivace produktu** (2026-12-01): Produkt se nemaže (má historii pohybů), jen
> `active=false`; neaktivní produkt nelze přidat do nové objednávky.

> **O13 — Logování rezervací** (2026-12-01): Rezervace se nezapisují do `StockMovement`
> (ten eviduje jen fyzický stav); jsou dohledatelné přes alokace a historii stavu objednávky.

### 8.3 Technická rozhodnutí

> **T1 — Jazyk a framework** (2026-12-01): Java 25 (LTS) + Spring Boot 3.5. Java 25 odpovídá
> lokálnímu JDK a projektu v IntelliJ (původní návrh byl Java 21); Spring Boot 3.5 Javu 25
> podporuje.

> **T2 — Build** (2026-12-01): Maven přes Maven wrapper (`mvnw`), takže Maven není nutné
> instalovat; image se buildí v Dockeru.

> **T3 — Rozhraní** (2026-12-01): Server-side Thymeleaf + Bootstrap — méně práce, responzivní
> (mobil), REST lze přidat později.

> **T4 — Databáze a migrace** (2026-12-01): PostgreSQL 16 + Flyway (verzované SQL skripty).

> **T5 — Souběh** (2026-12-01, rozšířeno 2026-12-04): Pesimistický zámek řádků `StockLevel`
> (`SELECT … FOR UPDATE`) v transakci služby — jednodušší vysvětlit, uživatelů je málo. Doplněno:
> každá změna objednávky nejdřív zamkne její řádek (jinak šlo dvojklikem objednávku potvrdit / expedovat
> dvakrát a zarezervovat / vydat zboží dvakrát); pořadí zámků je vždy objednávka → stav zásob.
> Úprava a (de)aktivace produktu, zákazníka a kategorie zamyká jejich řádek `FOR UPDATE`; přidání
> produktu do objednávky, příjem a přesun drží na produktu `FOR SHARE`, založení objednávky na
> zákazníkovi `FOR SHARE` — deaktivace tak nemůže proběhnout „mezi“ kontrolou a zápisem.

> **T6 — Testovací data** (2026-12-01): Syntetická data ve Flyway migraci (2 sklady, ~20 produktů,
> kategorie, zákazníci).

> **T7 — Jazyk** (2026-12-01): Kód anglicky, UI česky.

### 8.4 Rozhodnutí z implementace

> **I1 — Demo data odděleně** (2026-12-01): Syntetická data jsou v `db/demo/V1_1__demo_data.sql`,
> které aplikace načítá spolu s `db/migration`; integrační testy používají jen `db/migration`,
> aby začínaly s prázdnou DB. Počáteční stavy jsou zapsány jako pohyby `RECEIPT`, takže invariant
> `on_hand = SUM(pohyby)` platí od začátku.

> **I2 — Pojistky v DB** (2026-12-01): Trigger zakazuje UPDATE/DELETE v `stock_movement` (R3)
> a DELETE v `customer` (R4) a `product` (O12). `CHECK` hlídá znaménko pohybu podle typu,
> povinné vazby (`ISSUE` → alokace, přesun → `transfer_id`) a povinný důvod u `ADJUSTMENT`.
> Aplikace pravidla kontroluje sama; DB je poslední pojistka.

> **I3 — StockLevel bez `version`** (2026-12-01): Při pesimistickém zámku (T5) není optimistická
> verze potřeba. Řádek stavu existuje pro každou dvojici produkt × sklad (vzniká při založení
> produktu / skladu), takže je vždy co zamknout.

> **I4 — Priorita skladu** (2026-12-01): `warehouse.priority` (nižší = preferovaný; Hradec 1,
> Třebechovice 2) určuje pořadí v pravidle O1, místo natvrdo zapsaného kódu skladu.

> **I5 — Storno položky a vratky** (2026-12-01): `order_item.cancelled` (O5) a
> `order_item.returned_quantity`; vratka zapíše pohyb `RETURN` navázaný na položku.
> `customer_order.shipped_at` slouží reportu obratu (O8).

> **I6 — Přesun bez tabulky řádků** (2026-12-01): Řádky přesunu jsou přímo dvojice pohybů se
> stejným `transfer_id`; samostatná tabulka řádků by jen duplikovala data.

> **I7 — Skupina variant neimplementována** (2026-12-01): Volitelná `product_group_id` z O4 se
> nedělá; varianty jsou samostatné produkty s podobným kódem (`KAC-CER`, `KAC-MOD` …).

> **I8 — Balíček `domain` je sdílený** (2026-12-01): Entity, enumy, doménové výjimky a read-modely
> reportů (`domain.report`) smí používat všechny vrstvy; směr závislostí platí pro
> `web → service → persistence`. Repozitáře vracejí read-modely z `domain.report`, takže prezentační
> vrstva nikdy nepotřebuje typ z `persistence`. Doménové invarianty (nezáporný stav, povolené
> přechody stavů objednávky, znaménko pohybu) hlídají přímo entity.

> **I9 — Čas** (2026-12-01): Aplikace běží v zóně `Europe/Prague`, časy se ukládají jako
> `TIMESTAMPTZ` a čtou jako `OffsetDateTime`. Služby berou čas z beanu `Clock`, aby šel v testech
> zafixovat.

> **I10 — Odmítnutí je konečné** (2026-12-01): Když potvrzení nevyjde, objednávka přejde do
> `REJECTED` (s výpisem chybějícího zboží v historii) a nic se nerezervuje. Služba to vrací jako
> výsledek, ne výjimku, aby se stav uložil. Po naskladnění se zakládá nová objednávka.

> **I11 — Storno nové objednávky** (2026-12-01): Doplněn přechod `NEW → CANCELLED` (zákazník se
> rozmyslí před potvrzením); v diagramu 5.1 chyběl.

> **I12 — Položky a ceny** (2026-12-01): Prodejní cena položky se předvyplní z ceníku, ale jde ji při
> přidání ručně změnit (sleva); pak je neměnná (R2). Položky lze přidávat / odebírat jen ve stavu
> `NEW`. Stejný produkt může být na více řádcích — dostupnost se kontroluje za součet.

> **I13 — Inventura vs. rezervace** (2026-12-01): Inventura nemůže snížit stav pod rezervované
> množství; nejdřív je nutné stornovat dotčené objednávky. Jinak by vznikla rezervace bez zboží.
> Inventura vyžaduje poznámku, která se propíše do důvodu korekce.

> **I14 — Obrat a vratky** (2026-12-01): Report obratu počítá expedované nestornované položky;
> vratky se od obratu neodečítají (jsou výjimečné a dohledatelné v pohybech `RETURN`).

> **I15 — Záznamy v historii objednávky** (2026-12-01): Storno položky a vratka se zapisují do
> historie stavů jako poznámka se stejným stavem „z“ i „do“; historie je tak úplný audit.

> **I16 — Mazání kategorie** (2026-12-01): Smazat lze jen kategorii bez produktů, aby se zpětně
> nezměnil report obratu.

> **I17 — Účty a hesla** (2026-12-01): Účty `admin` a `sklad` (Spring Security, formulářové přihlášení,
> CSRF zapnuté). Hesla jen z `APP_ADMIN_PASSWORD` / `APP_WAREHOUSE_PASSWORD`; bez nich aplikace
> nenaběhne. Testovací hesla jsou v `.env.example`.

> **I18 — Bootstrap z CDN** (2026-12-01): Bootstrap 5.3.3 se načítá z jsDelivr (pevná verze) — žádný
> build frontendu. Bez internetu UI funguje, jen bez stylů. Od I26 se stejně načítají i Bootstrap Icons
> 1.11.3 (jsDelivr) a písma z Google Fonts; bez nich se použije systémové písmo.

> **I19 — Chyby v UI** (2026-12-01): Akce z formulářů zachytí doménovou výjimku a zobrazí hlášku po
> redirectu (odmítnutí objednávky i s výpisem chybějícího zboží). Ostatní doménové chyby převádí
> `WebErrorHandler` na chybovou stránku (404 neexistující záznam, 409 porušené pravidlo).

> **I20 — Přesun v UI po jednom produktu** (2026-12-01): Formulář přesouvá jeden produkt; služba
> `StockService.transfer` umí víc řádků v jednom přesunu, UI lze rozšířit bez změny logiky.

> **I21 — „Co doobjednat“** (2026-12-01): Porovnává se dostupné množství (skladem − rezervováno, součet
> přes sklady) s `min_stock`. Červeně = nic dostupného, žlutě = pod minimem; stejné barvy v seznamu
> produktů a přehledu skladů. Sloupec „doobjednat“ = minimum − dostupné.

> **I22 — Integrační testy** (2026-12-01): Testcontainers spouští `postgres:16-alpine` (stejná verze
> jako v Compose), jeden kontejner pro všechny testy, schéma z Flyway bez demo dat; před každým testem
> `TRUNCATE`. Testy proto vyžadují běžící Docker. Souběh se testuje dvěma vlákny, která potvrzují
> objednávky o poslední kus.

> **I23 — Pravda v databázi** (2026-12-04): Migrace `V2__db_integrity.sql` přenáší klíčová pravidla do DB,
> aby platila i při souběhu a při zápisu mimo aplikaci; aplikace je dál kontroluje kvůli srozumitelným
> hláškám. (1) Unikátní kód produktu a název kategorie bez ohledu na velikost písmen (index na `lower()`;
> služba převede porušení na doménovou chybu). (2) Trigger povolí jen přechody stavu objednávky z kap. 5.1
> a nedovolí změnit číslo, zákazníka a datum založení. (3) Položky objednávky lze přidat / odebrat jen ve
> stavu `NEW`; produkt, množství a cena jsou neměnné (R2), storno položky je nevratné, vrácené množství jen
> roste. (4) Odložený (`DEFERRABLE INITIALLY DEFERRED`) trigger při `COMMIT` ověří u každého změněného
> `stock_level`, že `on_hand = SUM(pohyby)` a `reserved = SUM(alokace aktivních položek potvrzených /
> zaplacených objednávek)` (kap. 4.4). Kontrola běží jen při změně `stock_level` — aplikace ho mění vždy
> spolu s pohyby a alokacemi. Demo data (`V1_1`, `V1_2`) se nahrávají před `V2` a konzistenci si udržují
> sama; ověřuje to `DemoDataIntegrationTest`.

> **I24 — CI** (2026-12-04): GitHub Actions (`.github/workflows/ci.yml`) při každém push a PR spustí
> `./mvnw verify` na Temurin JDK 25 (všechny testy včetně Testcontainers — Docker je na `ubuntu-latest`)
> a zkusí sestavit Docker image. `mvnw` má v gitu příznak spustitelnosti.

> **I25 — Další demo data** (2026-12-04): `db/demo/V1_2__more_demo_data.sql` přidává 3 kategorie,
> 12 produktů, 6 zákazníků (1 neaktivní) a objednávky ve všech stavech — rozdělenou alokaci mezi sklady,
> storno položky, odmítnutí, storno objednávky, vratku — dále přesun, inventuru s korekcí a obrat za
> říjen–prosinec 2026. Vše syntetické (`example.com`).

> **I26 — Vzhled UI** (2026-12-04): Vlastní vzhled nad Bootstrapem jen přes CSS proměnné v
> `static/css/app.css` (bez buildu frontendu, T3 platí). Motiv: bělený buk a lakové barvy hraček, které
> slouží výhradně jako signál stavu (viz kap. 6). Písma Bricolage Grotesque (nadpisy) a IBM Plex Sans
> (text, zarovnané číslice). Třídy pro barvy štítků a šířku pruhu „dostupné / minimum“ vrací pomocník
> `web/Ui` (`statusBadge`, `alertBadge`, `meterPercent`, `meterClass`).

> **I27 — Meze vstupů** (2026-12-16): Stav skladu i množství na položce je nejvýše 1 000 000 ks
> (`StockLevel.MAX_QUANTITY`), cena položky má nejvýše 2 desetinná místa a název kategorie 100 znaků. Dřív
> takový vstup přetekl nebo ho odmítla až DB a uživatel viděl chybu 500. Chybějící nebo nečitelný parametr
> vrací `WebErrorHandler` jako 400 s vysvětlením, nulový znak odmítne `HttpFirewall`.

> **I28 — Inventura a změna stavu během počítání** (2026-12-16): Formulář posílá i stav, který uživatel při
> počítání viděl. Když se mezitím změnil (např. expedice), inventura se odmítne, jinak by korekce vrátila do
> evidence už vydané zboží. Hláška vypíše všechny změněné produkty. Po chybě zůstanou vyplněné hodnoty ve
> formuláři (stejně u příjmu a přesunu), jen u změněných produktů se pole vyprázdní — druhé uložení by jinak
> staré číslo zapsalo.

> **I29 — České řazení** (2026-12-16): `V3__czech_collation.sql` nastavuje názvům produktů, kategorií
> a zákazníků ICU collation `cs-x-icu`. Image `postgres:16-alpine` jinak řadí po bajtech („Šachy“ až za
> „Xylofon“, „Káča“ za „Kuchyňka“).

> **I30 — Stránkování a částky v seznamech** (2026-12-16): Seznam objednávek a deník pohybů se stránkují
> (dřív se starší záznamy nad 500 nedaly zobrazit). Prezentační vrstva dostává vlastní `PageResult`, protože
> na Spring Data záviset nesmí. Částku objednávky počítá DB v dotazu na `OrderSummary`. Číslo stránky má strop
> a znaky `%` a `_` se při hledání berou doslova (`SearchText`).

> **I31 — Provoz kontejnerů** (2026-12-16): Aplikace v kontejneru neběží jako root, port databáze je
> dostupný jen z `127.0.0.1` a `.dockerignore` nepustí do build kontextu `.env`.

> **I32 — Dokumentace** (2026-12-16): Zdroj je `docs/dokumentace.html` (obrázky v `docs/img/`), PDF z něj
> vznikne tiskem v Chrome (Uložit jako PDF, bez záhlaví a zápatí). Žádný další nástroj není potřeba.
> Screenshoty jsou z čistých demo dat (1280 px, česká lokalizace prohlížeče). Vedle PDF je v `docs/`
> šablona vyučujícího (`PPRO-dokumentace-sablona-v1.docx`) s vyplněným popisem řešení a rozhodnutími
> R1–R14; oddíl změn požadovaných klientem zůstává prázdný, dokud klient s nějakou nepřijde.

> **I33 — Upozornění před odmítnutím** (2026-12-16): Odmítnutí je konečné (I10), proto detail nové objednávky
> předem ukáže, co chybí, a potvrzení se ještě zeptá. Je to jen informace bez zámku; závazně rozhodne až
> potvrzení.

> **I34 — Založit znovu odmítnutou** (2026-12-16): Z odmítnuté objednávky jde založit nová se stejným
> zákazníkem, poznámkou, položkami a původními cenami (za ty si zákazník objednal). Původní objednávka se
> nemění, vazba je v historii nové. Neaktivní produkt nebo zákazník založení zastaví s hláškou.

> **I35 — Vychystávací list** (2026-12-16): Stránka k vytištění pro potvrzenou nebo zaplacenou objednávku vypíše
> alokace po skladech, aby bylo při balení jasné, co je v Hradci a co v garáži (F5). Nic nemění.

> **I36 — Vratky v reportu** (2026-12-16, řeší O14): Definice obratu zůstává (I14), takže se uzavřený měsíc zpětně
> nemění. Report navíc ukáže vratky přijaté v daném měsíci (podle pohybu `RETURN`, v cenách z objednávky)
> a obrat po jejich odečtení. Po kategoriích se vratky nerozpadají.

> **I37 — Našeptávač produktu v objednávce** (2026-12-18, změna od klienta): Rozbalovací seznam produktů nahradilo
> textové pole s našeptávačem. Hledá podle kódu i názvu bez ohledu na diakritiku, produkty s kódem začínajícím
> hledaným textem jsou nahoře, u každého je cena a dostupné kusy v barvě stavu (I26). Ovládá se i klávesnicí
> a přesně napsaný kód se vybere sám. Seznam vykreslí server a filtruje ho malý skript bez knihovny
> (`static/js/product-picker.js`); pro stovky produktů nepotřebujeme API ani build frontendu. Server dál přijímá
> `productId`, takže služby ani DB se nemění. Nativní `<datalist>` neumí barvy dostupnosti a na iPhonu napovídá špatně.

---

## 9. Testy

| Úroveň | Co | Kde |
|--------|-----|-----|
| Jednotkové (JUnit 5 + Mockito, bez DB) | výběr skladu (O1), potvrzení s dostatkem / nedostatkem zásob, pořadí zámků objednávka → stav, expedice a pohyb `ISSUE`, storno a uvolnění rezervace, storno poslední položky, snapshot ceny, vratka, přesun (i do stejného skladu, neaktivní produkt), příjem nad limit, neuložitelná cena / množství položky, inventura (pod rezervaci, záporná, bez poznámky, změna stavu během počítání i u více produktů), upozornění na chybějící zboží, založení znovu po odmítnutí, vychystávací list, období a hledaný text pro výpisy, katalog (řádky stavu pro všechny sklady, unikátní kód i při souběhu, neexistující kategorie, mazání kategorie pod zámkem), zákazníci, invarianty entit | `AllocationPlannerTest`, `OrderServiceTest`, `StockServiceTest`, `CatalogServiceTest`, `CustomerServiceTest`, `PeriodTest`, `SearchTextTest`, `DomainRulesTest` |
| Jednotkové (prezentační pomocník) | šířka pruhu „dostupné / minimum“ (oříznutí na 0–100 %, nulové minimum), barva pruhu podle stavu | `web/UiTest` |
| Integrační (Testcontainers, PostgreSQL 16) | celý životní cyklus objednávky + invariant `on_hand = SUM(pohyby)`, přesun a inventura, `CHECK` constraint, append-only trigger a zákaz mazání zákazníka, report obratu s M:N kategoriemi a vratkami, **souběh dvou potvrzení o poslední kus**, **dvojité potvrzení / expedice téže objednávky a souběžné přesuny**, pojistky v DB z V2 (přechody stavů, neměnné položky, stav bez pohybu / rezervace bez alokace, unikátní kód), konzistence demo dat, stránky za přihlášením, validace formuláře, průchod objednávky přes UI, našeptávač produktů v nové objednávce, hlášky místo chyby 500 (i pro nesmyslný vstup), zachování vyplněné inventury (kromě změněných produktů), odmítnutá objednávka založená znovu až po vychystání, hledání a stránkování objednávek, české řazení, pohyby neaktivního produktu | `it/StockIntegrationTest`, `it/DatabaseIntegrityIntegrationTest`, `it/DemoDataIntegrationTest`, `it/WebIntegrationTest` |
| Architektonický (ArchUnit) | směr závislostí `web → service → persistence`, nezávislý `domain`, žádný přístup k DB ve `web`, žádné HTTP v `service` | `ArchitectureTest` |

Spuštění (potřebuje JDK 25 a běžící Docker kvůli Testcontainers; Maven se stáhne sám):

```bash
./mvnw verify        # Windows: mvnw.cmd verify
```

Stejný příkaz spouští GitHub Actions při každém push a PR (I24).

---

## 10. Spuštění

**Prerekvizity:** Docker (Docker Desktop) s Compose. Pro vývoj a testy navíc JDK 25.

```bash
cp .env.example .env      # Windows PowerShell: Copy-Item .env.example .env
docker compose up --build
```

- aplikace: <http://localhost:8080>
- databáze: PostgreSQL 16 na `localhost:5432` (údaje v `.env`), dostupná jen z tohoto počítače
- testovací přihlašovací údaje (z `.env.example`, jen syntetické):

  | Uživatel | Heslo |
  |----------|-------|
  | `admin` | `admin-demo` |
  | `sklad` | `sklad-demo` |

Při prvním startu Flyway vytvoří schéma a nahraje syntetická demo data (2 sklady, 32 produktů,
9 kategorií, 10 zákazníků, 14 objednávek ve všech stavech, přesun, inventura, vratka — I25). Od nuly: `docker compose down -v` (smaže i data).

---

## 11. Struktura repozitáře

```
.
├── AGENTS.md                 # pravidla spolupráce s AI
├── README.md                 # jediný zdroj pravdy o projektu
├── docker-compose.yml        # app + PostgreSQL 16
├── Dockerfile                # vícefázový build (Maven → JRE 25)
├── .dockerignore             # co nepatří do build kontextu (I31)
├── .env.example              # vzor proměnných prostředí (bez skutečných hesel)
├── mvnw, mvnw.cmd, .mvn/     # Maven wrapper
├── .github/workflows/ci.yml  # CI: build + testy + Docker image (I24)
├── docs/                     # technická dokumentace: PDF, zdrojové HTML, obrázky a šablona vyučujícího (I32)
└── src/
    ├── main/java/cz/jakl/kppro/
    │   ├── web/              # prezentační vrstva: controllery, formuláře, zabezpečení, chybové stránky
    │   ├── service/          # aplikační vrstva: use-casy, transakce, výběr skladu
    │   ├── domain/           # entity, enumy, doménové výjimky, read-modely reportů (sdílené, I8)
    │   └── persistence/      # Spring Data repozitáře, dotazy pro reporty
    ├── main/resources/
    │   ├── db/migration/     # Flyway schéma (V1), pojistky v DB (V2, I23), české řazení (V3, I29)
    │   ├── db/demo/          # syntetická demo data (V1_1, V1_2; I1, I25)
    │   ├── templates/        # Thymeleaf šablony
    │   └── static/css/       # app.css — vzhled nad Bootstrapem (I26)
    └── test/java/cz/jakl/kppro/
        ├── service/, domain/ # jednotkové testy
        ├── web/              # jednotkový test pomocníka šablon (Ui)
        ├── it/               # integrační testy (Testcontainers)
        └── ArchitectureTest.java
```

---

## 12. Termíny

| Kdy | Co |
|-----|-----|
| 1. týden | žádost o GitHub Student Pack |
| do 2. cvičení | účet pro Antigravity, první commit a push |
| **do 4. cvičení** | **schválené zadání + návrh datového modelu** |
| každý týden | krátký report na cvičení (hotovo / další krok) |
| **31. 12. 2026** | **odevzdání** — pozvánka `dominik.palla@uhk.cz` jako collaborator na GitHubu |

---

## 13. Změny požadavků a historie

Sem se zapisují změny, se kterými přijde klient (vyučující) na cvičení, a jak se na ně reagovalo.

| Datum | Změna / událost | Dopad na návrh |
|-------|-----------------|----------------|
| 2026-10-23 | Založen návrh architektury a seznam bodů k rozhodnutí. | — |
| 2026-12-01 | Schváleny návrhy O1–O13 a T1–T7; Java 21 změněna na Java 25. | kap. 7 a 8, kap. 3.2 |
| 2026-12-01 | Kostra aplikace: Spring Boot 3.5, Dockerfile, Docker Compose (app + PostgreSQL 16), Maven wrapper, `.env.example`. | — |
| 2026-12-01 | Implementace: schéma a demo data, doména, služby, webové UI s přihlášením, testy (jednotkové, integrační, ArchUnit). | rozhodnutí I1–I22 (kap. 8.4); kap. 4.1, 5.1, 6, 9–11 aktualizovány |
| 2026-12-04 | Code review: souběžné akce nad stejnou objednávkou (dvojí rezervace / výdej), `mvnw` bez práva spuštění, přesun do stejného skladu končil chybou 500, matoucí hláška u záporné inventury. Opraveno; doplněny zámky řádků, pojistky v DB, CI, testy a demo data. | T5 rozšířeno, I23–I25; kap. 2, 9–11 |
| 2026-12-04 | Nový vzhled UI: postranní menu, barevný kód stavů (lakové barvy), pruh „dostupné / minimum“ na přehledu, nová přihlašovací stránka, úpravy pro mobil. | I26, I18 doplněno; kap. 2, 6, 9, 11 |
| 2026-12-16 | Revize: pády 500 na krajních vstupech, bajtové řazení názvů, inventura přepisující souběžnou expedici a ztráta vyplněných hodnot po chybě. Opraveno; doplněno hledání, stránkování a částky objednávek, období v deníku, objednávky k vyřízení, zpevnění kontejnerů a technická dokumentace. | I27–I32; kap. 2, 6, 9–11 |
| 2026-12-16 | Druhé review vlastních změn: opakované uložení inventury mohlo přepsat změněný stav, obří číslo stránky, zástupné znaky v hledání. Opraveno; doplněno upozornění na chybějící zboží, založení znovu po odmítnutí, vychystávací list a vratky v reportu obratu. | I33–I36, I28 a I30 doplněny, O14 uzavřeno; kap. 6, 7, 9 |
| 2026-12-18 | Dokumentace: nové screenshoty z demo dat (upozornění na chybějící zboží, vychystávací list, obrat s vratkami, detail produktu), PDF má 15 stran. Vyplněna šablona dokumentace od vyučujícího. | I32 doplněno; kap. 2, 11 |
| 2026-12-18 | Klient: výběr produktu z dlouhého rozbalovacího seznamu je nepohodlný, chce psát kód a aby aplikace napovídala. Nahrazeno našeptávačem. | I37; kap. 2, 6, 9 |
