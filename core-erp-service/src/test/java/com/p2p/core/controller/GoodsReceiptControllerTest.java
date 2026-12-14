package com.p2p.core.controller;

import com.p2p.core.model.GoodsReceiptResponse;
import com.p2p.core.service.GoodsReceiptService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(GoodsReceiptController.class)
class GoodsReceiptControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private GoodsReceiptService goodsReceiptService;

    @Test
    @DisplayName("POST valid receipt → 200 with updated policy")
    void validReceiptReturnsOk() throws Exception {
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
                  "actualLeadTimeDays": 14,
                  "receiptNumber": "GR-001"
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
    @DisplayName("POST unknown PO → 404 from service")
    void unknownPoReturns404() throws Exception {
        when(goodsReceiptService.logReceipt(any()))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "PO not found"));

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

    @Test
    @DisplayName("POST invalid UoM → 400")
    void invalidUomReturns400() throws Exception {
        String body = """
                {
                  "poNumber": "PO-1",
                  "receivedQty": 10,
                  "receivedUom": "PALLET",
                  "receiptDate": "2026-11-01T10:00:00",
                  "actualLeadTimeDays": 14
                }
                """;

        mockMvc.perform(post("/api/goods-receipts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST too many fractional digits → 400")
    void tooManyFractionDigitsReturns400() throws Exception {
        String body = """
                {
                  "poNumber": "PO-1",
                  "receivedQty": 10.12345,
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
