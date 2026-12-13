package com.p2p.core.model;

import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;

/**
 * Computed inventory policy values for a single SKU.
 */
@Getter
@Builder
public class SafetyStockResult {

    private final BigDecimal safetyStock;
    private final BigDecimal reorderPoint;
}
