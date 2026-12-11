-- ---------------------------------------------------------------------
-- ROMS: V25 Migration - Drop actual_yield from production_batches
-- ---------------------------------------------------------------------

ALTER TABLE production_batches
    DROP COLUMN IF EXISTS actual_yield;
