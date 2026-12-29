-- V5: mỗi sản phẩm một nguồn số tồn (BR-K1, K2, K7, K8).
-- Trước đây đơn hàng trừ products.stock, phiếu kho trừ inventory_balances rồi ghi đè products.stock.
-- Từ đây: bán được = on_hand - reserved. Số gốc lấy từ inventory_balances, không sửa số kho nào.

-- V4 đã dừng nếu có số âm, nên lệnh này không hỏng giữa chừng
ALTER TABLE inventory_balances
    ADD CONSTRAINT ck_inventory_balances_quantity CHECK (quantity >= 0);

CREATE TABLE product_stock (
    product_id BIGINT NOT NULL,
    on_hand    INT    NOT NULL DEFAULT 0,
    reserved   INT    NOT NULL DEFAULT 0,
    PRIMARY KEY (product_id),
    CONSTRAINT fk_product_stock_product FOREIGN KEY (product_id) REFERENCES products (id),
    CONSTRAINT ck_product_stock_on_hand CHECK (on_hand >= 0),
    CONSTRAINT ck_product_stock_reserved CHECK (reserved >= 0),
    CONSTRAINT ck_product_stock_available CHECK (reserved <= on_hand)
);

INSERT INTO product_stock (product_id, on_hand)
SELECT p.id, COALESCE(SUM(b.quantity), 0)
FROM products p
         LEFT JOIN inventory_balances b ON b.product_id = p.id
GROUP BY p.id;

-- Số còn giữ cho từng món của đơn. Xuất tới đâu trừ tới đó, bỏ giữ thì xóa dòng; lịch sử nằm ở stock_movements.
CREATE TABLE stock_reservations (
    order_id   BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    quantity   INT    NOT NULL,
    PRIMARY KEY (order_id, product_id),
    KEY ix_stock_reservations_product (product_id),
    CONSTRAINT fk_stock_reservations_order FOREIGN KEY (order_id) REFERENCES orders (id),
    CONSTRAINT fk_stock_reservations_product FOREIGN KEY (product_id) REFERENCES products (id),
    CONSTRAINT ck_stock_reservations_quantity CHECK (quantity >= 0)
);

-- Sổ biến động, chỉ thêm. order_id và transaction_id không có khóa ngoại để xóa đơn, xóa phiếu không mất lịch sử.
CREATE TABLE stock_movements (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    product_id      BIGINT       NOT NULL,
    warehouse_id    BIGINT       NULL,
    type            ENUM ('ISSUE', 'OPENING', 'RECEIPT', 'RELEASE', 'RESERVE') NOT NULL,
    on_hand_change  INT          NOT NULL DEFAULT 0,
    reserved_change INT          NOT NULL DEFAULT 0,
    source_key      VARCHAR(100) NOT NULL,
    order_id        BIGINT       NULL,
    transaction_id  BIGINT       NULL,
    created_by      VARCHAR(50)  NULL,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_stock_movements_source (source_key),
    KEY ix_stock_movements_product (product_id),
    KEY ix_stock_movements_warehouse (warehouse_id),
    CONSTRAINT fk_stock_movements_product FOREIGN KEY (product_id) REFERENCES products (id),
    CONSTRAINT fk_stock_movements_warehouse FOREIGN KEY (warehouse_id) REFERENCES warehouses (id)
);

INSERT INTO stock_movements (product_id, warehouse_id, type, on_hand_change, source_key)
SELECT product_id, warehouse_id, 'OPENING', quantity, CONCAT('OPENING:', warehouse_id, ':', product_id)
FROM inventory_balances
WHERE quantity <> 0;

-- Bộ đếm mã phiếu. Mã không đúng dạng PN001, PX001 (ví dụ DC001) không tính.
CREATE TABLE document_counters (
    prefix      VARCHAR(10) NOT NULL,
    last_number BIGINT      NOT NULL,
    PRIMARY KEY (prefix)
);

INSERT INTO document_counters (prefix, last_number)
SELECT loai.prefix, COALESCE(MAX(CAST(SUBSTRING(t.transaction_code, 3) AS UNSIGNED)), 0)
FROM (SELECT 'PN' AS prefix UNION ALL SELECT 'PX') AS loai
         LEFT JOIN inventory_transactions t
                   ON t.transaction_code REGEXP CONCAT('^', loai.prefix, '[0-9]{1,15}$')
GROUP BY loai.prefix;

-- stock_status NULL là đơn cũ đã giao mà không đủ phiếu xuất; V6 điền các đơn còn lại
ALTER TABLE orders
    ADD COLUMN reservation_version INT NOT NULL DEFAULT 0,
    ADD COLUMN stock_status ENUM ('ISSUED', 'REJECTED', 'RELEASED', 'RESERVED') NULL;

-- Giữ số cũ để đối chiếu, ứng dụng không đọc cột này nữa
ALTER TABLE products
    RENAME COLUMN stock TO legacy_stock;

-- Chưa từng có chỗ nào ghi vào bảng này; stock_movements thay nó
DROP TABLE inventory_audit_logs;
