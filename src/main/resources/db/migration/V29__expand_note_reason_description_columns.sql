-- Expand note, reason, and description columns:
-- 1. Inventory, Expenses & Categories -> TEXT
-- 2. Orders & QR Orders -> VARCHAR(500)

ALTER TABLE stock_movements ALTER COLUMN note TYPE TEXT;
ALTER TABLE purchases ALTER COLUMN note TYPE TEXT;
ALTER TABLE purchases ALTER COLUMN cancel_reason TYPE TEXT;
ALTER TABLE purchase_items ALTER COLUMN adjustment_reason TYPE TEXT;
ALTER TABLE inventory_checks ALTER COLUMN note TYPE TEXT;
ALTER TABLE inventory_check_items ALTER COLUMN reason TYPE TEXT;
ALTER TABLE production_batches ALTER COLUMN note TYPE TEXT;
ALTER TABLE expenses ALTER COLUMN note TYPE TEXT;
ALTER TABLE expenses ALTER COLUMN cancel_reason TYPE TEXT;
ALTER TABLE categories ALTER COLUMN description TYPE TEXT;

ALTER TABLE orders ALTER COLUMN termination_reason TYPE VARCHAR(500);
ALTER TABLE order_items ALTER COLUMN note TYPE VARCHAR(500);
ALTER TABLE order_items ALTER COLUMN termination_reason TYPE VARCHAR(500);
ALTER TABLE order_items ALTER COLUMN return_reason TYPE VARCHAR(500);
ALTER TABLE qr_order_requests ALTER COLUMN cancellation_reason TYPE VARCHAR(500);
ALTER TABLE qr_order_request_items ALTER COLUMN note TYPE VARCHAR(500);
