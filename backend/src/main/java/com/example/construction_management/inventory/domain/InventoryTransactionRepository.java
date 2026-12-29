

// InventoryTransactionRepository.java
package com.example.construction_management.inventory.domain;


import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Lock;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface InventoryTransactionRepository extends JpaRepository<InventoryTransaction, Long> {
    List<InventoryTransaction> findByWarehouseId(Long warehouseId);

    List<InventoryTransaction> findByType(TransactionType type);

    List<InventoryTransaction> findByStatus(TransactionStatus status);

    List<InventoryTransaction> findByTransactionDateBetween(LocalDateTime start, LocalDateTime end);

    /** Khóa dòng phiếu, sau khi đã khóa dòng đơn của nó. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM InventoryTransaction t WHERE t.id = :id")
    Optional<InventoryTransaction> findByIdForUpdate(@Param("id") Long id);

    /** Chỉ lấy mã đơn, không nạp phiếu: phải biết đơn nào để khóa đơn trước. Rỗng khi không có phiếu hoặc phiếu không gắn đơn. */
    @Query("SELECT t.order.id FROM InventoryTransaction t WHERE t.id = :id")
    Optional<Long> findOrderIdById(@Param("id") Long id);

    /** Mỗi phần tử là {productId, tổng số đã xuất} của các phiếu xuất đã hoàn thành cho đơn. */
    @Query("""
            SELECT i.product.id, SUM(i.quantity)
            FROM InventoryTransactionItem i
            WHERE i.transaction.order.id = :orderId AND i.transaction.type = OUT AND i.transaction.status = COMPLETED
            GROUP BY i.product.id""")
    List<Object[]> sumIssuedByProduct(@Param("orderId") Long orderId);

    boolean existsByOrderIdAndTypeAndStatus(Long orderId, TransactionType type, TransactionStatus status);
}
