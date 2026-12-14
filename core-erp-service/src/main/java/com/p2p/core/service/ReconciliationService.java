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
import java.util.List;

@Service
public class ReconciliationService {

    private static final int SCALE = 4;
    private static final BigDecimal QTY_TOLERANCE = new BigDecimal("0.02");   // ±2%
    private static final BigDecimal PRICE_TOLERANCE = new BigDecimal("0.01"); // ±1%
    private static final BigDecimal QTY_SOFT_BAND = new BigDecimal("0.05");   // ±5%
    private static final BigDecimal PRICE_SOFT_BAND = new BigDecimal("0.03"); // ±3%

    private final UnitConversionService conversionService;

    public ReconciliationService(UnitConversionService conversionService) {
        this.conversionService = conversionService;
    }

    /**
     * 3-way match: PO vs summed Goods Receipts vs Invoice, all normalized to EA.
     *
     * @param goodsReceipts all receipts for the PO (may be partial deliveries)
     */
    public ReconciliationResult reconcile(PurchaseOrder po, List<GoodsReceipt> goodsReceipts, Invoice invoice) {
        if (po == null || po.getMaterial() == null) {
            throw new IllegalArgumentException("PO and its material are required");
        }
        if (invoice == null) {
            throw new IllegalArgumentException("Invoice is required");
        }

        List<GoodsReceipt> receipts = goodsReceipts == null ? List.of() : goodsReceipts;
        Material material = po.getMaterial();
        BigDecimal factor = material.getCaseConversionFactor();

        BigDecimal poQtyBase = conversionService.toBaseUnits(po.getOrderedQty(), po.getOrderedUom(), factor);
        BigDecimal totalGrQtyBase = receipts.stream()
                .filter(gr -> gr != null && gr.getReceivedQty() != null)
                .map(gr -> conversionService.toBaseUnits(gr.getReceivedQty(), gr.getReceivedUom(), factor))
                .reduce(BigDecimal.ZERO.setScale(SCALE), BigDecimal::add);
        BigDecimal invoiceQtyBase = conversionService.toBaseUnits(invoice.getInvoicedQty(), invoice.getInvoicedUom(), factor);

        BigDecimal poUnitPriceBase = conversionService.unitPriceToBaseUnits(
                po.getAgreedUnitPrice(), po.getOrderedUom(), factor);
        BigDecimal invoiceUnitPriceBase = conversionService.unitPriceToBaseUnits(
                invoice.getInvoicedUnitPrice(), invoice.getInvoicedUom(), factor);

        BigDecimal qtyVariance = absoluteVariance(invoiceQtyBase, poQtyBase);
        BigDecimal priceVariance = absoluteVariance(invoiceUnitPriceBase, poUnitPriceBase);
        BigDecimal billedVsReceivedVariance = absoluteVariance(invoiceQtyBase, totalGrQtyBase);

        BigDecimal surcharge = invoice.getSurchargeAmount();

        boolean missingGr = receipts.isEmpty() || totalGrQtyBase.compareTo(BigDecimal.ZERO) == 0;
        boolean hasSurcharge = surcharge != null && surcharge.compareTo(BigDecimal.ZERO) != 0;
        boolean billedExceedsReceived = !missingGr
                && invoiceQtyBase.compareTo(totalGrQtyBase) > 0
                && billedVsReceivedVariance.compareTo(QTY_TOLERANCE) > 0;
        boolean partialReceiptMatch = !missingGr
                && totalGrQtyBase.compareTo(poQtyBase) < 0
                && billedVsReceivedVariance.compareTo(QTY_TOLERANCE) <= 0;

        boolean qtyInsideTolerance = qtyVariance.compareTo(QTY_TOLERANCE) <= 0;
        boolean priceInsideTolerance = priceVariance.compareTo(PRICE_TOLERANCE) <= 0;
        boolean qtyInsideSoftBand = qtyVariance.compareTo(QTY_SOFT_BAND) <= 0;
        boolean priceInsideSoftBand = priceVariance.compareTo(PRICE_SOFT_BAND) <= 0;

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
                .poQtyBase(poQtyBase)
                .totalGrQtyBase(totalGrQtyBase)
                .invoiceQtyBase(invoiceQtyBase)
                .poUnitPriceBase(poUnitPriceBase)
                .invoiceUnitPriceBase(invoiceUnitPriceBase)
                .qtyVariancePercent(qtyVariance)
                .priceVariancePercent(priceVariance)
                .surchargeAmount(hasSurcharge ? surcharge : BigDecimal.ZERO.setScale(SCALE))
                .status(status)
                .build();

        if (missingGr) result.addReason("MISSING_GOODS_RECEIPT");
        if (hasSurcharge) result.addReason("UNEXPECTED_SURCHARGE");
        if (billedExceedsReceived) result.addReason("BILLED_QTY_EXCEEDS_RECEIVED");
        if (partialReceiptMatch) result.addReason("PARTIAL_RECEIPT_MATCHES_INVOICE");
        if (!qtyInsideTolerance) result.addReason("QTY_VARIANCE_EXCEEDS_2PCT");
        if (!priceInsideTolerance) result.addReason("PRICE_VARIANCE_EXCEEDS_1PCT");
        if (!qtyInsideSoftBand) result.addReason("QTY_VARIANCE_EXCEEDS_5PCT");
        if (!priceInsideSoftBand) result.addReason("PRICE_VARIANCE_EXCEEDS_3PCT");
        if (result.getReasons().isEmpty()) result.addReason("ALL_CHECKS_PASSED");

        return result;
    }

    private BigDecimal absoluteVariance(BigDecimal actual, BigDecimal expected) {
        if (expected.compareTo(BigDecimal.ZERO) == 0) {
            return actual.compareTo(BigDecimal.ZERO) == 0
                    ? BigDecimal.ZERO
                    : BigDecimal.ONE.setScale(SCALE);
        }
        return actual.subtract(expected)
                .abs()
                .divide(expected, SCALE, RoundingMode.HALF_UP);
    }
}
