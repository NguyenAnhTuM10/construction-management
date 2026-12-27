-- V2: mỗi tên vai trò chỉ có một dòng. Code tìm vai trò theo tên, nên hai dòng trùng tên làm hỏng đăng ký và phân quyền.
-- Database có tên trùng sẽ dừng ở đây với lỗi "Duplicate entry". Cách sửa: README, mục Database.
ALTER TABLE roles ADD CONSTRAINT uk_roles_name UNIQUE (name);
