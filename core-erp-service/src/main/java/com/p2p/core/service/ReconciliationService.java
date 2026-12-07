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

    public ReconciliationResult reconcile(PurchaseOrder po, GoodsReceipt gr, Invoice invoice) {
        Material material = po.getMaterial();
        BigDecimal factor = material.getCaseConversionFactor();

        BigDecimal poQtyBase = conversionService.toBaseUnits(po.getOrderedQty(), po.getOrderedUom(), factor);
        BigDecimal grQtyBase = gr == null
                ? BigDecimal.ZERO.setScale(SCALE)
                : conversionService.toBaseUnits(gr.getReceivedQty(), gr.getReceivedUom(), factor);
        BigDecimal invoiceQtyBase = conversionService.toBaseUnits(invoice.getInvoicedQty(), invoice.getInvoicedUom(), factor);

        BigDecimal poUnitPriceBase = conversionService.unitPriceToBaseUnits(
                po.getAgreedUnitPrice(), po.getOrderedUom(), factor);
        BigDecimal invoiceUnitPriceBase = conversionService.unitPriceToBaseUnits(
                invoice.getInvoicedUnitPrice(), invoice.getInvoicedUom(), factor);

        BigDecimal qtyVariance = absoluteVariance(invoiceQtyBase, poQtyBase);
        BigDecimal priceVariance = absoluteVariance(invoiceUnitPriceBase, poUnitPriceBase);

        BigDecimal surcharge = invoice.getSurchargeAmount();

        boolean qtyInsideTolerance = qtyVariance.compareTo(QTY_TOLERANCE) <= 0;
        boolean priceInsideTolerance = priceVariance.compareTo(PRICE_TOLERANCE) <= 0;
        boolean qtyInsideSoftBand = qtyVariance.compareTo(QTY_SOFT_BAND) <= 0;
        boolean priceInsideSoftBand = priceVariance.compareTo(PRICE_SOFT_BAND) <= 0;
        boolean hasSurcharge = surcharge != null && surcharge.compareTo(BigDecimal.ZERO) != 0;
        boolean missingGr = gr == null;

        MatchStatus status;
        if (missingGr || hasSurcharge || !qtyInsideSoftBand || !priceInsideSoftBand) {
            status = MatchStatus.EXCEPTION_FLAGGED;
        } else if (!qtyInsideTolerance || !priceInsideTolerance) {
            status = MatchStatus.PARTIAL_HOLD;
        } else {
            status = MatchStatus.AUTO_APPROVED;
        }

        ReconciliationResult.ReconciliationResultBuilder builder = ReconciliationResult.builder()
                .purchaseOrder(po)
                .goodsReceipt(gr)
                .invoice(invoice)
                .poQtyBase(poQtyBase)
                .grQtyBase(grQtyBase)
                .invoiceQtyBase(invoiceQtyBase)
                .poUnitPriceBase(poUnitPriceBase)
                .invoiceUnitPriceBase(invoiceUnitPriceBase)
                .qtyVariancePercent(qtyVariance)
                .priceVariancePercent(priceVariance)
                .surchargeAmount(hasSurcharge ? surcharge : BigDecimal.ZERO.setScale(SCALE))
                .status(status);

        ReconciliationResult result = builder.build();

        if (missingGr) result.addReason("MISSING_GOODS_RECEIPT");
        if (hasSurcharge) result.addReason("UNEXPECTED_SURCHARGE");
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
