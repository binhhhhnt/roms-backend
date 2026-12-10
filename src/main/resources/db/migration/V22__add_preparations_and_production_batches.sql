-- ---------------------------------------------------------------------
-- ROMS: V22 Migration - Preparations (Semi-finished goods) & Production Batches
-- ---------------------------------------------------------------------

-- 1. Extend ingredients table to support RAW vs PREPARATION
ALTER TABLE ingredients
    ADD COLUMN ingredient_type VARCHAR(20) NOT NULL DEFAULT 'RAW',
    ADD COLUMN expected_yield  NUMERIC(12, 3);

ALTER TABLE ingredients
    ADD CONSTRAINT chk_ingredients_type
        CHECK (ingredient_type IN ('RAW', 'PREPARATION')),
    ADD CONSTRAINT chk_ingredients_expected_yield
        CHECK (expected_yield IS NULL OR expected_yield > 0);

CREATE INDEX idx_ingredients_type ON ingredients(ingredient_type);

-- 2. preparation_recipe_items: formula to produce 1 batch of a PREPARATION
CREATE TABLE preparation_recipe_items (
    id                  BIGSERIAL PRIMARY KEY,
    preparation_id      BIGINT         NOT NULL REFERENCES ingredients(id),
    input_ingredient_id BIGINT         NOT NULL REFERENCES ingredients(id),
    quantity_required   NUMERIC(12, 3) NOT NULL CHECK (quantity_required > 0),
    created_at          TIMESTAMP      NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMP      NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_preparation_recipe_items UNIQUE (preparation_id, input_ingredient_id),
    CONSTRAINT chk_preparation_recipe_no_self_ref CHECK (preparation_id <> input_ingredient_id)
);

CREATE INDEX idx_prep_recipe_preparation_id ON preparation_recipe_items(preparation_id);
CREATE INDEX idx_prep_recipe_input_id ON preparation_recipe_items(input_ingredient_id);

-- 3. production_batches: immutable-history production runs
CREATE TABLE production_batches (
    id              BIGSERIAL PRIMARY KEY,
    batch_code      VARCHAR(30)    NOT NULL UNIQUE,
    preparation_id  BIGINT         NOT NULL REFERENCES ingredients(id),
    status          VARCHAR(20)    NOT NULL DEFAULT 'IN_PROGRESS'
        CHECK (status IN ('IN_PROGRESS', 'COMPLETED', 'CANCELLED')),
    expected_yield  NUMERIC(12, 3) NOT NULL CHECK (expected_yield > 0),
    actual_yield    NUMERIC(12, 3) CHECK (actual_yield IS NULL OR actual_yield > 0),
    note            VARCHAR(500),
    created_by      BIGINT REFERENCES users(id),
    completed_by    BIGINT REFERENCES users(id),
    created_at      TIMESTAMP      NOT NULL DEFAULT NOW(),
    completed_at    TIMESTAMP,
    updated_at      TIMESTAMP      NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_production_batches_preparation_id ON production_batches(preparation_id);
CREATE INDEX idx_production_batches_status ON production_batches(status);
CREATE INDEX idx_production_batches_created_at ON production_batches(created_at);

-- 4. production_batch_inputs: actual input quantities per batch (restricted to recipe ingredients)
CREATE TABLE production_batch_inputs (
    id              BIGSERIAL PRIMARY KEY,
    batch_id        BIGINT         NOT NULL REFERENCES production_batches(id),
    ingredient_id   BIGINT         NOT NULL REFERENCES ingredients(id),
    actual_quantity NUMERIC(12, 3) NOT NULL CHECK (actual_quantity > 0),
    created_at      TIMESTAMP      NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMP      NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_production_batch_inputs UNIQUE (batch_id, ingredient_id)
);

CREATE INDEX idx_production_batch_inputs_batch_id ON production_batch_inputs(batch_id);

-- 5. Extend stock_movements for production batch traceability
ALTER TABLE stock_movements
    ADD COLUMN production_batch_id BIGINT REFERENCES production_batches(id);

CREATE INDEX idx_stock_movements_batch_id ON stock_movements(production_batch_id);

ALTER TABLE stock_movements
    DROP CONSTRAINT IF EXISTS stock_movements_movement_type_check;

ALTER TABLE stock_movements
    ADD CONSTRAINT stock_movements_movement_type_check
        CHECK (movement_type IN (
            'PURCHASE',
            'ORDER_CONSUMPTION',
            'INVENTORY_ADJUSTMENT',
            'ORDER_RETURN',
            'PRODUCTION_CONSUMPTION',
            'PRODUCTION_OUTPUT'
        ));

ALTER TABLE stock_movements
    DROP CONSTRAINT IF EXISTS chk_stock_movements_single_source;

ALTER TABLE stock_movements
    ADD CONSTRAINT chk_stock_movements_single_source CHECK (
        (CASE WHEN purchase_item_id IS NOT NULL THEN 1 ELSE 0 END +
         CASE WHEN order_item_id IS NOT NULL THEN 1 ELSE 0 END +
         CASE WHEN inventory_check_item_id IS NOT NULL THEN 1 ELSE 0 END +
         CASE WHEN production_batch_id IS NOT NULL THEN 1 ELSE 0 END) = 1
    );
