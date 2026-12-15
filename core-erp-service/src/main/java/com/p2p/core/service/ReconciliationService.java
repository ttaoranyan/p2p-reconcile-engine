package com.p2p.core.service;

import com.p2p.core.entity.GoodsReceipt;
import com.p2p.core.entity.Invoice;
import com.p2p.core.entity.Material;
import com.p2p.core.entity.PurchaseOrder;
import com.p2p.core.model.MatchStatus;
import com.p2p.core.model.ReconciliationResult;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class ReconciliationService {

    private static final int SCALE = 4;
    private static final BigDecimal QTY_TOLERANCE = new BigDecimal("0.02");
    private static final BigDecimal PRICE_TOLERANCE = new BigDecimal("0.01");
    private static final BigDecimal QTY_SOFT_BAND = new BigDecimal("0.05");
    private static final BigDecimal PRICE_SOFT_BAND = new BigDecimal("0.03");

    private final UnitConversionService conversionService;

    public ReconciliationService(UnitConversionService conversionService) {
        this.conversionService = conversionService;
    }

    public ReconciliationResult reconcile(PurchaseOrder po, List<GoodsReceipt> goodsReceipts, Invoice invoice) {
        if (po == null || po.getMaterial() == null) {
            throw new IllegalArgumentException("PO and its material are required");
        }
        if (invoice == null) {
            throw new IllegalArgumentException("Invoice is required");
        }

        List<GoodsReceipt> receipts = goodsReceipts == null ? List.of() : goodsReceipts;

        if (invoice.getPurchaseOrder() == null || !samePo(invoice.getPurchaseOrder(), po)) {
            throw new IllegalArgumentException("Invoice does not reference the given PO");
        }
        Set<Long> seenIds = new HashSet<>();
        for (GoodsReceipt gr : receipts) {
            if (gr == null) {
                continue;
            }
            if (gr.getId() != null && !seenIds.add(gr.getId())) {
                throw new IllegalArgumentException("Duplicate GoodsReceipt ID: " + gr.getId());
            }
            if (gr.getPurchaseOrder() == null || !samePo(gr.getPurchaseOrder(), po)) {
                throw new IllegalArgumentException("GoodsReceipt does not reference the given PO");
            }
        }

        Material material = po.getMaterial();
        BigDecimal factor = material.getCaseConversionFactor();

        BigDecimal poQtyExact = conversionService.toBaseUnitsExact(po.getOrderedQty(), po.getOrderedUom(), factor);
        BigDecimal totalGrQtyExact = receipts.stream()
                .filter(gr -> gr != null && gr.getReceivedQty() != null)
                .map(gr -> conversionService.toBaseUnitsExact(gr.getReceivedQty(), gr.getReceivedUom(), factor))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal invoiceQtyExact = conversionService.toBaseUnitsExact(
                invoice.getInvoicedQty(), invoice.getInvoicedUom(), factor);

        BigDecimal poPriceExact = conversionService.unitPriceToBaseUnitsExact(
                po.getAgreedUnitPrice(), po.getOrderedUom(), factor);
        BigDecimal invoicePriceExact = conversionService.unitPriceToBaseUnitsExact(
                invoice.getInvoicedUnitPrice(), invoice.getInvoicedUom(), factor);

        boolean qtyInsideTolerance = withinTolerance(invoiceQtyExact, poQtyExact, QTY_TOLERANCE);
        boolean priceInsideTolerance = withinTolerance(invoicePriceExact, poPriceExact, PRICE_TOLERANCE);
        boolean qtyInsideSoftBand = withinTolerance(invoiceQtyExact, poQtyExact, QTY_SOFT_BAND);
        boolean priceInsideSoftBand = withinTolerance(invoicePriceExact, poPriceExact, PRICE_SOFT_BAND);

        boolean missingGr = receipts.isEmpty() || totalGrQtyExact.compareTo(BigDecimal.ZERO) == 0;
        BigDecimal surcharge = invoice.getSurchargeAmount();
        boolean hasSurcharge = surcharge != null && surcharge.compareTo(BigDecimal.ZERO) != 0;

        boolean billedExceedsReceived = !missingGr
                && invoiceQtyExact.compareTo(totalGrQtyExact) > 0
                && !withinTolerance(invoiceQtyExact, totalGrQtyExact, QTY_TOLERANCE);
        boolean partialReceiptMatch = !missingGr
                && totalGrQtyExact.compareTo(poQtyExact) < 0
                && withinTolerance(invoiceQtyExact, totalGrQtyExact, QTY_TOLERANCE);

        MatchStatus status;
        if (missingGr || hasSurcharge || billedExceedsReceived
                || !priceInsideSoftBand || (!qtyInsideSoftBand && !partialReceiptMatch)) {
            status = MatchStatus.EXCEPTION_FLAGGED;
        } else if (partialReceiptMatch || !qtyInsideTolerance || !priceInsideTolerance) {
            status = MatchStatus.PARTIAL_HOLD;
        } else {
            status = MatchStatus.AUTO_APPROVED;
        }

        ReconciliationResult result = ReconciliationResult.builder()
                .purchaseOrder(po)
                .goodsReceipts(receipts)
                .invoice(invoice)
                .poQtyBase(round(poQtyExact))
                .totalGrQtyBase(round(totalGrQtyExact))
                .invoiceQtyBase(round(invoiceQtyExact))
                .poUnitPriceBase(round(poPriceExact))
                .invoiceUnitPriceBase(round(invoicePriceExact))
                .qtyVariancePercent(variancePercent(invoiceQtyExact, poQtyExact))
                .priceVariancePercent(variancePercent(invoicePriceExact, poPriceExact))
                .surchargeAmount(hasSurcharge ? surcharge : BigDecimal.ZERO.setScale(SCALE))
                .status(status)
                .build();

        if (missingGr) result.addReason("MISSING_GOODS_RECEIPT");
        if (hasSurcharge) result.addReason("UNEXPECTED_SURCHARGE");
        if (billedExceedsReceived) result.addReason("BILLED_QTY_EXCEEDS_RECEIVED");
        if (partialReceiptMatch) result.addReason("PARTIAL_RECEIPT_MATCHES_INVOICE");
        if (!qtyInsideTolerance && !partialReceiptMatch) result.addReason("QTY_VARIANCE_EXCEEDS_2PCT");
        if (!priceInsideTolerance) result.addReason("PRICE_VARIANCE_EXCEEDS_1PCT");
        if (!qtyInsideSoftBand && !partialReceiptMatch) result.addReason("QTY_VARIANCE_EXCEEDS_5PCT");
        if (!priceInsideSoftBand) result.addReason("PRICE_VARIANCE_EXCEEDS_3PCT");
        if (result.getReasons().isEmpty()) result.addReason("ALL_CHECKS_PASSED");

        return result;
    }

    /** Exact cross-multiplied tolerance check — no premature rounding. */
    private boolean withinTolerance(BigDecimal actual, BigDecimal expected, BigDecimal tolerance) {
        if (expected.compareTo(BigDecimal.ZERO) == 0) {
            return actual.compareTo(BigDecimal.ZERO) == 0;
        }
        return actual.subtract(expected).abs().compareTo(expected.multiply(tolerance)) <= 0;
    }

    private BigDecimal variancePercent(BigDecimal actual, BigDecimal expected) {
        if (expected.compareTo(BigDecimal.ZERO) == 0) {
            return actual.compareTo(BigDecimal.ZERO) == 0
                    ? BigDecimal.ZERO.setScale(SCALE)
                    : BigDecimal.ONE.setScale(SCALE);
        }
        return actual.subtract(expected).abs().divide(expected, SCALE, RoundingMode.HALF_UP);
    }

    private BigDecimal round(BigDecimal value) {
        return value.setScale(SCALE, RoundingMode.HALF_UP);
    }

    private boolean samePo(PurchaseOrder a, PurchaseOrder b) {
        if (a == b) return true;
        if (a == null || b == null) return false;
        if (a.getId() != null && b.getId() != null) return a.getId().equals(b.getId());
        return false;
    }
}
