package com.p2p.core.model;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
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
    @Digits(integer = 8, fraction = 4, message = "receivedQty must have at most 8 integer and 4 fractional digits")
    private BigDecimal receivedQty;

    @NotBlank(message = "receivedUom is required")
    @Pattern(regexp = "EA|CASE|BOX", message = "receivedUom must be one of EA, CASE, BOX")
    private String receivedUom;

    @NotNull(message = "receiptDate is required")
    private LocalDateTime receiptDate;

    @DecimalMin(value = "0", message = "actualLeadTimeDays must be non-negative")
    @Digits(integer = 8, fraction = 4, message = "actualLeadTimeDays must have at most 8 integer and 4 fractional digits")
    private BigDecimal actualLeadTimeDays;

    @Pattern(regexp = "^$|^[A-Za-z0-9\\-]{1,50}$", message = "receiptNumber must be empty or alphanumeric/hyphen, max 50 chars")
    private String receiptNumber;
}
