-- =====================================================================
-- ROMS: V16 Migration - Kitchen Stations for Multi-Station KDS
-- =====================================================================

-- 1. Create kitchen_stations table
CREATE TABLE IF NOT EXISTS kitchen_stations (
    id            BIGSERIAL    PRIMARY KEY,
    name          VARCHAR(100) NOT NULL UNIQUE,
    code          VARCHAR(50)  NOT NULL UNIQUE,
    printer_name  VARCHAR(255),
    is_default    BOOLEAN      NOT NULL DEFAULT FALSE,
    is_active     BOOLEAN      NOT NULL DEFAULT TRUE,
    version       BIGINT       NOT NULL DEFAULT 0,
    created_at    TIMESTAMP    NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMP    NOT NULL DEFAULT NOW()
);

-- Ensure at most one default station at the database level
CREATE UNIQUE INDEX IF NOT EXISTS uq_kitchen_stations_default
    ON kitchen_stations (is_default)
    WHERE is_default = TRUE;

-- 2. Seed default station ("Bếp chính")
INSERT INTO kitchen_stations (name, code, is_default, is_active, version)
SELECT 'Bếp chính', 'MAIN', TRUE, TRUE, 0
WHERE NOT EXISTS (SELECT 1 FROM kitchen_stations WHERE is_default = TRUE);

-- 3. Add nullable station_id to menu_items
ALTER TABLE menu_items
    ADD COLUMN IF NOT EXISTS station_id BIGINT REFERENCES kitchen_stations(id);

-- 4. Add station_id snapshot column to order_items and backfill existing rows
ALTER TABLE order_items
    ADD COLUMN IF NOT EXISTS station_id BIGINT;

UPDATE order_items
SET station_id = (SELECT id FROM kitchen_stations WHERE is_default = TRUE LIMIT 1)
WHERE station_id IS NULL;

ALTER TABLE order_items
    ALTER COLUMN station_id SET NOT NULL;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_order_items_station'
    ) THEN
        ALTER TABLE order_items
            ADD CONSTRAINT fk_order_items_station
            FOREIGN KEY (station_id) REFERENCES kitchen_stations(id);
    END IF;
END $$;

-- 5. Performance indexes (anti-N+1 / fast station filtering)
CREATE INDEX IF NOT EXISTS idx_order_items_station_status ON order_items(station_id, status);
CREATE INDEX IF NOT EXISTS idx_order_items_order_id       ON order_items(order_id);
CREATE INDEX IF NOT EXISTS idx_menu_items_station_id      ON menu_items(station_id);
