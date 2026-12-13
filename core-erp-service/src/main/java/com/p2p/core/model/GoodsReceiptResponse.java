package com.p2p.core.model;

import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.util.List;

/**
 * Result of logging a Goods Receipt: updated vendor lead-time stats plus
 * every material whose inventory policy was recalculated.
 */
@Getter
@Builder
public class GoodsReceiptResponse {

    private final Long goodsReceiptId;
    private final String vendorName;
    private final BigDecimal leadTimeMeanDays;
    private final BigDecimal leadTimeStdDevDays;
    private final List<MaterialPolicyUpdate> materialUpdates;

    @Getter
    @Builder
    public static class MaterialPolicyUpdate {
        private final String sku;
        private final BigDecimal safetyStock;
        private final BigDecimal reorderPoint;
        private final BigDecimal currentStock;
        private final boolean reorderAlert;
    }
}
