-- ROMS: V17 Migration - Add grid layout coordinates for tables per area

ALTER TABLE tables
    ADD COLUMN IF NOT EXISTS grid_row INTEGER NULL,
    ADD COLUMN IF NOT EXISTS grid_col INTEGER NULL;

ALTER TABLE tables
    DROP CONSTRAINT IF EXISTS chk_tables_grid_non_negative;

ALTER TABLE tables
    ADD CONSTRAINT chk_tables_grid_non_negative
        CHECK ((grid_row IS NULL AND grid_col IS NULL) OR (grid_row >= 0 AND grid_col >= 0));

CREATE UNIQUE INDEX IF NOT EXISTS uq_tables_area_grid_position
    ON tables (area_id, grid_row, grid_col)
    WHERE grid_row IS NOT NULL AND grid_col IS NOT NULL;
