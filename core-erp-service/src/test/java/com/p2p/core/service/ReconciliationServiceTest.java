package com.p2p.core.service;

import com.p2p.core.entity.GoodsReceipt;
import com.p2p.core.entity.Invoice;
import com.p2p.core.entity.Material;
import com.p2p.core.entity.PurchaseOrder;
import com.p2p.core.model.MatchStatus;
import com.p2p.core.model.ReconciliationResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReconciliationServiceTest {

    private ReconciliationService service;

    @BeforeEach
    void setUp() {
        service = new ReconciliationService(new UnitConversionService());
    }

    private Material material(String uom, String factor) {
        return Material.builder()
                .sku("TEST-SKU")
                .baseUom("EA")
                .caseConversionFactor(new BigDecimal(factor))
                .build();
    }

    private PurchaseOrder po(Material m, String qty, String uom, String price) {
        return PurchaseOrder.builder()
                .poNumber("PO-TEST")
                .material(m)
                .orderedQty(new BigDecimal(qty))
                .orderedUom(uom)
                .agreedUnitPrice(new BigDecimal(price))
                .build();
    }

    private GoodsReceipt gr(PurchaseOrder po, String qty, String uom) {
        return GoodsReceipt.builder()
                .purchaseOrder(po)
                .receivedQty(new BigDecimal(qty))
                .receivedUom(uom)
                .receiptDate(LocalDateTime.now())
                .build();
    }

    private Invoice invoice(PurchaseOrder po, GoodsReceipt gr, String qty, String uom,
                            String price, String surcharge) {
        return Invoice.builder()
                .purchaseOrder(po)
                .goodsReceipt(gr)
                .invoiceNumber("INV-TEST")
                .invoicedQty(new BigDecimal(qty))
                .invoicedUom(uom)
                .invoicedUnitPrice(new BigDecimal(price))
                .surchargeAmount(new BigDecimal(surcharge))
                .build();
    }

    @Test
    @DisplayName("Clean EA match → AUTO_APPROVED")
    void cleanEaMatchApproved() {
        Material m = material("EA", "1");
        PurchaseOrder po = po(m, "100", "EA", "10.00");
        GoodsReceipt gr = gr(po, "100", "EA");
        Invoice inv = invoice(po, gr, "100", "EA", "10.00", "0");

        ReconciliationResult r = service.reconcile(po, gr, inv);

        assertEquals(MatchStatus.AUTO_APPROVED, r.getStatus());
        assertTrue(r.getReasons().contains("ALL_CHECKS_PASSED"));
    }

    @Test
    @DisplayName("CASE/EA mismatch normalized correctly → AUTO_APPROVED")
    void caseEaMismatchNormalized() {
        Material m = material("EA", "10");
        PurchaseOrder po = po(m, "100", "EA", "10.00");       // 100 EA at $10/EA
        GoodsReceipt gr = gr(po, "100", "EA");
        Invoice inv = invoice(po, gr, "10", "CASE", "100.00", "0"); // 10 CASE = 100 EA, $100/CASE = $10/EA

        ReconciliationResult r = service.reconcile(po, gr, inv);

        assertEquals(MatchStatus.AUTO_APPROVED, r.getStatus());
        assertEquals(new BigDecimal("100.0000"), r.getInvoiceQtyBase());
        assertEquals(new BigDecimal("10.0000"), r.getInvoiceUnitPriceBase());
    }

    @Test
    @DisplayName("Qty variance exactly 2% → AUTO_APPROVED (boundary)")
    void qtyExactly2PercentApproved() {
        Material m = material("EA", "1");
        PurchaseOrder po = po(m, "100", "EA", "10.00");
        GoodsReceipt gr = gr(po, "100", "EA");
        Invoice inv = invoice(po, gr, "102", "EA", "10.00", "0");

        ReconciliationResult r = service.reconcile(po, gr, inv);

        assertEquals(MatchStatus.AUTO_APPROVED, r.getStatus());
    }

    @Test
    @DisplayName("Qty variance just over 2% → PARTIAL_HOLD")
    void qtyOver2PercentHold() {
        Material m = material("EA", "1");
        PurchaseOrder po = po(m, "100", "EA", "10.00");
        GoodsReceipt gr = gr(po, "100", "EA");
        Invoice inv = invoice(po, gr, "103", "EA", "10.00", "0");

        ReconciliationResult r = service.reconcile(po, gr, inv);

        assertEquals(MatchStatus.PARTIAL_HOLD, r.getStatus());
        assertTrue(r.getReasons().contains("QTY_VARIANCE_EXCEEDS_2PCT"));
    }

    @Test
    @DisplayName("Price variance exactly 1% → AUTO_APPROVED (boundary)")
    void priceExactly1PercentApproved() {
        Material m = material("EA", "1");
        PurchaseOrder po = po(m, "100", "EA", "10.00");
        GoodsReceipt gr = gr(po, "100", "EA");
        Invoice inv = invoice(po, gr, "100", "EA", "10.10", "0");

        ReconciliationResult r = service.reconcile(po, gr, inv);

        assertEquals(MatchStatus.AUTO_APPROVED, r.getStatus());
    }

    @Test
    @DisplayName("Price variance just over 1% → PARTIAL_HOLD")
    void priceOver1PercentHold() {
        Material m = material("EA", "1");
        PurchaseOrder po = po(m, "100", "EA", "10.00");
        GoodsReceipt gr = gr(po, "100", "EA");
        Invoice inv = invoice(po, gr, "100", "EA", "10.15", "0");

        ReconciliationResult r = service.reconcile(po, gr, inv);

        assertEquals(MatchStatus.PARTIAL_HOLD, r.getStatus());
        assertTrue(r.getReasons().contains("PRICE_VARIANCE_EXCEEDS_1PCT"));
    }

    @Test
    @DisplayName("Qty variance over 5% → EXCEPTION_FLAGGED")
    void qtyOver5PercentFlagged() {
        Material m = material("EA", "1");
        PurchaseOrder po = po(m, "100", "EA", "10.00");
        GoodsReceipt gr = gr(po, "100", "EA");
        Invoice inv = invoice(po, gr, "106", "EA", "10.00", "0");

        ReconciliationResult r = service.reconcile(po, gr, inv);

        assertEquals(MatchStatus.EXCEPTION_FLAGGED, r.getStatus());
        assertTrue(r.getReasons().contains("QTY_VARIANCE_EXCEEDS_5PCT"));
    }

    @Test
    @DisplayName("Price variance over 3% → EXCEPTION_FLAGGED")
    void priceOver3PercentFlagged() {
        Material m = material("EA", "1");
        PurchaseOrder po = po(m, "100", "EA", "10.00");
        GoodsReceipt gr = gr(po, "100", "EA");
        Invoice inv = invoice(po, gr, "100", "EA", "10.40", "0");

        ReconciliationResult r = service.reconcile(po, gr, inv);

        assertEquals(MatchStatus.EXCEPTION_FLAGGED, r.getStatus());
        assertTrue(r.getReasons().contains("PRICE_VARIANCE_EXCEEDS_3PCT"));
    }

    @Test
    @DisplayName("Surcharge present → EXCEPTION_FLAGGED even with clean match")
    void surchargeFlagged() {
        Material m = material("EA", "1");
        PurchaseOrder po = po(m, "100", "EA", "10.00");
        GoodsReceipt gr = gr(po, "100", "EA");
        Invoice inv = invoice(po, gr, "100", "EA", "10.00", "850.00");

        ReconciliationResult r = service.reconcile(po, gr, inv);

        assertEquals(MatchStatus.EXCEPTION_FLAGGED, r.getStatus());
        assertTrue(r.getReasons().contains("UNEXPECTED_SURCHARGE"));
    }

    @Test
    @DisplayName("Missing goods receipt → EXCEPTION_FLAGGED")
    void missingGrFlagged() {
        Material m = material("EA", "1");
        PurchaseOrder po = po(m, "100", "EA", "10.00");
        Invoice inv = invoice(po, null, "100", "EA", "10.00", "0");

        ReconciliationResult r = service.reconcile(po, null, inv);

        assertEquals(MatchStatus.EXCEPTION_FLAGGED, r.getStatus());
        assertTrue(r.getReasons().contains("MISSING_GOODS_RECEIPT"));
        assertEquals(BigDecimal.ZERO.setScale(4), r.getGrQtyBase());
    }

    @Test
    @DisplayName("Demo scenario: qty inflation 15% → EXCEPTION_FLAGGED")
    void demoQtyInflation() {
        Material m = material("EA", "10");
        PurchaseOrder po = po(m, "100", "EA", "1.85");
        GoodsReceipt gr = gr(po, "100", "EA");
        Invoice inv = invoice(po, gr, "115", "EA", "1.85", "0");

        ReconciliationResult r = service.reconcile(po, gr, inv);

        assertEquals(MatchStatus.EXCEPTION_FLAGGED, r.getStatus());
        assertEquals(new BigDecimal("0.1500"), r.getQtyVariancePercent());
    }

    @Test
    @DisplayName("Demo scenario: price inflation 6% → EXCEPTION_FLAGGED")
    void demoPriceInflation() {
        Material m = material("EA", "1");
        PurchaseOrder po = po(m, "500", "EA", "0.42");
        GoodsReceipt gr = gr(po, "500", "EA");
        Invoice inv = invoice(po, gr, "500", "EA", "0.4452", "0");

        ReconciliationResult r = service.reconcile(po, gr, inv);

        assertEquals(MatchStatus.EXCEPTION_FLAGGED, r.getStatus());
        assertEquals(new BigDecimal("0.0600"), r.getPriceVariancePercent());
    }

    @Test
    @DisplayName("Demo scenario: CASE/EA UoM trap → EXCEPTION_FLAGGED (20% over after normalization)")
    void demoUomTrap() {
        Material m = material("EA", "10");
        PurchaseOrder po = po(m, "100", "EA", "5.00");      // 100 EA expected
        GoodsReceipt gr = gr(po, "100", "EA");
        Invoice inv = invoice(po, gr, "12", "CASE", "50.00", "0"); // 12 CASE = 120 EA → 20% over

        ReconciliationResult r = service.reconcile(po, gr, inv);

        assertEquals(MatchStatus.EXCEPTION_FLAGGED, r.getStatus());
        assertEquals(new BigDecimal("120.0000"), r.getInvoiceQtyBase());
        assertEquals(new BigDecimal("0.2000"), r.getQtyVariancePercent());
    }

    @Test
    @DisplayName("Demo scenario: fuel surcharge → EXCEPTION_FLAGGED")
    void demoFuelSurcharge() {
        Material m = material("EA", "1");
        PurchaseOrder po = po(m, "200", "EA", "3.20");
        GoodsReceipt gr = gr(po, "200", "EA");
        Invoice inv = invoice(po, gr, "200", "EA", "3.20", "850.00");

        ReconciliationResult r = service.reconcile(po, gr, inv);

        assertEquals(MatchStatus.EXCEPTION_FLAGGED, r.getStatus());
        assertTrue(r.getReasons().contains("UNEXPECTED_SURCHARGE"));
    }
}
