-- =====================================================================
-- V3: české řazení názvů. Image postgres:16-alpine řadí podle bajtů
-- (Š až za Z, á za z); ICU collation řadí podle češtiny nezávisle na OS.
-- =====================================================================

ALTER TABLE product  ALTER COLUMN name TYPE VARCHAR(200) COLLATE "cs-x-icu";
ALTER TABLE category ALTER COLUMN name TYPE VARCHAR(100) COLLATE "cs-x-icu";
ALTER TABLE customer ALTER COLUMN name TYPE VARCHAR(200) COLLATE "cs-x-icu";
