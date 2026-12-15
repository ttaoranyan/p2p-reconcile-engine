package com.p2p.core.service;

import com.p2p.core.entity.GoodsReceipt;
import com.p2p.core.entity.Material;
import com.p2p.core.entity.PurchaseOrder;
import com.p2p.core.entity.Vendor;
import com.p2p.core.model.GoodsReceiptRequest;
import com.p2p.core.model.GoodsReceiptResponse;
import com.p2p.core.model.SafetyStockResult;
import com.p2p.core.repository.GoodsReceiptRepository;
import com.p2p.core.repository.MaterialRepository;
import com.p2p.core.repository.PurchaseOrderRepository;
import com.p2p.core.repository.VendorRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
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
                .id(1L).name("Test Vendor")
                .leadTimeMeanDays(new BigDecimal("10.0000"))
                .leadTimeStdDevDays(new BigDecimal("2.0000"))
                .build();
        material = Material.builder()
                .id(1L).sku("TEST-SKU").caseConversionFactor(BigDecimal.ONE)
                .avgDailyDemand(new BigDecimal("10.0000"))
                .demandStdDev(new BigDecimal("2.0000"))
                .currentStock(new BigDecimal("100.0000"))
                .reorderAlert(false)
                .build();
        po = PurchaseOrder.builder()
                .id(1L).poNumber("PO-1").vendor(vendor).material(material)
                .orderDate(LocalDateTime.of(2026, 10, 1, 8, 0))
                .build();

        when(poRepository.findLockedByPoNumber("PO-1")).thenReturn(Optional.of(po));
        when(materialRepository.findLockedById(1L)).thenReturn(Optional.of(material));
        when(vendorRepository.findLockedById(1L)).thenReturn(Optional.of(vendor));
        when(grRepository.findByReceiptNumber(any())).thenReturn(Optional.empty());
        when(grRepository.save(any())).thenAnswer(inv -> {
            GoodsReceipt gr = inv.getArgument(0);
            return GoodsReceipt.builder()
                    .id(99L)
                    .purchaseOrder(gr.getPurchaseOrder())
                    .receiptNumber(gr.getReceiptNumber())
                    .receivedQty(gr.getReceivedQty())
                    .receivedUom(gr.getReceivedUom())
                    .receiptDate(gr.getReceiptDate())
                    .actualLeadTimeDays(gr.getActualLeadTimeDays())
                    .build();
        });
        when(vendorRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(materialRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    private GoodsReceiptRequest request(String qty, String uom, String leadTime) {
        return GoodsReceiptRequest.builder()
                .poNumber("PO-1")
                .receivedQty(new BigDecimal(qty))
                .receivedUom(uom)
                .receiptDate(LocalDateTime.of(2026, 10, 15, 8, 0))
                .actualLeadTimeDays(leadTime == null ? null : new BigDecimal(leadTime))
                .build();
    }

    private void stubHistory(GoodsReceipt... receipts) {
        when(grRepository.findByVendor(vendor)).thenReturn(List.of(receipts));
        when(poRepository.findDistinctMaterialsByVendor(vendor)).thenReturn(List.of(material));
        when(poRepository.findMaterialIdsByVendorIdOrderById(1L)).thenReturn(List.of(1L));
    }

    @Test
    @DisplayName("Rolling stats with sample variance: lead times 10 and 14 → mean 12, std dev 2.8284")
    void rollingMeanAndStdDev() {
        stubHistory(grWithLeadTime(10), grWithLeadTime(14));
        GoodsReceiptResponse response = service.logReceipt(request("10", "EA", "14"));
        assertEquals(0, new BigDecimal("12.0000").compareTo(response.getLeadTimeMeanDays()));
        assertEquals(0, new BigDecimal("2.8284").compareTo(response.getLeadTimeStdDevDays()));
        assertEquals(99L, response.getGoodsReceiptId());
    }

    @Test
    @DisplayName("Received qty normalized to EA and current stock incremented")
    void receivedQtyNormalizedAndStockIncremented() {
        stubHistory(grWithLeadTime(10), grWithLeadTime(14));
        material.setCaseConversionFactor(new BigDecimal("10"));
        service.logReceipt(request("3", "CASE", "14"));
        assertEquals(new BigDecimal("130.0000"), material.getCurrentStock());
    }

    @Test
    @DisplayName("Material SS/ROP recalculated using new sample-variance lead-time stats")
    void materialPolicyRecalculated() {
        stubHistory(grWithLeadTime(10), grWithLeadTime(14));
        GoodsReceiptResponse response = service.logReceipt(request("10", "EA", "14"));
        SafetyStockResult expected = safetyStockService.calculate(
                response.getLeadTimeMeanDays(), response.getLeadTimeStdDevDays(),
                material.getAvgDailyDemand(), material.getDemandStdDev());
        GoodsReceiptResponse.MaterialPolicyUpdate update = response.getMaterialUpdates().get(0);
        assertEquals(expected.getSafetyStock(), update.getSafetyStock());
        assertEquals(expected.getReorderPoint(), update.getReorderPoint());
    }

    @Test
    @DisplayName("REORDER_ALERT set when incremented stock is at/below new ROP")
    void reorderAlertTriggered() {
        stubHistory(grWithLeadTime(10), grWithLeadTime(14));
        material.setCurrentStock(new BigDecimal("150.0000"));
        GoodsReceiptResponse response = service.logReceipt(request("10", "EA", "14"));
        assertTrue(response.getMaterialUpdates().get(0).isReorderAlert());
        assertTrue(material.getReorderAlert());
    }

    @Test
    @DisplayName("REORDER_ALERT not set when incremented stock above ROP")
    void noReorderAlert() {
        stubHistory(grWithLeadTime(10), grWithLeadTime(14));
        material.setCurrentStock(new BigDecimal("200.0000"));
        GoodsReceiptResponse response = service.logReceipt(request("10", "EA", "14"));
        assertFalse(response.getMaterialUpdates().get(0).isReorderAlert());
    }

    @Test
    @DisplayName("Late delivery increases lead-time variance and raises safety stock")
    void lateDeliveryRaisesSafetyStock() {
        GoodsReceipt late = GoodsReceipt.builder().actualLeadTimeDays(new BigDecimal("30")).build();
        when(grRepository.findByVendor(vendor)).thenReturn(List.of(grWithLeadTime(10), grWithLeadTime(14), late));
        when(poRepository.findDistinctMaterialsByVendor(vendor)).thenReturn(List.of(material));
        when(poRepository.findMaterialIdsByVendorIdOrderById(1L)).thenReturn(List.of(1L));
        GoodsReceiptResponse response = service.logReceipt(request("10", "EA", "30"));
        assertTrue(response.getLeadTimeStdDevDays().compareTo(new BigDecimal("2.0000")) > 0);
        assertTrue(response.getMaterialUpdates().get(0).getSafetyStock()
                .compareTo(new BigDecimal("34.9239")) > 0);
    }

    @Test
    @DisplayName("Single observation yields zero sample std dev")
    void singleObservationZeroStdDev() {
        stubHistory(grWithLeadTime(10));
        GoodsReceiptResponse response = service.logReceipt(request("10", "EA", "10"));
        assertEquals(0, BigDecimal.ZERO.compareTo(response.getLeadTimeStdDevDays()));
    }

    @Test
    @DisplayName("actualLeadTimeDays derived from PO date and receipt date when omitted")
    void leadTimeDerived() {
        stubHistory(grWithLeadTime(10));
        service.logReceipt(request("10", "EA", null));
        // 14 days from PO 2026-10-01 08:00 to receipt 2026-10-15 08:00;
        // vendor mean then averages observations [10, 14] = 12
        org.mockito.ArgumentCaptor<GoodsReceipt> captor = org.mockito.ArgumentCaptor.forClass(GoodsReceipt.class);
        verify(grRepository).save(captor.capture());
        assertEquals(0, new BigDecimal("14.0000").compareTo(captor.getValue().getActualLeadTimeDays()));
    }

    @Test
    @DisplayName("Idempotent resubmission returns existing receipt without re-saving")
    void idempotentResubmission() {
        GoodsReceipt existing = GoodsReceipt.builder()
                .id(77L).purchaseOrder(po).receiptNumber("GR-001")
                .receivedQty(BigDecimal.TEN).receivedUom("EA")
                .receiptDate(LocalDateTime.now()).build();
        when(grRepository.findByReceiptNumber("GR-001")).thenReturn(Optional.of(existing));
        when(poRepository.findDistinctMaterialsByVendor(vendor)).thenReturn(List.of(material));

        GoodsReceiptRequest req = request("10", "EA", "14");
        req.setReceiptNumber("GR-001");
        GoodsReceiptResponse response = service.logReceipt(req);

        assertEquals(77L, response.getGoodsReceiptId());
        verify(grRepository, never()).save(any());
        verify(materialRepository, never()).save(any());
    }

    @Test
    @DisplayName("Unknown PO returns 404")
    void unknownPo() {
        when(poRepository.findLockedByPoNumber("PO-1")).thenReturn(Optional.empty());
        assertThrows(ResponseStatusException.class, () -> service.logReceipt(request("10", "EA", "14")));
    }

    private GoodsReceipt grWithLeadTime(double days) {
        return GoodsReceipt.builder().actualLeadTimeDays(BigDecimal.valueOf(days)).build();
    }
}
