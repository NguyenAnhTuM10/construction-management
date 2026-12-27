package com.example.construction_management.entity;

import com.example.construction_management.enums.StockoutRisk;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(
    name = "forecast_predictions",
    indexes = {
        @Index(name = "idx_forecast_product_date", columnList = "product_id, forecast_date"),
        @Index(name = "idx_forecast_date", columnList = "forecast_date")
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ForecastPrediction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(nullable = false)
    private LocalDate forecastDate;

    // Ghi rõ tên cột có chữ số: Hibernate 7 tự đặt là predicted_demand7_days, khác cột đã tạo ở V1
    @Column(name = "predicted_demand7days")
    private Integer predictedDemand7Days;
    private Double avgDailyDemand;
    private Integer currentStock;
    private Integer safetyStock;
    private Integer reorderPoint;
    private Integer recommendedReorderQty;
    private Integer eoq;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private StockoutRisk stockoutRisk;

    private Double confidenceScore;
    private Integer daysUntilStockout;

    @Column(length = 50)
    private String modelUsed;

    // JSON array: [45, 52, 48, 55, 50, 47, 53] — dự báo từng ngày trong 7 ngày tới
    @Column(columnDefinition = "TEXT")
    private String dailyForecastJson;

    // JSON object: {"xgboost": 3.52, "holt_winters": 7.97} — MAE từng model trên validation set
    // Rỗng ("{}") nếu không đủ data để evaluate
    @Column(columnDefinition = "TEXT")
    private String modelScoresJson;

    // Accuracy tracking — điền sau 7 ngày bởi AccuracyEvaluationScheduler
    @Column(name = "actual_demand7days")
    private Integer actualDemand7Days;
    private Double mape;
    private Double mae;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void prePersist() {
        this.createdAt = LocalDateTime.now();
    }
}
