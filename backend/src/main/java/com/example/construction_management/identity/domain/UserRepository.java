package com.example.construction_management.identity.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsername(String username);

    /**
     * Khóa dòng tài khoản và đọc mật khẩu đang lưu, bỏ qua bản Hibernate đã nạp trước đó. Rỗng nếu tài khoản bị khóa hoặc đã xóa.
     */
    @Query(value = "SELECT password FROM users WHERE id = :id AND (locked IS NULL OR locked = 0) FOR UPDATE",
            nativeQuery = true)
    Optional<String> lockUsableAccountAndReadPassword(@Param("id") Long id);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    boolean existsByRoleName(String roleName);

    /** Số tài khoản của vai trò này còn đăng nhập được (không tính tài khoản bị khóa). */
    @Query("SELECT COUNT(u) FROM User u WHERE u.role.name = :roleName AND (u.locked IS NULL OR u.locked = false)")
    long countUnlockedByRoleName(@Param("roleName") String roleName);

    @Query("SELECT u FROM User u WHERE u.employee.id = :employeeId")
    Optional<User> findByEmployeeId(@Param("employeeId") Long employeeId);
}
