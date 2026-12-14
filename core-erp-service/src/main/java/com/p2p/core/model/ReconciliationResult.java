package com.p2p.core.model;

import com.p2p.core.entity.GoodsReceipt;
import com.p2p.core.entity.Invoice;
import com.p2p.core.entity.PurchaseOrder;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * The full audit record of a 3-way match decision.
 * Holds every input, every computed variance, and the final verdict with reasons.
 */
@Getter
@Builder
public class ReconciliationResult {

    private final PurchaseOrder purchaseOrder;
    private final java.util.List<GoodsReceipt> goodsReceipts;
    private final Invoice invoice;

    private final BigDecimal poQtyBase;
    private final BigDecimal totalGrQtyBase;
    private final BigDecimal invoiceQtyBase;

    private final BigDecimal poUnitPriceBase;
    private final BigDecimal invoiceUnitPriceBase;

    private final BigDecimal qtyVariancePercent;
    private final BigDecimal priceVariancePercent;
    private final BigDecimal surchargeAmount;

    private final MatchStatus status;

    @Builder.Default
    private final List<String> reasons = new ArrayList<>();

    public void addReason(String reason) {
        reasons.add(reason);
    }
}
