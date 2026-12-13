package com.p2p.core.controller;

import com.p2p.core.entity.Material;
import com.p2p.core.entity.PurchaseOrder;
import com.p2p.core.entity.Vendor;
import com.p2p.core.model.GoodsReceiptResponse;
import com.p2p.core.repository.PurchaseOrderRepository;
import com.p2p.core.service.GoodsReceiptService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(GoodsReceiptController.class)
class GoodsReceiptControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private GoodsReceiptService goodsReceiptService;

    @MockBean
    private PurchaseOrderRepository poRepository;

    @Test
    @DisplayName("POST valid receipt → 200 with updated policy")
    void validReceiptReturnsOk() throws Exception {
        Vendor vendor = Vendor.builder().id(1L).name("Test Vendor").build();
        PurchaseOrder po = PurchaseOrder.builder().id(1L).poNumber("PO-1").vendor(vendor).build();
        when(poRepository.findByPoNumber("PO-1")).thenReturn(Optional.of(po));
        when(goodsReceiptService.logReceipt(any())).thenReturn(GoodsReceiptResponse.builder()
                .goodsReceiptId(99L)
                .vendorName("Test Vendor")
                .leadTimeMeanDays(new BigDecimal("12.0000"))
                .leadTimeStdDevDays(new BigDecimal("2.0000"))
                .materialUpdates(List.of(GoodsReceiptResponse.MaterialPolicyUpdate.builder()
                        .sku("TEST-SKU")
                        .safetyStock(new BigDecimal("34.9239"))
                        .reorderPoint(new BigDecimal("154.9239"))
                        .currentStock(new BigDecimal("100.0000"))
                        .reorderAlert(true)
                        .build()))
                .build());

        String body = """
                {
                  "poNumber": "PO-1",
                  "receivedQty": 10,
                  "receivedUom": "EA",
                  "receiptDate": "2026-11-01T10:00:00",
                  "actualLeadTimeDays": 14
                }
                """;

        mockMvc.perform(post("/api/goods-receipts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.goodsReceiptId").value(99))
                .andExpect(jsonPath("$.vendorName").value("Test Vendor"))
                .andExpect(jsonPath("$.leadTimeMeanDays").value(12.0000))
                .andExpect(jsonPath("$.materialUpdates[0].sku").value("TEST-SKU"))
                .andExpect(jsonPath("$.materialUpdates[0].reorderAlert").value(true));
    }

    @Test
    @DisplayName("POST unknown PO → 404")
    void unknownPoReturns404() throws Exception {
        when(poRepository.findByPoNumber("UNKNOWN")).thenReturn(Optional.empty());

        String body = """
                {
                  "poNumber": "UNKNOWN",
                  "receivedQty": 10,
                  "receivedUom": "EA",
                  "receiptDate": "2026-11-01T10:00:00",
                  "actualLeadTimeDays": 14
                }
                """;

        mockMvc.perform(post("/api/goods-receipts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("POST missing required field → 400")
    void missingFieldReturns400() throws Exception {
        String body = """
                {
                  "poNumber": "PO-1",
                  "receivedUom": "EA",
                  "receiptDate": "2026-11-01T10:00:00",
                  "actualLeadTimeDays": 14
                }
                """;

        mockMvc.perform(post("/api/goods-receipts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }
}
