package com.example.construction_management.identity.domain;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    Optional<RefreshToken> findByUser(User user);

    /** Khóa dòng để hai lần làm mới cùng một token không cùng thành công. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM RefreshToken t WHERE t.token = :hash")
    Optional<RefreshToken> lockByToken(@Param("hash") String hash);

    @Modifying
    @Query("UPDATE RefreshToken t SET t.revoked = true WHERE t.token = :hash")
    void revokeByToken(@Param("hash") String hash);

    @Modifying
    @Query("UPDATE RefreshToken t SET t.revoked = true WHERE t.user = :user")
    void revokeByUser(@Param("user") User user);
}
