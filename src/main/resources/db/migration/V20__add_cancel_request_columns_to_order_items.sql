-- Thêm cột theo dõi yêu cầu hủy món đang nấu (COOKING) trực tiếp trên order_items
ALTER TABLE order_items
    ADD COLUMN cancel_request_status VARCHAR(20)
        CHECK (cancel_request_status IS NULL OR cancel_request_status = 'PENDING'),
    ADD COLUMN cancel_request_quantity INT
        CHECK (cancel_request_quantity IS NULL OR cancel_request_quantity > 0);

CREATE INDEX idx_order_items_cancel_request_pending
    ON order_items(cancel_request_status)
    WHERE cancel_request_status = 'PENDING';
