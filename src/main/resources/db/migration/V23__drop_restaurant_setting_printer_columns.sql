-- ---------------------------------------------------------------------
-- ROMS: V23 Migration - Move printer & paper size config from DB to localStorage
-- (Keep kitchen_stations.printer_name for per-station routing)
-- ---------------------------------------------------------------------

ALTER TABLE restaurant_settings
    DROP COLUMN IF EXISTS bill_printer_name,
    DROP COLUMN IF EXISTS bill_paper_size,
    DROP COLUMN IF EXISTS ready_ticket_printer_name,
    DROP COLUMN IF EXISTS ready_ticket_paper_size;
