-- V2: moi ten vai tro chi co mot dong. Code tim vai tro theo ten nen hai dong trung ten lam dang ky va phan quyen loi.
-- Database co ten trung se dung o day voi loi "Duplicate entry"; gop tay cac dong trung roi khoi dong lai.
ALTER TABLE roles ADD CONSTRAINT uk_roles_name UNIQUE (name);
