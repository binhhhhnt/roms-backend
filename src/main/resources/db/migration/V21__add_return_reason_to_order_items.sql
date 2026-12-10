-- Lưu lý do trả lại món (áp dụng cho cả đồ bán trực tiếp và món chế biến)
ALTER TABLE order_items
    ADD COLUMN return_reason VARCHAR(255);
