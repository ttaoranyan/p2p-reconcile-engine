package com.p2p.core.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "materials")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Material {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sku", nullable = false, unique = true, length = 50)
    private String sku;

    @Column(name = "description", nullable = false, length = 300)
    private String description;

    @Column(name = "commodity_code", length = 20)
    private String commodityCode;

    @Column(name = "base_uom", nullable = false, length = 10)
    private String baseUom;

    @Column(name = "case_conversion_factor", nullable = false, precision = 12, scale = 4)
    private BigDecimal caseConversionFactor;

    @Column(name = "avg_daily_demand", precision = 12, scale = 4)
    private BigDecimal avgDailyDemand;

    @Column(name = "demand_std_dev", precision = 12, scale = 4)
    private BigDecimal demandStdDev;

    @Column(name = "safety_stock", precision = 12, scale = 4)
    private BigDecimal safetyStock;

    @Column(name = "reorder_point", precision = 12, scale = 4)
    private BigDecimal reorderPoint;

    @Column(name = "current_stock", nullable = false, precision = 12, scale = 4)
    private BigDecimal currentStock;

    @Column(name = "reorder_alert", nullable = false)
    private Boolean reorderAlert;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
