-- ---------------------------------------------------------------------
-- ROMS: V24 Migration - Remove kitchen_stations.printer_name
-- Printer & station routing is now managed solely by Windows Print Agent
-- ---------------------------------------------------------------------

ALTER TABLE kitchen_stations
    DROP COLUMN IF EXISTS printer_name;
