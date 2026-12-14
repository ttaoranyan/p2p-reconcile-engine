package com.p2p.core.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.p2p.core.entity.GoodsReceipt;
import com.p2p.core.entity.Material;
import com.p2p.core.entity.PurchaseOrder;
import com.p2p.core.entity.Vendor;
import com.p2p.core.repository.GoodsReceiptRepository;
import com.p2p.core.repository.MaterialRepository;
import com.p2p.core.repository.PurchaseOrderRepository;
import com.p2p.core.repository.VendorRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class GoodsReceiptIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private VendorRepository vendorRepository;
    @Autowired private MaterialRepository materialRepository;
    @Autowired private PurchaseOrderRepository poRepository;
    @Autowired private GoodsReceiptRepository grRepository;

    private Vendor vendor;
    private Material material;
    private PurchaseOrder po;

    @BeforeEach
    void setUp() {
        vendor = vendorRepository.save(Vendor.builder()
                .name("Integration Vendor")
                .leadTimeMeanDays(new BigDecimal("10.0000"))
                .leadTimeStdDevDays(new BigDecimal("2.0000"))
                .build());
        material = materialRepository.save(Material.builder()
                .sku("INT-SKU")
                .description("Integration material")
                .baseUom("EA")
                .caseConversionFactor(BigDecimal.ONE)
                .avgDailyDemand(new BigDecimal("10.0000"))
                .demandStdDev(new BigDecimal("2.0000"))
                .currentStock(new BigDecimal("100.0000"))
                .reorderAlert(false)
                .build());
        po = poRepository.save(PurchaseOrder.builder()
                .poNumber("INT-PO-1")
                .vendor(vendor)
                .material(material)
                .orderDate(LocalDateTime.of(2026, 10, 1, 8, 0))
                .orderedQty(new BigDecimal("100"))
                .orderedUom("EA")
                .agreedUnitPrice(new BigDecimal("10.00"))
                .quotedLeadTimeDays(new BigDecimal("10"))
                .currency("CAD")
                .status("OPEN")
                .build());
    }

    @Test
    @DisplayName("POST /api/goods-receipts persists receipt and updates inventory via real Hibernate")
    void postGoodsReceiptEndToEnd() throws Exception {
        String body = objectMapper.writeValueAsString(java.util.Map.of(
                "poNumber", "INT-PO-1",
                "receivedQty", new BigDecimal("10"),
                "receivedUom", "EA",
                "receiptDate", "2026-10-15T08:00:00",
                "receiptNumber", "INT-GR-1"));

        mockMvc.perform(post("/api/goods-receipts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vendorName").value("Integration Vendor"))
                .andExpect(jsonPath("$.materialUpdates[0].sku").value("INT-SKU"));

        List<GoodsReceipt> receipts = grRepository.findAll();
        assertEquals(1, receipts.size());
        GoodsReceipt saved = receipts.get(0);
        assertEquals("INT-GR-1", saved.getReceiptNumber());
        assertEquals(0, new BigDecimal("14.0000").compareTo(saved.getActualLeadTimeDays()));

        Material refreshed = materialRepository.findById(material.getId()).orElseThrow();
        assertEquals(0, new BigDecimal("110.0000").compareTo(refreshed.getCurrentStock()));
        assertTrue(refreshed.getReorderPoint().compareTo(BigDecimal.ZERO) > 0);
    }

    @Test
    @DisplayName("POST /api/goods-receipts with duplicate receiptNumber is idempotent")
    void duplicateReceiptNumberIsIdempotent() throws Exception {
        GoodsReceipt existing = grRepository.save(GoodsReceipt.builder()
                .purchaseOrder(po)
                .receiptNumber("INT-GR-EXISTING")
                .receivedQty(new BigDecimal("5"))
                .receivedUom("EA")
                .receiptDate(LocalDateTime.of(2026, 10, 10, 8, 0))
                .build());
        long stockBefore = materialRepository.findById(material.getId())
                .orElseThrow().getCurrentStock().longValue();

        String body = objectMapper.writeValueAsString(java.util.Map.of(
                "poNumber", "INT-PO-1",
                "receivedQty", new BigDecimal("10"),
                "receivedUom", "EA",
                "receiptDate", "2026-10-15T08:00:00",
                "receiptNumber", "INT-GR-EXISTING"));

        mockMvc.perform(post("/api/goods-receipts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.goodsReceiptId").value(existing.getId()));

        assertEquals(stockBefore, materialRepository.findById(material.getId())
                .orElseThrow().getCurrentStock().longValue());
        assertEquals(1, grRepository.findAll().size());
    }
}
