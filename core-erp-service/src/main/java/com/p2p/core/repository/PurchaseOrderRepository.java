package com.p2p.core.repository;

import com.p2p.core.entity.Material;
import com.p2p.core.entity.PurchaseOrder;
import com.p2p.core.entity.Vendor;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, Long> {

    Optional<PurchaseOrder> findByPoNumber(String poNumber);

    @Query(value = "SELECT * FROM purchase_orders WHERE po_number = :poNumber FOR UPDATE", nativeQuery = true)
    Optional<PurchaseOrder> findLockedByPoNumber(@Param("poNumber") String poNumber);

    @Query("SELECT DISTINCT po.material FROM PurchaseOrder po WHERE po.vendor = :vendor")
    List<Material> findDistinctMaterialsByVendor(@Param("vendor") Vendor vendor);

    @Query("SELECT DISTINCT po.material.id FROM PurchaseOrder po WHERE po.vendor.id = :vendorId ORDER BY po.material.id ASC")
    List<Long> findMaterialIdsByVendorIdOrderById(@Param("vendorId") Long vendorId);
}
