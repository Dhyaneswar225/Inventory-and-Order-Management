package com.example.store.repository;

import com.example.store.entity.InventoryAdjustment;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InventoryAdjustmentRepository
        extends JpaRepository<InventoryAdjustment, Long> {

    @Query("select adjustment "
            + "from InventoryAdjustment adjustment "
            + "join adjustment.product product "
            + "where upper(product.sku) = upper(:sku) "
            + "order by adjustment.createdAt desc, adjustment.id desc")
    Page<InventoryAdjustment> findHistoryForSku(
            @Param("sku") String sku,
            Pageable pageable
    );
}