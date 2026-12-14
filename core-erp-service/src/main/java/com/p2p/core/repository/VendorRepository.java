package com.p2p.core.repository;

import com.p2p.core.entity.Vendor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface VendorRepository extends JpaRepository<Vendor, Long> {

    @Query(value = "SELECT * FROM vendors WHERE id = :id FOR UPDATE", nativeQuery = true)
    Optional<Vendor> findLockedById(@Param("id") Long id);
}
