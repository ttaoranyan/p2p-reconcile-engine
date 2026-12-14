package com.p2p.core.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "invoices")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Invoice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "po_id", nullable = false)
    private PurchaseOrder purchaseOrder;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "goods_receipt_id")
    private GoodsReceipt goodsReceipt;

    @Column(name = "invoice_number", nullable = false, unique = true, length = 50)
    private String invoiceNumber;

    @Column(name = "invoice_date", nullable = false)
    private LocalDateTime invoiceDate;

    @Column(name = "invoiced_qty", nullable = false, precision = 12, scale = 4)
    private BigDecimal invoicedQty;

    @Column(name = "invoiced_uom", nullable = false, length = 10)
    private String invoicedUom;

    @Column(name = "invoiced_unit_price", nullable = false, precision = 12, scale = 4)
    private BigDecimal invoicedUnitPrice;

    @Column(name = "surcharge_amount", nullable = false, precision = 12, scale = 4)
    private BigDecimal surchargeAmount;

    @Column(name = "surcharge_description", length = 200)
    private String surchargeDescription;

    @Column(name = "match_status", length = 30)
    private String matchStatus;

    @Column(name = "ai_resolution_brief", columnDefinition = "TEXT")
    private String aiResolutionBrief;

    @Column(name = "raw_invoice_text", columnDefinition = "TEXT")
    private String rawInvoiceText;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "extracted_json", columnDefinition = "JSONB")
    private String extractedJson;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
