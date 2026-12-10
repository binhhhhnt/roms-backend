-- Liên kết dòng order_item được tách ra từ dòng gốc khi bếp báo xong từng phần
ALTER TABLE order_items
    ADD COLUMN split_from_item_id BIGINT REFERENCES order_items(id);

CREATE INDEX idx_order_items_split_from_item_id ON order_items(split_from_item_id);
