package com.p2p.core.controller;

import com.p2p.core.entity.GoodsReceipt;
import com.p2p.core.entity.PurchaseOrder;
import com.p2p.core.model.GoodsReceiptRequest;
import com.p2p.core.model.GoodsReceiptResponse;
import com.p2p.core.repository.PurchaseOrderRepository;
import com.p2p.core.service.GoodsReceiptService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/goods-receipts")
public class GoodsReceiptController {

    private final GoodsReceiptService goodsReceiptService;
    private final PurchaseOrderRepository poRepository;

    public GoodsReceiptController(GoodsReceiptService goodsReceiptService,
                                  PurchaseOrderRepository poRepository) {
        this.goodsReceiptService = goodsReceiptService;
        this.poRepository = poRepository;
    }

    @PostMapping
    public ResponseEntity<GoodsReceiptResponse> logReceipt(@Valid @RequestBody GoodsReceiptRequest request) {
        PurchaseOrder po = poRepository.findByPoNumber(request.getPoNumber())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "PO not found: " + request.getPoNumber()));

        GoodsReceipt receipt = GoodsReceipt.builder()
                .purchaseOrder(po)
                .receivedQty(request.getReceivedQty())
                .receivedUom(request.getReceivedUom())
                .receiptDate(request.getReceiptDate())
                .actualLeadTimeDays(request.getActualLeadTimeDays())
                .build();

        GoodsReceiptResponse response = goodsReceiptService.logReceipt(receipt);
        return ResponseEntity.ok(response);
    }
}
