package com.example.construction_management.entity;

import com.example.construction_management.enums.StockStatus;
import com.example.construction_management.enums.OrderStatus;
import com.example.construction_management.enums.PaymentStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.DynamicUpdate;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Chỉ ghi cột đã đổi: sửa đơn đúng lúc kế toán thu tiền thì số đã thu không bị ghi đè về giá trị cũ. */
@Entity
@DynamicUpdate
@Table(name = "orders")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EntityListeners(AuditingEntityListener.class)
public class Order {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "customer_id", foreignKey = @ForeignKey(name = "FK_order_customer"))
    private Customer customer;

    @ManyToOne
    @JoinColumn(name = "employee_id", foreignKey = @ForeignKey(name = "FK_order_employee"))
    private Employee employee;

    @Column(precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal total = BigDecimal.ZERO;  // ✅ FIX: Thêm @Builder.Default

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    @Builder.Default
    private OrderStatus status = OrderStatus.PENDING;

    @CreatedDate
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdDate;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<OrderItem> items = new ArrayList<>();

    /** Để trống là đơn cũ đã giao mà không đủ phiếu xuất. */
    @Enumerated(EnumType.STRING)
    private StockStatus stockStatus;

    /** Tăng mỗi lần giữ hàng theo dòng hàng mới, để mỗi lần giữ có khóa nguồn riêng trong sổ tồn. */
    @Column(nullable = false)
    private int reservationVersion;

    // ========== PAYMENT FIELDS ==========

    @Column(precision = 15, scale = 2)
    @Builder.Default
    private BigDecimal paidAmount = BigDecimal.ZERO;

    @Column(precision = 15, scale = 2)
    @Builder.Default
    private BigDecimal remainingDebt = BigDecimal.ZERO;  // ✅ Đã có @Builder.Default

    @Enumerated(EnumType.STRING)
    @Builder.Default
    private PaymentStatus paymentStatus = PaymentStatus.UNPAID;

    // Không cascade: phiếu thu là chứng từ tiền, xóa đơn không được kéo theo
    @OneToMany(mappedBy = "order")
    @Builder.Default
    private List<Payment> payments = new ArrayList<>();

    // ========== HELPER METHODS ==========

    /**
     * ✅ FIX: Cải thiện @PrePersist để đảm bảo remainingDebt luôn được set
     */
    @PrePersist
    public void prePersist() {
        // Đảm bảo total không null
        if (this.total == null) {
            this.total = BigDecimal.ZERO;
        }

        // Đảm bảo paidAmount không null
        if (this.paidAmount == null) {
            this.paidAmount = BigDecimal.ZERO;
        }

        // Tính remainingDebt nếu chưa có hoặc bằng 0
        if (this.remainingDebt == null || this.remainingDebt.compareTo(BigDecimal.ZERO) == 0) {
            this.remainingDebt = this.total.subtract(this.paidAmount);
        }

        // Đảm bảo paymentStatus không null
        if (this.paymentStatus == null) {
            this.paymentStatus = PaymentStatus.UNPAID;
        }
    }

    /**
     * ✅ FIX: Cập nhật payment status với null-safe
     */
    public void updatePaymentStatus() {
        // Ensure values are not null
        BigDecimal currentTotal = this.total != null ? this.total : BigDecimal.ZERO;
        BigDecimal currentPaidAmount = this.paidAmount != null ? this.paidAmount : BigDecimal.ZERO;

        // Calculate remaining debt
        this.remainingDebt = currentTotal.subtract(currentPaidAmount);

        // Ensure remainingDebt is not negative
        if (this.remainingDebt.compareTo(BigDecimal.ZERO) < 0) {
            this.remainingDebt = BigDecimal.ZERO;
        }

        // Update status based on paid amount
        if (currentPaidAmount.compareTo(BigDecimal.ZERO) == 0) {
            this.paymentStatus = PaymentStatus.UNPAID;
        } else if (currentPaidAmount.compareTo(currentTotal) >= 0) {
            this.paymentStatus = PaymentStatus.PAID;
            this.remainingDebt = BigDecimal.ZERO;
        } else {
            this.paymentStatus = PaymentStatus.PARTIAL;
        }
    }

    /** Mở một lần giữ hàng mới và trả về số phiên bản của nó. */
    public int nextReservation() {
        return ++reservationVersion;
    }

    /** Đơn cũ đã giao nhưng kho chưa có đủ phiếu xuất cho nó. */
    public boolean isDeliveredWithoutSlip() {
        return stockStatus == null && (status == OrderStatus.SHIPPING || status == OrderStatus.COMPLETED);
    }

    /**
     * Thêm payment vào order
     */
    public void addPayment(Payment payment) {
        payments.add(payment);
        payment.setOrder(this);
    }

    /** Đơn cũ có thể để trống cột này. */
    public BigDecimal paidAmountOrZero() {
        return paidAmount != null ? paidAmount : BigDecimal.ZERO;
    }

    /** Số còn nợ: tổng tiền trừ đã trả, không âm. */
    public BigDecimal outstandingAmount() {
        BigDecimal currentTotal = total != null ? total : BigDecimal.ZERO;
        return currentTotal.subtract(paidAmountOrZero()).max(BigDecimal.ZERO);
    }
}