-- ROMS: V18 Migration - Merge tables (merged_into_session_id) & Split bills support

-- 1. Support merging multiple tables into a single active service session
ALTER TABLE tables
    ADD COLUMN IF NOT EXISTS merged_into_session_id BIGINT NULL REFERENCES service_sessions(id) ON DELETE SET NULL;

CREATE INDEX IF NOT EXISTS idx_tables_merged_into_session_id
    ON tables(merged_into_session_id);

-- 2. Allow multiple bills per service session and longer combined table_code string
ALTER TABLE bills
    DROP CONSTRAINT IF EXISTS bills_service_session_id_key;

ALTER TABLE bills
    ALTER COLUMN table_code TYPE VARCHAR(255);

-- 3. Allow splitting a single order_item across multiple bill_items
ALTER TABLE bill_items
    DROP CONSTRAINT IF EXISTS bill_items_order_item_id_key;

CREATE INDEX IF NOT EXISTS idx_bill_items_order_item_id
    ON bill_items(order_item_id);
