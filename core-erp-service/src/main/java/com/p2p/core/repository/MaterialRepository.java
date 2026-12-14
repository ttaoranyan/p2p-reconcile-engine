package com.p2p.core.repository;

import com.p2p.core.entity.Material;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface MaterialRepository extends JpaRepository<Material, Long> {

    Optional<Material> findBySku(String sku);

    @Query(value = "SELECT * FROM materials WHERE id = :id FOR UPDATE", nativeQuery = true)
    Optional<Material> findLockedById(@Param("id") Long id);
}
