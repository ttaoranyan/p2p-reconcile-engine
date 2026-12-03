package com.p2p.core.repository;

import com.p2p.core.entity.GoodsReceipt;
import com.p2p.core.entity.PurchaseOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface GoodsReceiptRepository extends JpaRepository<GoodsReceipt, Long> {

    List<GoodsReceipt> findByPurchaseOrder(PurchaseOrder purchaseOrder);
}
