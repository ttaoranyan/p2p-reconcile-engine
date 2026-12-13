package com.p2p.core.service;

import com.p2p.core.entity.GoodsReceipt;
import com.p2p.core.entity.Material;
import com.p2p.core.entity.PurchaseOrder;
import com.p2p.core.entity.Vendor;
import com.p2p.core.model.GoodsReceiptResponse;
import com.p2p.core.repository.GoodsReceiptRepository;
import com.p2p.core.repository.MaterialRepository;
import com.p2p.core.repository.PurchaseOrderRepository;
import com.p2p.core.repository.VendorRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class GoodsReceiptServiceTest {

    private GoodsReceiptRepository grRepository;
    private PurchaseOrderRepository poRepository;
    private MaterialRepository materialRepository;
    private VendorRepository vendorRepository;
    private GoodsReceiptService service;

    private Vendor vendor;
    private Material material;

    @BeforeEach
    void setUp() {
        grRepository = mock(GoodsReceiptRepository.class);
        poRepository = mock(PurchaseOrderRepository.class);
        materialRepository = mock(MaterialRepository.class);
        vendorRepository = mock(VendorRepository.class);

        BigDecimalMathService math = new BigDecimalMathService();
        service = new GoodsReceiptService(grRepository, poRepository, materialRepository,
                vendorRepository, new SafetyStockService(math), math);

        vendor = Vendor.builder()
                .id(1L)
                .name("Test Vendor")
                .leadTimeMeanDays(new BigDecimal("10.0000"))
                .leadTimeStdDevDays(new BigDecimal("2.0000"))
                .build();

        material = Material.builder()
                .id(1L)
                .sku("TEST-SKU")
                .avgDailyDemand(new BigDecimal("10.0000"))
                .demandStdDev(new BigDecimal("2.0000"))
                .currentStock(new BigDecimal("100.0000"))
                .reorderAlert(false)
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

    private GoodsReceipt receipt(BigDecimal actualLeadTime) {
        PurchaseOrder po = PurchaseOrder.builder()
                .id(1L)
                .poNumber("PO-1")
                .vendor(vendor)
                .material(material)
                .build();
        return GoodsReceipt.builder()
                .purchaseOrder(po)
                .receivedQty(new BigDecimal("10"))
                .receivedUom("EA")
                .actualLeadTimeDays(actualLeadTime)
                .build();
    }

    @Test
    @DisplayName("Rolling stats: two GRs with lead times 10 and 14 → mean 12, pop std dev 2")
    void rollingMeanAndStdDev() {
        GoodsReceipt gr = receipt(new BigDecimal("14"));
        when(grRepository.findByVendor(vendor)).thenReturn(List.of(
                grWithLeadTime(10), grWithLeadTime(14)));
        when(poRepository.findDistinctMaterialsByVendor(vendor)).thenReturn(List.of(material));

        GoodsReceiptResponse response = service.logReceipt(gr);

        assertEquals(0, new BigDecimal("12.0000").compareTo(response.getLeadTimeMeanDays()));
        assertEquals(0, new BigDecimal("2.0000").compareTo(response.getLeadTimeStdDevDays()));
        assertEquals(99L, response.getGoodsReceiptId());
    }

    @Test
    @DisplayName("Material SS/ROP recalculated using new vendor lead-time stats")
    void materialPolicyRecalculated() {
        GoodsReceipt gr = receipt(new BigDecimal("14"));
        when(grRepository.findByVendor(vendor)).thenReturn(List.of(
                grWithLeadTime(10), grWithLeadTime(14)));
        when(poRepository.findDistinctMaterialsByVendor(vendor)).thenReturn(List.of(material));

        GoodsReceiptResponse response = service.logReceipt(gr);

        // Lbar=12, sigmaL=2, Dbar=10, sigmaD=2
        // demandTerm=12*4=48; leadTimeTerm=100*4=400; sqrt(448)=21.1660; SS=1.65*21.1660=34.9239
        // ROP=10*12+34.9239=154.9239
        GoodsReceiptResponse.MaterialPolicyUpdate update = response.getMaterialUpdates().get(0);
        assertEquals(new BigDecimal("34.9239"), update.getSafetyStock());
        assertEquals(new BigDecimal("154.9239"), update.getReorderPoint());
        assertEquals(material.getSafetyStock(), update.getSafetyStock());
    }

    @Test
    @DisplayName("REORDER_ALERT set when current stock drops to/below new ROP")
    void reorderAlertTriggered() {
        material.setCurrentStock(new BigDecimal("150.0000")); // < ROP 154.9239
        GoodsReceipt gr = receipt(new BigDecimal("14"));
        when(grRepository.findByVendor(vendor)).thenReturn(List.of(
                grWithLeadTime(10), grWithLeadTime(14)));
        when(poRepository.findDistinctMaterialsByVendor(vendor)).thenReturn(List.of(material));

        GoodsReceiptResponse response = service.logReceipt(gr);

        assertTrue(response.getMaterialUpdates().get(0).isReorderAlert());
        assertTrue(material.getReorderAlert());
    }

    @Test
    @DisplayName("REORDER_ALERT not set when current stock above ROP")
    void noReorderAlert() {
        material.setCurrentStock(new BigDecimal("200.0000")); // > ROP 154.9239
        GoodsReceipt gr = receipt(new BigDecimal("14"));
        when(grRepository.findByVendor(vendor)).thenReturn(List.of(
                grWithLeadTime(10), grWithLeadTime(14)));
        when(poRepository.findDistinctMaterialsByVendor(vendor)).thenReturn(List.of(material));

        GoodsReceiptResponse response = service.logReceipt(gr);

        assertFalse(response.getMaterialUpdates().get(0).isReorderAlert());
    }

    @Test
    @DisplayName("Late delivery increases lead-time variance and raises safety stock")
    void lateDeliveryRaisesSafetyStock() {
        GoodsReceipt gr = receipt(new BigDecimal("30")); // extreme late delivery
        when(grRepository.findByVendor(vendor)).thenReturn(List.of(
                grWithLeadTime(10), grWithLeadTime(14), gr));
        when(poRepository.findDistinctMaterialsByVendor(vendor)).thenReturn(List.of(material));

        GoodsReceiptResponse response = service.logReceipt(gr);

        assertTrue(response.getLeadTimeStdDevDays().compareTo(new BigDecimal("2.0000")) > 0,
                "Late delivery should increase lead-time std dev");
        assertTrue(response.getMaterialUpdates().get(0).getSafetyStock()
                .compareTo(new BigDecimal("34.9239")) > 0,
                "Higher lead-time variance should raise safety stock");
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
