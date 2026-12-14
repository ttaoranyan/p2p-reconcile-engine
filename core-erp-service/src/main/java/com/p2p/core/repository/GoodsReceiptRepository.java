package com.p2p.core.repository;

import com.p2p.core.entity.GoodsReceipt;
import com.p2p.core.entity.PurchaseOrder;
import com.p2p.core.entity.Vendor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface GoodsReceiptRepository extends JpaRepository<GoodsReceipt, Long> {

    List<GoodsReceipt> findByPurchaseOrder(PurchaseOrder purchaseOrder);

    @Query("SELECT gr FROM GoodsReceipt gr JOIN gr.purchaseOrder po WHERE po.vendor = :vendor")
    List<GoodsReceipt> findByVendor(@Param("vendor") Vendor vendor);

    Optional<GoodsReceipt> findByReceiptNumber(String receiptNumber);
}
