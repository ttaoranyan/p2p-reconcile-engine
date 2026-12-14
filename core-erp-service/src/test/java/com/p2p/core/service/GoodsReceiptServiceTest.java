package com.p2p.core.service;

import com.p2p.core.entity.GoodsReceipt;
import com.p2p.core.entity.Material;
import com.p2p.core.entity.PurchaseOrder;
import com.p2p.core.entity.Vendor;
import com.p2p.core.model.GoodsReceiptResponse;
import com.p2p.core.model.SafetyStockResult;
import com.p2p.core.repository.GoodsReceiptRepository;
import com.p2p.core.repository.MaterialRepository;
import com.p2p.core.repository.PurchaseOrderRepository;
import com.p2p.core.repository.VendorRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GoodsReceiptServiceTest {

    private GoodsReceiptRepository grRepository;
    private PurchaseOrderRepository poRepository;
    private MaterialRepository materialRepository;
    private VendorRepository vendorRepository;
    private GoodsReceiptService service;
    private SafetyStockService safetyStockService;

    private Vendor vendor;
    private Material material;
    private PurchaseOrder po;

    @BeforeEach
    void setUp() {
        grRepository = mock(GoodsReceiptRepository.class);
        poRepository = mock(PurchaseOrderRepository.class);
        materialRepository = mock(MaterialRepository.class);
        vendorRepository = mock(VendorRepository.class);

        BigDecimalMathService math = new BigDecimalMathService();
        UnitConversionService conversion = new UnitConversionService();
        safetyStockService = new SafetyStockService(math);
        service = new GoodsReceiptService(grRepository, poRepository, materialRepository,
                vendorRepository, safetyStockService, math, conversion);

        vendor = Vendor.builder()
                .id(1L)
                .name("Test Vendor")
                .leadTimeMeanDays(new BigDecimal("10.0000"))
                .leadTimeStdDevDays(new BigDecimal("2.0000"))
                .build();

        material = Material.builder()
                .id(1L)
                .sku("TEST-SKU")
                .caseConversionFactor(BigDecimal.ONE)
                .avgDailyDemand(new BigDecimal("10.0000"))
                .demandStdDev(new BigDecimal("2.0000"))
                .currentStock(new BigDecimal("100.0000"))
                .reorderAlert(false)
                .build();

        po = PurchaseOrder.builder()
                .id(1L)
                .poNumber("PO-1")
                .vendor(vendor)
                .material(material)
                .build();

        when(grRepository.save(any())).thenAnswer(inv -> {
            GoodsReceipt gr = inv.getArgument(0);
            return GoodsReceipt.builder()
                    .id(99L)
                    .purchaseOrder(gr.getPurchaseOrder())
                    .receivedQty(gr.getReceivedQty())
                    .receivedUom(gr.getReceivedUom())
                    .actualLeadTimeDays(gr.getActualLeadTimeDays())
                    .build();
        });
        when(vendorRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(materialRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    private GoodsReceipt receipt(String qty, String uom, BigDecimal actualLeadTime) {
        return GoodsReceipt.builder()
                .purchaseOrder(po)
                .receivedQty(new BigDecimal(qty))
                .receivedUom(uom)
                .actualLeadTimeDays(actualLeadTime)
                .build();
    }

    private void stubVendorHistory(GoodsReceipt... receipts) {
        when(grRepository.findByVendor(vendor)).thenReturn(List.of(receipts));
        when(poRepository.findDistinctMaterialsByVendor(vendor)).thenReturn(List.of(material));
    }

    @Test
    @DisplayName("Rolling stats with sample variance: lead times 10 and 14 → mean 12, std dev 2.8284")
    void rollingMeanAndStdDev() {
        stubVendorHistory(grWithLeadTime(10), grWithLeadTime(14));

        GoodsReceiptResponse response = service.logReceipt(receipt("10", "EA", new BigDecimal("14")));

        assertEquals(0, new BigDecimal("12.0000").compareTo(response.getLeadTimeMeanDays()));
        assertEquals(0, new BigDecimal("2.8284").compareTo(response.getLeadTimeStdDevDays()));
        assertEquals(99L, response.getGoodsReceiptId());
    }

    @Test
    @DisplayName("Received qty normalized to EA and current stock incremented")
    void receivedQtyNormalizedAndStockIncremented() {
        stubVendorHistory(grWithLeadTime(10), grWithLeadTime(14));
        material.setCaseConversionFactor(new BigDecimal("10"));

        service.logReceipt(receipt("3", "CASE", new BigDecimal("14"))); // 3 CASE = 30 EA

        assertEquals(new BigDecimal("130.0000"), material.getCurrentStock());
    }

    @Test
    @DisplayName("Material SS/ROP recalculated using new sample-variance lead-time stats")
    void materialPolicyRecalculated() {
        stubVendorHistory(grWithLeadTime(10), grWithLeadTime(14));

        GoodsReceiptResponse response = service.logReceipt(receipt("10", "EA", new BigDecimal("14")));

        SafetyStockResult expected = safetyStockService.calculate(
                response.getLeadTimeMeanDays(), response.getLeadTimeStdDevDays(),
                material.getAvgDailyDemand(), material.getDemandStdDev());

        GoodsReceiptResponse.MaterialPolicyUpdate update = response.getMaterialUpdates().get(0);
        assertEquals(expected.getSafetyStock(), update.getSafetyStock());
        assertEquals(expected.getReorderPoint(), update.getReorderPoint());
        assertEquals(material.getSafetyStock(), update.getSafetyStock());
    }

    @Test
    @DisplayName("REORDER_ALERT set when incremented stock is at/below new ROP")
    void reorderAlertTriggered() {
        stubVendorHistory(grWithLeadTime(10), grWithLeadTime(14));
        material.setCurrentStock(new BigDecimal("150.0000")); // +10 received -> 160 < ROP ~168

        GoodsReceiptResponse response = service.logReceipt(receipt("10", "EA", new BigDecimal("14")));

        assertTrue(response.getMaterialUpdates().get(0).isReorderAlert());
        assertTrue(material.getReorderAlert());
    }

    @Test
    @DisplayName("REORDER_ALERT not set when incremented stock above ROP")
    void noReorderAlert() {
        stubVendorHistory(grWithLeadTime(10), grWithLeadTime(14));
        material.setCurrentStock(new BigDecimal("200.0000")); // +10 -> 210 > ROP ~168

        GoodsReceiptResponse response = service.logReceipt(receipt("10", "EA", new BigDecimal("14")));

        assertFalse(response.getMaterialUpdates().get(0).isReorderAlert());
    }

    @Test
    @DisplayName("Late delivery increases lead-time variance and raises safety stock")
    void lateDeliveryRaisesSafetyStock() {
        GoodsReceipt late = receipt("10", "EA", new BigDecimal("30"));
        when(grRepository.findByVendor(vendor)).thenReturn(List.of(
                grWithLeadTime(10), grWithLeadTime(14), late));
        when(poRepository.findDistinctMaterialsByVendor(vendor)).thenReturn(List.of(material));

        GoodsReceiptResponse response = service.logReceipt(late);

        assertTrue(response.getLeadTimeStdDevDays().compareTo(new BigDecimal("2.0000")) > 0,
                "Late delivery should increase lead-time std dev");
        assertTrue(response.getMaterialUpdates().get(0).getSafetyStock()
                .compareTo(new BigDecimal("34.9239")) > 0,
                "Higher lead-time variance should raise safety stock");
    }

    @Test
    @DisplayName("Single observation yields zero sample std dev")
    void singleObservationZeroStdDev() {
        stubVendorHistory(grWithLeadTime(10));

        GoodsReceiptResponse response = service.logReceipt(receipt("10", "EA", new BigDecimal("10")));

        assertEquals(0, BigDecimal.ZERO.compareTo(response.getLeadTimeStdDevDays()));
    }

    @Test
    @DisplayName("Missing PO rejected")
    void missingPoRejected() {
        GoodsReceipt gr = GoodsReceipt.builder().build();
        assertThrows(IllegalArgumentException.class, () -> service.logReceipt(gr));
    }

    private GoodsReceipt grWithLeadTime(double days) {
        return GoodsReceipt.builder()
                .actualLeadTimeDays(BigDecimal.valueOf(days))
                .build();
    }
}
