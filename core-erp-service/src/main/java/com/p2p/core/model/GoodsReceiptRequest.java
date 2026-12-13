package com.p2p.core.model;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Request body for logging a goods receipt.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GoodsReceiptRequest {

    @NotBlank(message = "poNumber is required")
    private String poNumber;

    @NotNull(message = "receivedQty is required")
    @DecimalMin(value = "0.0001", message = "receivedQty must be positive")
    private BigDecimal receivedQty;

    @NotBlank(message = "receivedUom is required")
    private String receivedUom;

    @NotNull(message = "receiptDate is required")
    private LocalDateTime receiptDate;

    @NotNull(message = "actualLeadTimeDays is required")
    @DecimalMin(value = "0", message = "actualLeadTimeDays must be non-negative")
    private BigDecimal actualLeadTimeDays;
}
