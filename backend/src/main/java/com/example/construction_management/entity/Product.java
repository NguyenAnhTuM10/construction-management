package com.example.construction_management.entity;



import org.hibernate.annotations.Formula;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;

@Entity
@Table(name = "products")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Product {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String code;

    @Column(nullable = false, length = 100)
    private String name;

    @ManyToOne
    @JoinColumn(name = "category_id", foreignKey = @ForeignKey(name = "FK_product_category"))
    private Category category;

    private String unit;

    @Column(precision = 12, scale = 2)
    private BigDecimal buyPrice = BigDecimal.ZERO;

    @Column(precision = 12, scale = 2)
    private BigDecimal sellPrice = BigDecimal.ZERO;

    // Ba số dưới đây chỉ để đọc; muốn đổi phải đi qua sổ tồn (inventory.application.StockLedger)

    /** Số bán được: trong kho trừ đang giữ. */
    @Formula("(SELECT s.on_hand - s.reserved FROM product_stock s WHERE s.product_id = id)")
    @Setter(AccessLevel.NONE)
    @Builder.Default
    private Integer stock = 0;

    /** Số đang nằm trong mọi kho. */
    @Formula("(SELECT s.on_hand FROM product_stock s WHERE s.product_id = id)")
    @Setter(AccessLevel.NONE)
    @Builder.Default
    private Integer onHand = 0;

    /** Số đã giữ cho đơn. */
    @Formula("(SELECT s.reserved FROM product_stock s WHERE s.product_id = id)")
    @Setter(AccessLevel.NONE)
    @Builder.Default
    private Integer reserved = 0;
}
