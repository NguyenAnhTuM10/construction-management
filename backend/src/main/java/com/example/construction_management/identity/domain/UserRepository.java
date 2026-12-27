package com.example.construction_management.identity.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    boolean existsByRoleName(String roleName);

    /** Số tài khoản của vai trò này còn đăng nhập được (không tính tài khoản bị khóa). */
    @Query("SELECT COUNT(u) FROM User u WHERE u.role.name = :roleName AND (u.locked IS NULL OR u.locked = false)")
    long countUnlockedByRoleName(@Param("roleName") String roleName);

    @Query("SELECT u FROM User u WHERE u.employee.id = :employeeId")
    Optional<User> findByEmployeeId(@Param("employeeId") Long employeeId);
}
