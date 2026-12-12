-- ---------------------------------------------------------------------
-- ROMS: V28 Migration - Unique case-insensitive index on ingredients.name
-- ---------------------------------------------------------------------

CREATE UNIQUE INDEX IF NOT EXISTS uq_ingredients_name_lower
    ON ingredients (LOWER(TRIM(name)));
