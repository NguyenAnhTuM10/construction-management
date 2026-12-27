-- V3: năm vai trò là dữ liệu của hệ thống nên do migration tạo, giống nhau ở mọi môi trường.
-- WAREHOUSE_MANAGER từng được nhắc trong code; nơi nào đã tạo tay thì chuyển sang WAREHOUSE, người dùng giữ nguyên tài khoản.

-- Vai trò chèn tay có thể viết 'Sale' hoặc 'admin'; server vẫn nhận nhưng giao diện so đúng chữ hoa
UPDATE roles SET name = UPPER(name)
WHERE name IN ('ADMIN', 'SALE', 'ACCOUNTANT', 'WAREHOUSE', 'WAREHOUSE_MANAGER', 'USER');

UPDATE roles SET name = 'WAREHOUSE'
WHERE name = 'WAREHOUSE_MANAGER'
  AND NOT EXISTS (SELECT 1 FROM (SELECT name FROM roles) AS r WHERE r.name = 'WAREHOUSE');

UPDATE users
    JOIN roles AS cu ON cu.id = users.role_id AND cu.name = 'WAREHOUSE_MANAGER'
    JOIN roles AS moi ON moi.name = 'WAREHOUSE'
SET users.role_id = moi.id;

DELETE FROM roles WHERE name = 'WAREHOUSE_MANAGER';

INSERT INTO roles (name)
SELECT can_co.name
FROM (SELECT 'ADMIN' AS name UNION ALL SELECT 'SALE' UNION ALL SELECT 'ACCOUNTANT'
      UNION ALL SELECT 'WAREHOUSE' UNION ALL SELECT 'USER') AS can_co
WHERE NOT EXISTS (SELECT 1 FROM roles WHERE roles.name = can_co.name);

-- Chưa có phòng ban nào thì không tạo được nhân viên, mà giao diện chưa có màn phòng ban.
-- Chỉ thêm khi bảng trống; database đang dùng giữ nguyên danh sách của mình.
INSERT INTO departments (name)
SELECT mac_dinh.name
FROM (SELECT 'MANAGEMENT' AS name UNION ALL SELECT 'SALES' UNION ALL SELECT 'ACCOUNTING'
      UNION ALL SELECT 'WAREHOUSE' UNION ALL SELECT 'HUMAN RESOURCES') AS mac_dinh
WHERE NOT EXISTS (SELECT 1 FROM departments);
