package com.p2p.core.controller;

import com.p2p.core.model.GoodsReceiptRequest;
import com.p2p.core.model.GoodsReceiptResponse;
import com.p2p.core.service.GoodsReceiptService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/goods-receipts")
public class GoodsReceiptController {

    private final GoodsReceiptService goodsReceiptService;

    public GoodsReceiptController(GoodsReceiptService goodsReceiptService) {
        this.goodsReceiptService = goodsReceiptService;
    }

    @PostMapping
    public ResponseEntity<GoodsReceiptResponse> logReceipt(@Valid @RequestBody GoodsReceiptRequest request) {
        return ResponseEntity.ok(goodsReceiptService.logReceipt(request));
    }
}
